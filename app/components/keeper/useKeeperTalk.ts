import { useCallback, useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "@remix-run/react";
import { interpretListening } from "~/services/keeper/journey";
import { useKeeperStore, type KeeperFactEntry, type KeeperFound } from "~/state/keeperStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import type { SolarHour } from "~/utils/localTime";
import { foldName } from "./keeperAliases";
import { askKeeperDetailed, type KeeperAbout } from "./keeperClient";
import { answerLocally, type KeeperFacts } from "./keeperFacts";
import { planKeeper, type KeeperPage, type StationQuery } from "./keeperFind";
import { findStationsWithFallback, FOUND_PAGE } from "./keeperFindClient";
import { tidyStationName } from "./keeperFacts";

const PLAY_WORDS = /\b(?:play|put on|hear|listen)\b/i;
const PAGE_PATHS: Record<KeeperPage, string> = { passport: "/passport", atlas: "/atlas", desk: "/listen", home: "/" };
import { ruleClassify, type KeeperIntent } from "./keeperIntent";
import { speakingDurationMs } from "./keeperState";
import { VOICE } from "./keeperVoice";

/** A beat of thought before a local answer, so the figure can look up. */
const THINK_MS = 420;

/** Extra furniture an answer can carry, read live by the counter. */
export type TalkAttachment = "onair" | "station" | "similar" | "found" | "share";

export type KeeperTalk = {
  /** What was asked; null when the line is one he said unasked (a murmur). */
  question: string | null;
  answer: string | null;
  hop?: SolarHour;
  /** Knowledge answers wear a label: they are not about the station. */
  basis?: "station" | "knowledge";
  stationLine?: string;
  image?: string;
  pageUrl?: string;
  facts?: string[];
  /** The topic a knowledge answer was about. */
  topic?: string;
  kind?: string;
  attachment?: TalkAttachment;
  /** Stations offered to board, and whether more are waiting. */
  stations?: Station[];
  more?: boolean;
};

type Extra = Omit<KeeperTalk, "question" | "answer" | "hop">;

/**
 * One exchange with the keeper, shared by the sheet and the desk: a move or a
 * typed question goes out, the figure thinks, the answer lands and the figure
 * speaks for as long as the line takes to read. A newer question (or typing,
 * or leaving) always wins over an older one still in flight.
 */
export function useKeeperTalk({
  facts,
  askEnabled,
  entries,
  onLeave,
  onTune,
}: {
  facts: KeeperFacts | null;
  askEnabled: boolean;
  /** Postcards already told for this station: a topic already read is answered from them. */
  entries: KeeperFactEntry[];
  /** Called before an hour hop leaves the page (the sheet closes itself). */
  onLeave?: () => void;
  /** Tune to a station the listener asked for, leaving the counter open. */
  onTune?: (station: Station) => void;
}) {
  const navigate = useNavigate();
  const location = useLocation();
  const setExchange = useKeeperStore((state) => state.setExchange);
  const requestHour = useKeeperStore((state) => state.requestHour);
  const timers = useRef<number[]>([]);
  const turn = useRef(0);
  const [talk, setTalk] = useState<KeeperTalk | null>(null);
  const talkRef = useRef<KeeperTalk | null>(null);
  talkRef.current = talk;
  // The last thing talked about, kept for this station only and never stored.
  const aboutRef = useRef<(KeeperAbout & { station: string }) | null>(null);
  const stationKey = facts ? `${facts.station.name}|${facts.city}` : "";
  if (talk?.topic) aboutRef.current = { station: stationKey, topic: talk.topic, kind: talk.kind ?? "other" };
  /** The line to the notebook is down, or the desk is rationing: both are said once and shape the moves. */
  const [offline, setOffline] = useState(false);
  const [limited, setLimited] = useState(false);

  const later = useCallback((fn: () => void, ms: number) => {
    timers.current.push(window.setTimeout(fn, ms));
  }, []);

  useEffect(
    () => () => {
      timers.current.forEach((id) => window.clearTimeout(id));
      timers.current = [];
    },
    [],
  );

  /** Drop whatever is in flight: its answer, if it comes, is not shown. */
  const interrupt = useCallback((clear = false) => {
    turn.current += 1;
    if (clear) setTalk(null);
  }, []);

  /** Say a line now, with whatever it carries. */
  const tell = useCallback(
    (question: string | null, answer: string, hop?: SolarHour, extra?: Extra) => {
      turn.current += 1;
      setTalk({ question, answer, hop, ...extra });
      setExchange("speaking");
      const mine = turn.current;
      later(() => {
        if (turn.current === mine) setExchange("none");
      }, speakingDurationMs(answer));
    },
    [later, setExchange],
  );

  const hopTo = useCallback(
    (hour: SolarHour) => {
      turn.current += 1;
      onLeave?.();
      if (location.pathname === "/") {
        requestHour(hour);
      } else {
        navigate(`/?hour=${hour}`);
      }
    },
    [location.pathname, navigate, onLeave, requestHour],
  );

  /** The grounded local answers: no network, a beat of thought first. */
  const askLocal = (intent: KeeperIntent, label: string, extra?: Extra) => {
    if (!facts) return;
    if (intent === "hour_hop") {
      const hop = answerLocally("hour_hop", facts).action?.hour;
      if (hop) hopTo(hop);
      return;
    }
    turn.current += 1;
    const mine = turn.current;
    setTalk({ question: label, answer: null });
    setExchange("thinking");
    later(() => {
      if (turn.current !== mine) return;
      const local = answerLocally(intent, facts);
      speak(label, local.text, local.action?.hour, extra);
    }, THINK_MS);
  };

  const speak = (question: string | null, answer: string, hop?: SolarHour, extra?: Extra) => {
    setTalk({ question, answer, hop, ...extra });
    setExchange("speaking");
    const mine = turn.current;
    later(() => {
      if (turn.current === mine) setExchange("none");
    }, speakingDurationMs(answer));
  };

  /** A topic already read this visit is answered from the notebook log, instantly. */
  const answerFromLog = (topic: string, question: string): boolean => {
    const entry = entries.find((e) => foldName(e.topic) === foldName(topic));
    if (!entry) return false;
    tell(question, entry.text, undefined, { basis: "knowledge", topic: entry.topic });
    return true;
  };

  const found = () => useKeeperStore.getState().found;

  const offer = (question: string, held: KeeperFound, play = false, steppedFrom?: string) => {
    useKeeperStore.getState().setFound(held);
    const stations = held.all.slice(held.from, held.from + FOUND_PAGE);
    const playing = play && onTune ? stations[0] : undefined;
    if (playing) onTune!(playing);
    const line = playing
      ? VOICE.playingFound(tidyStationName(playing.name), stations.length > 1)
      : steppedFrom
        ? VOICE.foundStepped(steppedFrom, held.label, stations.length)
        : VOICE.found(held.label, stations.length);
    speak(question, line, undefined, { attachment: "found", stations, more: held.all.length > held.from + FOUND_PAGE });
  };

  const find = async (question: string, query: StationQuery, mine: number, play: boolean, retry: boolean) => {
    setTalk({ question, answer: null });
    setExchange("thinking");
    const result = await findStationsWithFallback(query, facts?.station.name ?? "");
    if (turn.current !== mine) return;
    if (!result) speak(question, VOICE.offlineLine);
    else if (result.status === "already_playing") {
      speak(question, VOICE.alreadyPlaying(result.matchedLabel));
    } else if (result.stations.length) {
      // Never auto-play a broader fallback (e.g. Kuthu → Tamil News).
      const shouldPlay = play && !result.isBroaderFallback;
      offer(question, { label: result.matchedLabel, all: result.stations, from: 0 }, shouldPlay, result.steppedFrom);
    }
    // The words matched nothing on the dial: let the server make sense of them once.
    else if (retry) await consult(question, mine, { play, miss: query });
    else speak(question, VOICE.foundNone(query.label));
  };

  const pause = (question: string) => {
    const player = usePlayerStore.getState();
    if (player.isPlaying) player.playPause();
    speak(question, VOICE.pausedLine);
  };

  const resume = (question: string) => {
    const player = usePlayerStore.getState();
    if (!player.isPlaying) player.playPause();
    speak(question, VOICE.resumedLine);
  };

  /** The next offered station, else the next on the dial. */
  const next = (question: string) => {
    const player = usePlayerStore.getState();
    const offered = found()?.all ?? [];
    const at = offered.findIndex((station) => station.uuid === player.nowPlaying?.uuid);
    // The only match for what they asked: say so rather than jump to something unrelated.
    if (at >= 0 && offered.length === 1) {
      speak(question, VOICE.foundAll(found()!.label));
      return;
    }
    const station =
      at >= 0 ? offered[(at + 1) % offered.length] : player.queue[(player.currentStationIndex + 1) % (player.queue.length || 1)];
    if (!station || !onTune || station.uuid === player.nowPlaying?.uuid) {
      speak(question, VOICE.noNext);
      return;
    }
    onTune(station);
    speak(question, VOICE.playingFound(tidyStationName(station.name), false));
  };

  const share = (question: string) => speak(question, VOICE.shareLine, undefined, { attachment: "share" });

  const go = (page: KeeperPage) => {
    turn.current += 1;
    onLeave?.();
    navigate(PAGE_PATHS[page]);
  };

  /** Requests the keeper can act on itself. False: it is a question, answer it. */
  const act = (question: string, mine: number): boolean => {
    if (!facts) return false;
    const plan = planKeeper(question, { ...facts.station, city: facts.city });
    if (!plan) return false;
    const held = found();
    switch (plan.kind) {
      case "find":
        void find(question, plan.find, mine, plan.play, true);
        return true;
      case "pause":
        pause(question);
        return true;
      case "resume":
        resume(question);
        return true;
      case "next":
        next(question);
        return true;
      case "share":
        share(question);
        return true;
      case "go":
        go(plan.to);
        return true;
      case "more": {
        if (!held) return false;
        const from = held.from + FOUND_PAGE;
        if (from >= held.all.length) speak(question, VOICE.foundAll(held.label));
        else offer(question, { ...held, from });
        return true;
      }
      case "pick": {
        const shown = held?.all.slice(held.from, held.from + FOUND_PAGE) ?? [];
        const station = plan.index < 0 ? shown[shown.length - 1] : shown[plan.index];
        if (!station || !onTune) return false;
        onTune(station);
        speak(question, VOICE.playingFound(tidyStationName(station.name), false), undefined, {
          attachment: "found",
          stations: shown,
          more: held!.all.length > held!.from + FOUND_PAGE,
        });
        return true;
      }
    }
  };

  const ask = async (question: string) => {
    if (!facts) return;
    turn.current += 1;
    const mine = turn.current;
    if (!askEnabled) {
      speak(question, VOICE.askOff);
      return;
    }
    if (act(question, mine)) return;
    await consult(question, mine);
  };

  const consult = async (question: string, mine: number, missed?: { play: boolean; miss: StationQuery }) => {
    if (!facts) return;
    // "A few facts" about the topic already on the sheet grows that answer in
    // place: the portrait and the caveat stay, no second echo, no filler line.
    const held = talkRef.current;
    const growing = Boolean(
      held?.answer && held.topic && /\b(facts?|trivia)\b/i.test(question) && foldName(question).includes(foldName(held.topic)),
    );
    if (!growing) setTalk({ question, answer: null });
    setExchange("thinking");
    const heldAbout = aboutRef.current?.station === stationKey ? aboutRef.current : null;
    const about = heldAbout ? { topic: heldAbout.topic, kind: heldAbout.kind } : undefined;
    const { reply, status } = await askKeeperDetailed(question, facts, fetch, undefined, about);
    if (turn.current !== mine) return;
    setOffline(status === "offline");
    setLimited(status === "limited");
    if (status === "offline") {
      speak(question, VOICE.offlineLine);
      return;
    }
    if (reply?.find) {
      await find(question, reply.find, mine, missed?.play ?? PLAY_WORDS.test(question), false);
      return;
    }
    if (reply?.act) {
      if (reply.act === "pause") pause(question);
      else if (reply.act === "resume") resume(question);
      else if (reply.act === "next") next(question);
      else if (reply.act === "share") share(question);
      else go(reply.act);
      return;
    }
    if (missed) {
      speak(question, VOICE.foundNone(missed.miss.label));
      return;
    }
    if (reply) {
      if (growing && held && reply.facts?.length) {
        setTalk({ ...held, facts: reply.facts, pageUrl: reply.pageUrl ?? held.pageUrl, image: held.image ?? reply.image });
        setExchange("speaking");
        later(() => {
          if (turn.current === mine) setExchange("none");
        }, speakingDurationMs(reply.facts.join(" ")));
        return;
      }
      speak(question, reply.answer, reply.action?.hour, {
        basis: reply.basis,
        stationLine: reply.stationLine,
        image: reply.image,
        pageUrl: reply.pageUrl,
        facts: reply.facts,
        topic: reply.topic,
        kind: reply.intent.startsWith("knowledge_") ? reply.intent.slice("knowledge_".length) : undefined,
      });
      return;
    }
    if (growing && held) {
      // The article could not be reached: the answer stays as it was.
      setTalk(held);
      setExchange("none");
      return;
    }
    // A change of dial must not fall through to the "take me" hour hop.
    const change = interpretListening(question).intent;
    if (change === "language_abroad" || change === "city_music") {
      speak(question, VOICE.askListeningChange);
      return;
    }
    const intent = ruleClassify(question);
    const local = answerLocally(intent, facts);
    speak(question, local.text, local.action?.hour);
  };

  return { talk, ask, askLocal, answerFromLog, tell, hopTo, interrupt, offline, limited };
}
