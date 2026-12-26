import { useEffect, useMemo, useRef, useState } from "react";
import { Button, Chip } from "~/components/ui/Button";
import { PaperPlaneGlyph, useSendPulse } from "~/components/ui/PaperPlaneGlyph";
import { KeeperQuietGlyph, TicketStubGlyph } from "~/components/settings/SettingsIcons";
import { shortCountry } from "~/components/radio-passport/StationRow";
import { shareStation } from "~/components/share/shareStation";
import { localSoundsForCountry } from "~/data/regionalTraditions";
import { usePlayerNoticeStore } from "~/state/playerNoticeStore";
import { useKeeperStore, type KeeperFactEntry } from "~/state/keeperStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import type { DeskJourneyAsk } from "~/components/desk/useDeskTicket";
import { FlapText } from "./FlapText";
import { foldName } from "./keeperAliases";
import { KeeperAttachment, Provenance } from "./KeeperAttachment";
import { readKeeperFact } from "./keeperFactClient";
import { keeperMusicLine, keeperOpeningLine, spokenHour, type KeeperFacts } from "./keeperFacts";
import { KEEPER_QUESTION_MAX } from "./keeperIntent";
import { keeperMoves, type Last, type Move, type MoveRole } from "./keeperMoves";
import { planMurmurs } from "./keeperMurmur";
import { findSimilar } from "./keeperSimilarClient";
import type { Similar } from "./keeperSimilar";
import { buildOpeningSparks, type KeeperSpark } from "./keeperSparks";
import { useKeeperTalk, type KeeperTurn } from "./useKeeperTalk";
import { useConfirmedArtist, useStationSubject } from "./useStationSubject";
import { VOICE } from "./keeperVoice";

const MET_KEY = "elsewhere.keeper.met";
function firstVisit(): boolean {
  try {
    return window.localStorage.getItem(MET_KEY) === null;
  } catch {
    return false;
  }
}

function MoveIcon({ role, hushed }: { role?: MoveRole; hushed?: boolean }) {
  if (!role) return null;
  if (role === "hush") return <KeeperQuietGlyph hushed={Boolean(hushed)} size={14} />;
  if (role === "ticket") return <TicketStubGlyph size={14} />;
  if (role === "similar") {
    return (
      <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
        <circle cx="8" cy="8" r="1.5" fill="currentColor" />
        <path d="M5.2 5.2a4 4 0 0 0 0 5.6M10.8 5.2a4 4 0 0 1 0 5.6M3 3a7 7 0 0 0 0 10M13 3a7 7 0 0 1 0 10" stroke="currentColor" strokeWidth="1.4" strokeLinecap="square" />
      </svg>
    );
  }
  if (role === "hop") {
    return (
      <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
        <circle cx="8" cy="8" r="5.5" stroke="currentColor" strokeWidth="1.4" />
        <path d="M8 4.8V8l2.4 1.5" stroke="currentColor" strokeWidth="1.4" strokeLinecap="square" />
      </svg>
    );
  }
  return (
    <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
      <path d="M3 2.5h10v11H3z" stroke="currentColor" strokeWidth="1.4" />
      <path d="M5.5 6h5M5.5 8.5h5M5.5 11h3" stroke="currentColor" strokeWidth="1.3" strokeLinecap="square" />
    </svg>
  );
}

