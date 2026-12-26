import { useCallback, useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "@remix-run/react";
import { interpretListening } from "~/services/keeper/journey";
import { useKeeperStore, type KeeperFactEntry, type KeeperFound } from "~/state/keeperStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import type { SolarHour } from "~/utils/localTime";
import { foldName } from "./keeperAliases";
import { askKeeperDetailed, type KeeperAbout, type KeeperHistoryTurn } from "./keeperClient";
import { answerLocally, tidyStationName, type KeeperFacts } from "./keeperFacts";
import { planKeeper, type KeeperPage, type StationQuery } from "./keeperFind";
import { findStationsWithFallback, FOUND_PAGE } from "./keeperFindClient";
import { ruleClassify, type KeeperIntent } from "./keeperIntent";
import { speakingDurationMs } from "./keeperState";
import { VOICE } from "./keeperVoice";

const PLAY_WORDS = /\b(?:play|put on|hear|listen)\b/i;
const PAGE_PATHS: Record<KeeperPage, string> = { passport: "/passport", atlas: "/atlas", desk: "/listen", home: "/" };

/** A beat of thought before a local answer, so the figure can look up. */
const THINK_MS = 420;
const MAX_TURNS = 24;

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
  followUps?: string[];
  attachment?: TalkAttachment;
  /** Stations offered to board, and whether more are waiting. */
  stations?: Station[];
  more?: boolean;
};

export type KeeperTurn = KeeperTalk & {
  id: number;
};

type Extra = Omit<KeeperTalk, "question" | "answer" | "hop">;

