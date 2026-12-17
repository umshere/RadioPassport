import { useCallback, useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "@remix-run/react";
import { interpretListening } from "~/services/keeper/journey";
import { useKeeperStore, type KeeperFactEntry } from "~/state/keeperStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import type { SolarHour } from "~/utils/localTime";
import { foldName } from "./keeperAliases";
import { askKeeperDetailed, type KeeperAbout } from "./keeperClient";
import { answerLocally, type KeeperFacts } from "./keeperFacts";
import { planKeeper, type StationQuery } from "./keeperFind";
import { findStations, FOUND_PAGE } from "./keeperFindClient";
import { ruleClassify, type KeeperIntent } from "./keeperIntent";
import { speakingDurationMs } from "./keeperState";
import { VOICE } from "./keeperVoice";

/** A beat of thought before a local answer, so the figure can look up. */
const THINK_MS = 420;

/** Extra furniture an answer can carry, read live by the counter. */
export type TalkAttachment = "onair" | "station" | "similar" | "found";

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
  onBoard,
}: {
  facts: KeeperFacts | null;
  askEnabled: boolean;
  /** Postcards already told for this station: a topic already read is answered from them. */
  entries: KeeperFactEntry[];
  /** Called before an hour hop leaves the page (the sheet closes itself). */
  onLeave?: () => void;
  /** Tune to a station the listener picked by asking. */
  onBoard?: (station: Station) => void;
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

  // What was last offered, so "another" and "the second one" mean something.
  const foundRef = useRef<{ label: string; all: Station[]; from: number } | null>(null);

  const offer = (question: string, held: { label: string; all: Station[]; from: number }) => {
    foundRef.current = held;
    const stations = held.all.slice(held.from, held.from + FOUND_PAGE);
    speak(question, VOICE.found(held.label, stations.length), undefined, {
      attachment: "found",
      stations,
      more: held.all.length > held.from + FOUND_PAGE,
    });
  };

  const find = async (question: string, query: StationQuery, mine: number) => {
    setTalk({ question, answer: null });
    setExchange("thinking");
    const stations = await findStations(query, facts?.station.name ?? "");
    if (turn.current !== mine) return;
    if (!stations) speak(question, VOICE.offlineLine);
    else if (!stations.length) speak(question, VOICE.foundNone(query.label));
    else offer(question, { label: query.label, all: stations, from: 0 });
  };

  /** Requests the keeper can act on itself. False: it is a question, answer it. */
  const act = (question: string, mine: number): boolean => {
    if (!facts) return false;
    const plan = planKeeper(question, { ...facts.station, city: facts.city });
    if (!plan) return false;
    const held = foundRef.current;
    if (plan.kind === "find") {
      void find(question, plan.find, mine);
      return true;
    }
    if (plan.kind === "pause") {
      const player = usePlayerStore.getState();
      if (player.isPlaying) player.playPause();
      speak(question, VOICE.pausedLine);
      return true;
    }
    if (!held) return false;
    if (plan.kind === "more") {
      const next = held.from + FOUND_PAGE;
      if (next >= held.all.length) speak(question, VOICE.foundAll(held.label));
      else offer(question, { ...held, from: next });
      return true;
    }
    const shown = held.all.slice(held.from, held.from + FOUND_PAGE);
    const station = plan.index < 0 ? shown[shown.length - 1] : shown[plan.index];
    if (!station || !onBoard) return false;
    onBoard(station);
    return true;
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
      await find(question, reply.find, mine);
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