function SparkIcon({ kind }: { kind: KeeperSpark["kind"] }) {
  if (kind === "artist") {
    return (
      <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
        <circle cx="8" cy="5.5" r="2.5" stroke="currentColor" strokeWidth="1.4" />
        <path d="M3.2 13.5c.6-2.6 2.3-4 4.8-4s4.2 1.4 4.8 4" stroke="currentColor" strokeWidth="1.4" strokeLinecap="square" />
      </svg>
    );
  }
  if (kind === "place") {
    return (
      <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
        <circle cx="8" cy="8" r="5.5" stroke="currentColor" strokeWidth="1.4" />
        <path d="M2.8 8h10.4M8 2.5c1.8 2 1.8 9 0 11M8 2.5c-1.8 2-1.8 9 0 11" stroke="currentColor" strokeWidth="1.2" />
      </svg>
    );
  }
  if (kind === "mood") {
    return (
      <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
        <path d="M2.5 9.5h2l1.6-4.5 2.2 6.5 1.7-3.5 1.5 1.5h2" stroke="currentColor" strokeWidth="1.4" strokeLinecap="square" strokeLinejoin="miter" />
      </svg>
    );
  }
  if (kind === "action") {
    return (
      <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
        <circle cx="8" cy="8" r="1.5" fill="currentColor" />
        <path d="M5.2 5.2a4 4 0 0 0 0 5.6M10.8 5.2a4 4 0 0 1 0 5.6M3 3a7 7 0 0 0 0 10M13 3a7 7 0 0 1 0 10" stroke="currentColor" strokeWidth="1.4" strokeLinecap="square" />
      </svg>
    );
  }
  return (
    <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
      <path d="M6 12.2V4.5l6.5-1.5v7.7" stroke="currentColor" strokeWidth="1.4" strokeLinecap="square" />
      <circle cx="4.5" cy="12.2" r="1.7" stroke="currentColor" strokeWidth="1.3" />
      <circle cx="11" cy="10.7" r="1.7" stroke="currentColor" strokeWidth="1.3" />
    </svg>
  );
}

/** The moves, wrapped (never scrolled): shared by the sheet, the desk card and the home. */
export function KeeperMoves({
  moves,
  onMove,
  className = "ew-counter-moves",
  hushed,
  kicker,
}: {
  moves: Array<{ id: string; label: string; role?: MoveRole }>;
  onMove: (id: string) => void;
  className?: string;
  hushed?: boolean;
  kicker?: string;
}) {
  if (moves.length === 0) return null;
  const list = (
    <div className={className} role="group" aria-label="Ask the keeper">
      {moves.map((move) => (
        <Chip key={move.id} className="ew-counter-move" data-role={move.role} onClick={() => onMove(move.id)}>
          {move.role ? (
            <span className="ew-counter-move-icon" aria-hidden="true">
              <MoveIcon role={move.role} hushed={hushed} />
            </span>
          ) : null}
          <span className="ew-counter-move-label">{move.label}</span>
        </Chip>
      ))}
    </div>
  );
  if (!kicker) return list;
  return (
    <div className="ew-counter-moves-group">
      <span className="ew-counter-kicker">{kicker}</span>
      {list}
    </div>
  );
}

/** "Ask me: where, when, who…" and Ask. One field for the sheet, the desk and the home. */
export function KeeperAskField({
  draft,
  onDraft,
  onSubmit,
  disabled,
  placeholder = VOICE.askPlaceholder,
  inputId,
  className = "ew-counter-field",
  autoFocus,
  onFocusChange,
  arrow = false,
}: {
  draft: string;
  onDraft: (value: string) => void;
  onSubmit: (value: string) => void;
  disabled?: boolean;
  placeholder?: string;
  inputId: string;
  className?: string;
  autoFocus?: boolean;
  onFocusChange?: (focused: boolean) => void;
  /** A round send arrow in place of the word Ask (the sheet). */
  arrow?: boolean;
}) {
  const { launched: justSent, trigger: launchSend } = useSendPulse(780);

  return (
    <form
      className={className}
      onSubmit={(event) => {
        event.preventDefault();
        const question = draft.trim().slice(0, KEEPER_QUESTION_MAX);
        if (question) {
          launchSend();
          onSubmit(question);
        }
      }}
    >
      <label htmlFor={inputId} className="sr-only">
        {VOICE.askFieldLabel}
      </label>
      <input
        id={inputId}
        type="text"
        value={draft}
        maxLength={KEEPER_QUESTION_MAX}
        autoComplete="off"
        enterKeyHint="send"
        autoFocus={autoFocus}
        disabled={disabled}
        placeholder={placeholder}
        onChange={(event) => onDraft(event.target.value)}
        onFocus={() => onFocusChange?.(true)}
        onBlur={() => onFocusChange?.(false)}
      />
      {arrow ? (
        <button
          type="submit"
          className="ew-counter-send"
          data-sent={justSent ? "true" : undefined}
          aria-label={VOICE.askSendLabel}
          disabled={disabled || !draft.trim()}
        >
          <PaperPlaneGlyph size={16} />
        </button>
      ) : (
        <Button
          type="submit"
          variant="mono"
          className="ew-keeper-ask-btn"
          data-sent={justSent ? "true" : undefined}
          disabled={disabled || !draft.trim()}
        >
          <span className="ew-keeper-ask-label">{justSent ? "Sent" : VOICE.guideAskSend}</span>
          <PaperPlaneGlyph size={16} />
        </Button>
      )}
    </form>
  );
}