/**
 * Multi-turn conversation with the keeper, shared by the sheet and the desk:
 * each move or typed question appends a turn, the figure thinks, the answer
 * settles in place with optional follow-up sparks and live station cards.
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
  const stationKey = facts ? `${facts.station.name}|${facts.city}` : "";
  const [threadState, setThreadState] = useState<{ station: string; items: KeeperTurn[] }>({
    station: stationKey,
    items: [],
  });
  const items = threadState.station === stationKey ? threadState.items : [];
  const talk: KeeperTalk | null = items[items.length - 1] ?? null;
  const itemsRef = useRef<KeeperTurn[]>(items);
  itemsRef.current = items;
  const talkRef = useRef<KeeperTalk | null>(talk);
  talkRef.current = talk;

  // The last thing talked about, kept for this station only and never stored.
  const aboutRef = useRef<(KeeperAbout & { station: string }) | null>(null);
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

  const appendTurn = useCallback(
    (entry: KeeperTurn) => {
      setThreadState((prev) => {
        const base = prev.station === stationKey ? prev.items : [];
        return { station: stationKey, items: [...base, entry].slice(-MAX_TURNS) };
      });
    },
    [stationKey],
  );

  const settleTurn = useCallback(
    (id: number, patch: KeeperTalk) => {
      setThreadState((prev) => {
        const base = prev.station === stationKey ? prev.items : [];
        const index = base.findIndex((item) => item.id === id);
        if (index >= 0) {
          const next = [...base];
          next[index] = { ...next[index]!, ...patch, id };
          return { station: stationKey, items: next };
        }
        return { station: stationKey, items: [...base, { ...patch, id }].slice(-MAX_TURNS) };
      });
    },
    [stationKey],
  );

  const clearThread = useCallback(() => {
    turn.current += 1;
    aboutRef.current = null;
    setThreadState({ station: stationKey, items: [] });
    setExchange("none");
  }, [setExchange, stationKey]);

  /** Drop whatever is in flight: its answer, if it comes, is not shown. */
  const interrupt = useCallback(
    (clear = false) => {
      turn.current += 1;
      if (clear) {
        setThreadState({ station: stationKey, items: [] });
      }
    },
    [stationKey],
  );

  const speak = useCallback(
    (id: number, question: string | null, answer: string, hop?: SolarHour, extra?: Extra) => {
      settleTurn(id, { question, answer, hop, ...extra });
      setExchange("speaking");
      later(() => {
        if (turn.current === id) setExchange("none");
      }, speakingDurationMs(answer));
    },
    [later, setExchange, settleTurn],
  );

  /** Say a line now, with whatever it carries. */
  const tell = useCallback(
    (question: string | null, answer: string, hop?: SolarHour, extra?: Extra) => {
      turn.current += 1;
      const mine = turn.current;
      appendTurn({ id: mine, question, answer, hop, ...extra });
      setExchange("speaking");
      later(() => {
        if (turn.current === mine) setExchange("none");
      }, speakingDurationMs(answer));
    },
    [appendTurn, later, setExchange],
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
    appendTurn({ id: mine, question: label, answer: null });
    setExchange("thinking");
    later(() => {
      if (turn.current !== mine) return;
      const local = answerLocally(intent, facts);
      speak(mine, label, local.text, local.action?.hour, extra);
    }, THINK_MS);
  };

  /** A topic already read this visit is answered from the notebook log, instantly. */
  const answerFromLog = (topic: string, question: string): boolean => {
    const entry = entries.find((e) => foldName(e.topic) === foldName(topic));
    if (!entry) return false;
    tell(question, entry.text, undefined, { basis: "knowledge", topic: entry.topic });
    return true;
  };

  const found = () => useKeeperStore.getState().found;

  const offer = (
    mine: number,
    question: string,
    held: KeeperFound,
    play = false,
    steppedFrom?: string,
    companion?: { answer: string; followUps?: string[] },
  ) => {
    useKeeperStore.getState().setFound(held);
    const stations = held.all.slice(held.from, held.from + FOUND_PAGE);
    const playing = play && onTune ? stations[0] : undefined;
    if (playing) onTune!(playing);
    const line = companion?.answer
      ? companion.answer
      : playing
        ? VOICE.playingFound(tidyStationName(playing.name), stations.length > 1)
        : steppedFrom
          ? VOICE.foundStepped(steppedFrom, held.label, stations.length)
          : VOICE.found(held.label, stations.length);
    speak(mine, question, line, undefined, {
      basis: companion?.answer ? "knowledge" : undefined,
      followUps: companion?.followUps,
      attachment: "found",
      stations,
      more: held.all.length > held.from + FOUND_PAGE,
    });
  };

  const find = async (
    question: string,
    query: StationQuery,
    mine: number,
    play: boolean,
    retry: boolean,
    companion?: { answer: string; followUps?: string[] },
  ) => {
    settleTurn(mine, { question, answer: null });
    setExchange("thinking");
    const result = await findStationsWithFallback(query, facts?.station.name ?? "");
    if (turn.current !== mine) return;
    if (!result) speak(mine, question, companion?.answer ?? VOICE.offlineLine, undefined, companion ? { basis: "knowledge", followUps: companion.followUps } : undefined);
    else if (result.status === "already_playing") {
      speak(mine, question, companion?.answer ?? VOICE.alreadyPlaying(result.matchedLabel), undefined, companion ? { basis: "knowledge", followUps: companion.followUps } : undefined);
    } else if (result.stations.length) {
      // Never auto-play a broader fallback (e.g. Kuthu → Tamil News).
      const shouldPlay = play && !result.isBroaderFallback;
      offer(mine, question, { label: result.matchedLabel, all: result.stations, from: 0 }, shouldPlay, result.steppedFrom, companion);
    }
    // The words matched nothing on the dial: let the server make sense of them once.
    else if (retry) await consult(question, mine, { play, miss: query });
    else {
      speak(
        mine,
        question,
        companion?.answer ?? VOICE.foundNone(query.label),
        undefined,
        companion ? { basis: "knowledge", followUps: companion.followUps } : undefined,
      );
    }
  };

  const pause = (mine: number, question: string) => {
    const player = usePlayerStore.getState();
    if (player.isPlaying) player.playPause();
    speak(mine, question, VOICE.pausedLine);
  };

  const resume = (mine: number, question: string) => {
    const player = usePlayerStore.getState();
    if (!player.isPlaying) player.playPause();
    speak(mine, question, VOICE.resumedLine);
  };

  /** The next offered station, else the next on the dial. */
  const next = (mine: number, question: string) => {
    const player = usePlayerStore.getState();
    const offered = found()?.all ?? [];
    const at = offered.findIndex((station) => station.uuid === player.nowPlaying?.uuid);
    // The only match for what they asked: say so rather than jump to something unrelated.
    if (at >= 0 && offered.length === 1) {
      speak(mine, question, VOICE.foundAll(found()!.label));
      return;
    }
    const station =
      at >= 0 ? offered[(at + 1) % offered.length] : player.queue[(player.currentStationIndex + 1) % (player.queue.length || 1)];
    if (!station || !onTune || station.uuid === player.nowPlaying?.uuid) {
      speak(mine, question, VOICE.noNext);
      return;
    }
    onTune(station);
    speak(mine, question, VOICE.playingFound(tidyStationName(station.name), false));
  };

  const share = (mine: number, question: string) =>
    speak(mine, question, VOICE.shareLine, undefined, { attachment: "share" });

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
        pause(mine, question);
        return true;
      case "resume":
        resume(mine, question);
        return true;
      case "next":
        next(mine, question);
        return true;
      case "share":
        share(mine, question);
        return true;
      case "go":
        go(plan.to);
        return true;
      case "more": {
        if (!held) return false;
        const from = held.from + FOUND_PAGE;
        if (from >= held.all.length) speak(mine, question, VOICE.foundAll(held.label));
        else offer(mine, question, { ...held, from });
        return true;
      }
      case "pick": {
        const shown = held?.all.slice(held.from, held.from + FOUND_PAGE) ?? [];
        const station = plan.index < 0 ? shown[shown.length - 1] : shown[plan.index];
        if (!station || !onTune) return false;
        onTune(station);
        speak(mine, question, VOICE.playingFound(tidyStationName(station.name), false), undefined, {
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
      tell(question, VOICE.askOff);
      return;
    }
    if (act(question, mine)) return;
    await consult(question, mine);
  };

  const consult = async (question: string, mine: number, missed?: { play: boolean; miss: StationQuery }) => {
    if (!facts) return;
    // "A few facts" about the topic already on the sheet grows that answer in
    // place: the portrait and the caveat stay, no second echo, no filler line.
    const held = itemsRef.current[itemsRef.current.length - 1] ?? null;
    const growing = Boolean(
      held?.answer && held.topic && /\b(facts?|trivia)\b/i.test(question) && foldName(question).includes(foldName(held.topic)),
    );
    if (!growing) {
      settleTurn(mine, { question, answer: null });
    }
    setExchange("thinking");
    const heldAbout = aboutRef.current?.station === stationKey ? aboutRef.current : null;
    const about = heldAbout ? { topic: heldAbout.topic, kind: heldAbout.kind } : undefined;
    const history: KeeperHistoryTurn[] = itemsRef.current
      .filter((entry): entry is KeeperTurn & { question: string; answer: string } =>
        Boolean(entry.question && entry.answer && entry.id !== mine),
      )
      .slice(-4)
      .map((entry) => ({ q: entry.question, a: entry.answer }));
    const { reply, status } = await askKeeperDetailed(question, facts, fetch, undefined, about, history);
    if (turn.current !== mine) return;
    setOffline(status === "offline");
    setLimited(status === "limited");
    if (status === "offline") {
      speak(mine, question, VOICE.offlineLine);
      return;
    }
    if (reply?.find) {
      const companion =
        reply.answer && reply.answer !== VOICE.askingNow
          ? { answer: reply.answer, followUps: reply.followUps }
          : undefined;
      await find(question, reply.find, mine, missed?.play ?? PLAY_WORDS.test(question), false, companion);
      return;
    }
    if (reply?.act) {
      if (reply.act === "pause") pause(mine, question);
      else if (reply.act === "resume") resume(mine, question);
      else if (reply.act === "next") next(mine, question);
      else if (reply.act === "share") share(mine, question);
      else go(reply.act);
      return;
    }
    if (missed) {
      speak(mine, question, VOICE.foundNone(missed.miss.label));
      return;
    }
    if (reply) {
      if (growing && held && reply.facts?.length) {
        settleTurn(held.id, {
          ...held,
          facts: reply.facts,
          followUps: reply.followUps ?? held.followUps,
          pageUrl: reply.pageUrl ?? held.pageUrl,
          image: held.image ?? reply.image,
        });
        setExchange("speaking");
        later(() => {
          if (turn.current === mine) setExchange("none");
        }, speakingDurationMs(reply.facts.join(" ")));
        return;
      }
      speak(mine, question, reply.answer, reply.action?.hour, {
        basis: reply.basis,
        stationLine: reply.stationLine,
        image: reply.image,
        pageUrl: reply.pageUrl,
        facts: reply.facts,
        followUps: reply.followUps,
        topic: reply.topic,
        kind: reply.intent.startsWith("knowledge_") ? reply.intent.slice("knowledge_".length) : undefined,
      });
      return;
    }
    if (growing && held) {
      setExchange("none");
      return;
    }
    // A change of dial must not fall through to the "take me" hour hop.
    const change = interpretListening(question).intent;
    if (change === "language_abroad" || change === "city_music") {
      speak(mine, question, VOICE.askListeningChange);
      return;
    }
    const intent = ruleClassify(question);
    const local = answerLocally(intent, facts);
    speak(mine, question, local.text, local.action?.hour);
  };

  return { talk, thread: items, clearThread, ask, askLocal, answerFromLog, tell, hopTo, interrupt, offline, limited };
}