function TurnBody({
  turn,
  isLatest,
  lineId,
  facts,
  plate,
  similar,
  onBoard,
  onMore,
  onShare,
  onHop,
}: {
  turn: KeeperTurn;
  isLatest: boolean;
  lineId?: string;
  facts: KeeperFacts;
  plate?: string | null;
  similar?: Similar | null;
  onBoard: (station: Station) => void;
  onMore: () => void;
  onShare: () => void;
  onHop: (hour: NonNullable<KeeperTurn["hop"]>) => void;
}) {
  const tagKind: "notebook" | "station" | null =
    turn.answer && turn.basis === "knowledge"
      ? "notebook"
      : turn.answer && turn.attachment === "onair" && facts.track
        ? "station"
        : null;

  return (
    <div className="ew-chat-turn" data-latest={isLatest ? "true" : undefined}>
      {turn.question ? <p className="ew-chat-user">{turn.question}</p> : null}
      <div className="ew-chat-keeper" data-basis={turn.basis ?? "station"}>
        {tagKind ? <Provenance kind={tagKind} /> : null}
        {turn.answer ? (
          <div className="ew-counter-answer">
            {turn.image ? (
              <img
                className="ew-counter-portrait"
                src={turn.image}
                alt={turn.topic ?? ""}
                width={76}
                height={100}
                loading="lazy"
                decoding="async"
                referrerPolicy="no-referrer"
              />
            ) : null}
            {isLatest ? (
              <FlapText
                id={lineId}
                className={`ew-counter-line${turn.answer.length > 160 ? " is-long" : ""}`}
                text={turn.answer}
              />
            ) : (
              <p className={`ew-counter-line${turn.answer.length > 160 ? " is-long" : ""}`}>
                {turn.answer}
              </p>
            )}
            {turn.stationLine ? <p className="ew-counter-note">{turn.stationLine}</p> : null}
          </div>
        ) : (
          <p className="ew-counter-line is-pending ew-chat-thinking" id={lineId}>
            <span className="ew-chat-dots" aria-hidden="true">
              <i />
              <i />
              <i />
            </span>
            <span className="sr-only">The keeper is thinking.</span>
            <span aria-hidden="true">{VOICE.askingNow}</span>
          </p>
        )}
        {turn.answer && turn.facts?.length ? (
          <ul className="ew-counter-facts">
            {turn.facts.map((fact) => (
              <li key={fact}>{fact}</li>
            ))}
          </ul>
        ) : null}
        {turn.answer && turn.pageUrl && (turn.image || turn.facts?.length) ? (
          <p className="ew-counter-source">
            <a href={turn.pageUrl} target="_blank" rel="noreferrer">
              {VOICE.factsSource}
            </a>
          </p>
        ) : null}
        {turn.answer && turn.hop ? (
          <Chip className="ew-counter-hop" onClick={() => onHop(turn.hop!)}>
            Off we go →
          </Chip>
        ) : null}
        <KeeperAttachment
          talk={turn}
          facts={facts}
          plate={plate}
          similar={similar}
          onBoard={onBoard}
          onMore={onMore}
          onShare={onShare}
        />
      </div>
    </div>
  );
}

/**
 * The counter: on the sheet, a spacious multi-turn companion thread with live
 * local sounds, context-aware starter sparks, and dynamic follow-ups. On the
 * desk card, the calm editorial prompt surface.
 */
export function KeeperCounter({
  facts,
  askEnabled,
  surface,
  plate,
  paused,
  entries,
  onLeave,
  idPrefix,
  journey,
}: {
  facts: KeeperFacts;
  askEnabled: boolean;
  surface: "sheet" | "desk";
  plate?: string | null;
  paused?: boolean;
  entries: KeeperFactEntry[];
  onLeave?: () => void;
  idPrefix: string;
  journey?: DeskJourneyAsk;
}) {
  const hushed = useKeeperStore((state) => state.hushed);
  const setHushed = useKeeperStore((state) => state.setHushed);
  const setTyping = useKeeperStore((state) => state.setTyping);
  const setExchange = useKeeperStore((state) => state.setExchange);
  const exchange = useKeeperStore((state) => state.exchange);
  const nowStation = usePlayerStore((state) => state.nowPlaying);
  const queue = usePlayerStore((state) => state.queue);
  const startStation = usePlayerStore((state) => state.startStation);
  const setNotice = usePlayerNoticeStore((state) => state.setNotice);
  const stationId = nowStation?.uuid ?? null;

  const { talk, thread, clearThread, ask, answerFromLog, tell, hopTo, interrupt, offline, limited } = useKeeperTalk({
    facts,
    askEnabled,
    entries,
    onLeave,
    onTune: (station) => startStation(station, { preserveQueue: true, autoPlay: true }),
  });
  const subject = useStationSubject(facts, askEnabled);
  const artist = useConfirmedArtist(facts.track?.artist ?? null, askEnabled);
  const [similar, setSimilar] = useState<Similar | null>(null);
  useEffect(() => {
    if (surface !== "sheet" || !nowStation) return;
    let live = true;
    setSimilar(null);
    void findSimilar(nowStation, queue).then((found) => {
      if (live) setSimilar(found);
    });
    return () => {
      live = false;
    };
    // The queue changes as stations board; the thread is about the one on air.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [stationId, surface]);

  // The sheet is about the music: only the sound's own topics (genres), never the place.
  const music = surface === "sheet";
  const candidateTopics = useMemo(
    () =>
      planMurmurs(facts)
        .flatMap((step) =>
          step.type === "fact" && (!music || step.kind === "genre")
            ? [{ kind: step.kind, name: step.name }]
            : [],
        )
        .slice(0, 4),
    [facts, music],
  );
  // Only show topic chips that we have verified actually have an answer in the notebook.
  const [verified, setVerified] = useState<{ station: string | null; names: ReadonlySet<string> }>({
    station: stationId,
    names: new Set(),
  });
  useEffect(() => {
    if (!stationId || !askEnabled || offline || candidateTopics.length === 0) return;
    let live = true;
    const held = new Set<string>(entries.map((entry) => foldName(entry.topic)));
    setVerified({ station: stationId, names: new Set(candidateTopics.filter((t) => held.has(foldName(t.name))).map((t) => foldName(t.name))) });
    for (const candidate of candidateTopics) {
      const key = foldName(candidate.name);
      if (held.has(key)) continue;
      void readKeeperFact(stationId, candidate.kind, candidate.name).then((fact) => {
        if (!live || !fact) return;
        setVerified((prev) => {
          const base = prev.station === stationId ? prev.names : new Set<string>();
          if (base.has(key)) return prev;
          return { station: stationId, names: new Set([...base, key]) };
        });
      });
    }
    return () => {
      live = false;
    };
    // Only re-check when station, mode, or notebook availability changes.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [stationId, askEnabled, offline, music]);

  const verifiedNames = verified.station === stationId ? verified.names : new Set<string>();
  const topics = useMemo(() => {
    const known = new Set<string>([...verifiedNames, ...entries.map((entry) => foldName(entry.topic))]);
    return candidateTopics.filter((t) => known.has(foldName(t.name))).map((t) => t.name);
  }, [candidateTopics, verifiedNames, entries]);

  const localSounds = useMemo(
    () => (music && facts.station.country ? localSoundsForCountry(facts.station.country, queue, 4) : []),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [music, facts.station.country, queue.length],
  );

  const sparks = useMemo(
    () =>
      buildOpeningSparks({
        facts,
        artist,
        subject: subject?.title ?? null,
        localSounds,
        hasSimilar: Boolean(similar),
        askEnabled,
        offline,
      }),
    [facts, artist, subject?.title, localSounds, similar, askEnabled, offline],
  );

  const [draft, setDraft] = useState("");
  const [asked, setAsked] = useState<{ station: string | null; ids: ReadonlySet<string> }>({ station: stationId, ids: new Set() });
  const [last, setLast] = useState<Last | null>(null);
  const scrollRef = useRef<HTMLDivElement>(null);
  const talkRef = useRef<HTMLDivElement>(null);
  const askedIds = asked.station === stationId ? asked.ids : new Set<string>();
  // Read after mount: the desk is server-rendered, and storage is not.
  const [lead, setLead] = useState(false);
  useEffect(() => setLead(firstVisit()), []);

  // The first visit's lead line is said once; closing the counter marks it met.
  useEffect(
    () => () => {
      try {
        window.localStorage.setItem(MET_KEY, "1");
      } catch {
        // He will say it again next time.
      }
    },
    [],
  );

  const mark = (id: string) =>
    setAsked((held) => ({ station: stationId, ids: new Set([...(held.station === stationId ? held.ids : []), id]) }));

  const focusTalk = () => window.requestAnimationFrame(() => talkRef.current?.focus({ preventScroll: true }));

  // Smoothly scroll the newest turn into view inside the sheet scroller.
  const latestId = thread[thread.length - 1]?.id ?? 0;
  const latestAnswerLen = thread[thread.length - 1]?.answer?.length ?? 0;
  useEffect(() => {
    if (!music || !thread.length) return;
    const scroller = scrollRef.current;
    if (!scroller) return;
    const reduced =
      typeof window !== "undefined" &&
      window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    scroller.scrollTo({
      top: scroller.scrollHeight,
      behavior: reduced ? "auto" : "smooth",
    });
  }, [music, thread.length, latestId, latestAnswerLen]);

  // Opened on a murmur he just said, or on a question already asked.
  const entryTaken = useRef(false);
  useEffect(() => {
    // Only the sheet is opened on a line or a question; the desk card never takes it.
    if (surface !== "sheet" || entryTaken.current) return;
    entryTaken.current = true;
    const taken = useKeeperStore.getState().takeSheetEntry();
    if (!taken) return;
    if (taken.line) {
      const known = entries.some((e) => e.text === taken.line!.text);
      tell(null, taken.line.text, undefined, { basis: known ? "knowledge" : "station", topic: taken.line.topic });
      setLast({ role: "murmur", topic: taken.line.topic });
    } else if (taken.ask) {
      const name = taken.ask.replace(/^Tell me about /, "");
      setLast({ role: "topic", topic: name });
      mark(`topic:${foldName(name)}`);
      void ask(taken.ask);
    }
    // Once, on mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // A typed question about a person or a place deserves the follow-ups a tapped one gets.
  const effectiveLast: Last | null =
    last?.role === "typed" && talk?.topic
      ? { role: talk.image ? "subject" : "topic", topic: talk.topic }
      : last;
  const moves = keeperMoves({
    facts,
    askEnabled,
    offline,
    subject: subject?.title ?? null,
    artist,
    topics,
    hasSimilar: Boolean(similar),
    canShare: Boolean(nowStation) && surface === "sheet",
    hushed,
    surface,
    focus: music ? "music" : undefined,
    last: effectiveLast,
    asked: askedIds,
  });

  const onShare = async () => {
    if (!nowStation) return;
    const clock = facts.hour ? spokenHour(facts.hour.clock, facts.hour.localHour) : null;
    const result = await shareStation(nowStation, clock);
    if (result === "copied") setNotice({ kind: "info", message: VOICE.shared, durationMs: 3200 });
  };

  const onMove = (id: string) => {
    journey?.cancel();
    const move = moves.find((m) => m.id === id);
    if (!move) return;
    if (move.role !== "hop" && move.role !== "hush") mark(move.id);
    runMove(move);
    if (move.role !== "hop" && move.role !== "ticket") focusTalk();
  };

  const runMove = (move: Move) => {
    switch (move.role) {
      case "subject":
        setLast({ role: "subject", topic: move.topic });
        void ask(move.question!);
        return;
      case "facts":
        setLast({ role: "facts", topic: move.topic });
        void ask(move.question!);
        return;
      case "topic":
        setLast({ role: "topic", topic: move.topic });
        if (!answerFromLog(move.topic!, move.question!)) void ask(move.question!);
        return;
      case "hop":
        hopTo(move.hour!);
        return;
      case "similar":
        if (!similar) return;
        setLast({ role: "similar" });
        tell(move.label, VOICE.similarAnswer(similar.label), undefined, { attachment: "similar" });
        return;
      case "ticket":
        void onShare();
        return;
      case "hush":
        setHushed(!hushed);
        setLast({ role: "hush" });
        tell(null, hushed ? VOICE.speakUpDone : VOICE.hushDone);
        return;
    }
  };

  const onSpark = (spark: KeeperSpark) => {
    journey?.cancel();
    if (spark.id === "action:similar" && similar) {
      mark("similar");
      setLast({ role: "similar" });
      tell(spark.label, VOICE.similarAnswer(similar.label), undefined, { attachment: "similar" });
      return;
    }
    setLast({ role: "typed" });
    void ask(spark.prompt);
  };

  const onFollowUp = (prompt: string) => {
    journey?.cancel();
    if (prompt.toLowerCase() === "more like this" && similar) {
      mark("similar");
      setLast({ role: "similar" });
      tell(prompt, VOICE.similarAnswer(similar.label), undefined, { attachment: "similar" });
      return;
    }
    setLast({ role: "typed" });
    void ask(prompt);
  };

  const board = (station: Station) => {
    startStation(station, { preserveQueue: true, autoPlay: true });
    onLeave?.();
  };

  const onSubmit = (question: string) => {
    setDraft("");
    setTyping(false);
    setLast({ role: "typed" });
    const existingAsk = () => {
      void ask(question);
      focusTalk();
    };
    const input = journey && document.getElementById(`${idPrefix}-input`);
    if (input && journey?.question(question, input, existingAsk)) {
      interrupt(true);
      setExchange("none");
      input.blur();
      return;
    }
    existingAsk();
  };

  const thinking = Boolean(talk && !talk.answer);
  const opening = paused ? VOICE.deskPaused : music ? keeperMusicLine(facts) : keeperOpeningLine(facts);
  const tagKind: "notebook" | "station" | null =
    talk?.answer && talk.basis === "knowledge" ? "notebook" : talk?.answer && talk.attachment === "onair" && facts.track ? "station" : null;
  const lineId = surface === "sheet" ? "ew-keeper-line" : undefined;
  const typing = draft.trim().length > 0;
  const fieldOff = !askEnabled;
  const placeLabel = facts.city || shortCountry(facts.station.country);
  const latestTurn = thread[thread.length - 1] ?? null;

  // Deduplicate moves against starter sparks so the empty sheet never repeats itself.
  const sparkLabels = useMemo(
    () => new Set([...sparks.prompts, ...sparks.localSounds].map((s) => s.label.toLowerCase())),
    [sparks],
  );
  const extraMoves = useMemo(
    () =>
      music
        ? moves.filter(
            (move) =>
              !(move.role === "similar" && sparks.prompts.some((s) => s.id === "action:similar")) &&
              !sparkLabels.has(move.label.toLowerCase()),
          )
        : moves,
    [music, moves, sparks.prompts, sparkLabels],
  );

  // Build deduplicated follow-up chips for the latest completed turn on the sheet.
  const followUpPrompts = useMemo(() => {
    if (!music || !latestTurn?.answer) return [];
    const seen = new Set<string>();
    const out: string[] = [];
    for (const item of latestTurn.followUps ?? []) {
      const trimmed = item.trim();
      const key = trimmed.toLowerCase();
      if (!trimmed || seen.has(key)) continue;
      seen.add(key);
      out.push(trimmed);
      if (out.length >= 3) break;
    }
    return out;
  }, [music, latestTurn]);

  const sheetPlaceholder = limited
    ? VOICE.limitedPlaceholder
    : music
      ? VOICE.askDynamicPlaceholder(placeLabel) || VOICE.askMusicPlaceholder
      : VOICE.askPlaceholder;

  return (
    <div className="ew-counter" data-surface={surface}>
      <div className="ew-counter-scroll" ref={scrollRef}>
        {music ? (
          <>
            <div className="ew-chat-opening" data-status={paused ? "paused" : "live"}>
              <div className="ew-chat-opening-head">
                <FlapText
                  id={thread.length === 0 ? lineId : undefined}
                  className="ew-counter-line ew-chat-opening-line"
                  text={opening}
                />
                {thread.length > 0 ? (
                  <button
                    type="button"
                    className="ew-chat-clear"
                    onClick={clearThread}
                  >
                    {VOICE.sheetClearThread}
                  </button>
                ) : null}
              </div>
              {thread.length === 0 ? (
                <p className="ew-counter-lead">
                  {hushed ? VOICE.hushedLine : lead ? VOICE.askMusicLead : VOICE.sheetEmptySub}
                </p>
              ) : null}
            </div>

            {thread.length === 0 ? (
              <div className="ew-chat-empty">
                {sparks.localSounds.length > 0 ? (
                  <div className="ew-chat-locals">
                    <span className="ew-counter-kicker">
                      {VOICE.sheetLocalSoundsKicker(shortCountry(facts.station.country))}
                    </span>
                    <div className="ew-chat-local-row">
                      {sparks.localSounds.map((sound) => (
                        <button
                          key={sound.id}
                          type="button"
                          className="ew-chat-local-chip"
                          onClick={() => onSpark(sound)}
                        >
                          <span className="ew-chat-local-name">{sound.label}</span>
                          {sound.subtitle ? (
                            <span className="ew-chat-local-count">
                              <i aria-hidden="true" />
                              {sound.subtitle}
                            </span>
                          ) : null}
                        </button>
                      ))}
                    </div>
                  </div>
                ) : null}

                {sparks.prompts.length > 0 && !typing ? (
                  <div className="ew-chat-sparks">
                    <span className="ew-counter-kicker">{VOICE.sheetSparksKicker}</span>
                    <div className="ew-chat-sparks-grid">
                      {sparks.prompts.map((spark) => (
                        <button
                          key={spark.id}
                          type="button"
                          className="ew-chat-spark-card"
                          data-kind={spark.kind}
                          onClick={() => onSpark(spark)}
                        >
                          <span className="ew-chat-spark-icon" aria-hidden="true">
                            <SparkIcon kind={spark.kind} />
                          </span>
                          <span className="ew-chat-spark-label">{spark.label}</span>
                        </button>
                      ))}
                    </div>
                  </div>
                ) : null}

                {!typing && extraMoves.length > 0 ? (
                  <KeeperMoves
                    moves={extraMoves}
                    onMove={onMove}
                    hushed={hushed}
                    kicker={VOICE.sheetNextKicker}
                  />
                ) : null}
              </div>
            ) : (
              <>
                <div
                  className="ew-chat-thread"
                  ref={talkRef}
                  tabIndex={-1}
                  aria-live="polite"
                  aria-busy={thinking || undefined}
                >
                  {thread.map((turn, idx) => (
                    <TurnBody
                      key={turn.id}
                      turn={turn}
                      isLatest={idx === thread.length - 1}
                      lineId={idx === thread.length - 1 ? lineId : undefined}
                      facts={facts}
                      plate={plate}
                      similar={similar}
                      onBoard={board}
                      onMore={() => void ask("more")}
                      onShare={() => void onShare()}
                      onHop={hopTo}
                    />
                  ))}
                </div>

                {!typing && !thinking && (followUpPrompts.length > 0 || moves.length > 0) ? (
                  <div className="ew-chat-followups-wrap">
                    <span className="ew-counter-kicker">{VOICE.sheetFollowUpKicker}</span>
                    <div className="ew-chat-followups">
                      {followUpPrompts.map((prompt) => (
                        <button
                          key={prompt}
                          type="button"
                          className="ew-chat-followup-chip"
                          onClick={() => onFollowUp(prompt)}
                        >
                          <span>{prompt}</span>
                          <span className="ew-chat-followup-arrow" aria-hidden="true">→</span>
                        </button>
                      ))}
                    </div>
                    {followUpPrompts.length === 0 && moves.length > 0 ? (
                      <KeeperMoves moves={moves} onMove={onMove} hushed={hushed} />
                    ) : null}
                  </div>
                ) : null}
              </>
            )}
          </>
        ) : (
          <>
            <div
              className="ew-counter-talk"
              data-status={paused ? "paused" : "live"}
              ref={talkRef}
              tabIndex={-1}
              aria-live="polite"
              aria-busy={thinking || undefined}
            >
              {talk ? (
                <>
                  {talk.question ? <p className="ew-counter-q">{talk.question}</p> : null}
                  {tagKind ? <Provenance kind={tagKind} /> : null}
                  {talk.answer ? (
                    <div className="ew-counter-answer">
                      {talk.image ? (
                        <img
                          className="ew-counter-portrait"
                          src={talk.image}
                          alt={talk.topic ?? ""}
                          width={76}
                          height={100}
                          loading="lazy"
                          decoding="async"
                          referrerPolicy="no-referrer"
                        />
                      ) : null}
                      <FlapText
                        id={lineId}
                        className={`ew-counter-line${talk.answer.length > 160 ? " is-long" : ""}`}
                        text={talk.answer}
                      />
                      {talk.stationLine ? <p className="ew-counter-note">{talk.stationLine}</p> : null}
                    </div>
                  ) : (
                    <p className="ew-counter-line is-pending" id={lineId}>
                      <span className="sr-only">The keeper is thinking.</span>
                      <span aria-hidden="true">{VOICE.askingNow}</span>
                    </p>
                  )}
                  {talk.answer && talk.facts?.length ? (
                    <ul className="ew-counter-facts">
                      {talk.facts.map((fact) => (
                        <li key={fact}>{fact}</li>
                      ))}
                    </ul>
                  ) : null}
                  {talk.answer && talk.pageUrl && (talk.image || talk.facts?.length) ? (
                    <p className="ew-counter-source">
                      <a href={talk.pageUrl} target="_blank" rel="noreferrer">
                        {VOICE.factsSource}
                      </a>
                    </p>
                  ) : null}
                  {talk.answer && talk.hop ? (
                    <Chip className="ew-counter-hop" onClick={() => hopTo(talk.hop!)}>
                      Off we go →
                    </Chip>
                  ) : null}
                  <KeeperAttachment talk={talk} facts={facts} plate={plate} similar={similar} onBoard={board} onMore={() => void ask("more")} onShare={() => void onShare()} />
                </>
              ) : (
                <>
                  <FlapText id={lineId} className="ew-counter-line" text={opening} />
                  {hushed ? <p className="ew-counter-lead">{VOICE.hushedLine}</p> : null}
                  {lead && !hushed ? <p className="ew-counter-lead">{VOICE.askLead}</p> : null}
                </>
              )}
            </div>
            {!typing && !thinking ? (
              <KeeperMoves moves={moves} onMove={onMove} hushed={hushed} />
            ) : null}
          </>
        )}
      </div>
      {fieldOff ? (
        <p className="ew-counter-closed">{VOICE.askOff}</p>
      ) : (
        <KeeperAskField
          draft={draft}
          onDraft={(value) => {
            journey?.cancel();
            const nowTyping = value.trim().length > 0;
            setDraft(value);
            setTyping(nowTyping);
            // Typing interrupts the keeper: it stops talking and listens.
            if (nowTyping && exchange === "speaking") {
              interrupt();
              setExchange("none");
            }
          }}
          onSubmit={onSubmit}
          disabled={limited}
          placeholder={sheetPlaceholder}
          arrow={music}
          inputId={`${idPrefix}-input`}
          onFocusChange={(focused) => {
            if (!focused) setTyping(false);
          }}
        />
      )}
    </div>
  );
}
