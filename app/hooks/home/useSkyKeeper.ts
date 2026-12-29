import { useCallback, useEffect, useRef, useState, type RefObject } from "react";
import { strollDistance, strollMs, takeKeeperWelcome, type KeeperWelcome } from "~/components/keeper/keeperWelcome";
import { isReducedMotion } from "~/state/motionStore";

const HOP_MS = 1100;
/** The page settles (and he is seen at his spot) before he sets off. */
const SETTLE_MS = 900;
/** Quiet this long and he stretches his legs. */
const IDLE_STROLL_MS = 16000;
/** An unanswered hello gives way to his usual line. */
const HELLO_MS = 25000;

export type Stroll = { leg: "out" | "back"; distance: number; ms: number };

/**
 * The Keeper on the home's sky: on landing he walks out along the horizon,
 * comes back, hops and says hello; later he takes the same walk when nothing
 * is going on. Where the roaming figure takes over (the ground is not drawn)
 * or motion is reduced, he does not walk.
 */
export function useSkyKeeper({
  groundRef,
  figureRef,
  hushed,
  busy,
  resting,
  line,
}: {
  groundRef: RefObject<HTMLElement>;
  figureRef: RefObject<HTMLElement>;
  hushed: boolean;
  /** His menu, the sheet, a search or a question is open: he stands still. */
  busy: boolean;
  /** Asleep: no idle walks. */
  resting: boolean;
  /** His usual line. When it changes he has news, and the hello is over. */
  line: string;
}) {
  const [stroll, setStroll] = useState<Stroll | null>(null);
  const [hopping, setHopping] = useState(false);
  const [owed, setOwed] = useState<KeeperWelcome | null>(null);
  const [hello, setHello] = useState<KeeperWelcome | null>(null);

  const startStroll = useCallback((): boolean => {
    const ground = groundRef.current?.getBoundingClientRect();
    const figure = figureRef.current?.getBoundingClientRect();
    if (!ground || !figure || isReducedMotion()) return false;
    if (ground.bottom < 0 || ground.top > window.innerHeight) return false;
    const distance = strollDistance(ground.width, figure.width);
    if (!distance) return false;
    setStroll({ leg: "out", distance, ms: strollMs(distance) });
    return true;
  }, [figureRef, groundRef]);

  // Landing: the hello is owed; he walks first if he can.
  useEffect(() => {
    const welcome = takeKeeperWelcome("sky");
    if (!welcome || hushed) return;
    const id = window.setTimeout(() => {
      setOwed(welcome);
      startStroll();
    }, SETTLE_MS);
    return () => window.clearTimeout(id);
    // Once, on landing.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (!stroll) return;
    const id = window.setTimeout(
      () => setStroll(stroll.leg === "out" ? { ...stroll, leg: "back" } : null),
      stroll.ms,
    );
    return () => window.clearTimeout(id);
  }, [stroll]);

  // Somebody wants him: he is back at his spot at once.
  useEffect(() => {
    if (busy) setStroll(null);
  }, [busy]);

  useEffect(() => {
    if (!owed || stroll) return;
    setOwed(null);
    if (hushed || busy) return;
    setHello(owed);
    if (!isReducedMotion()) setHopping(true);
  }, [busy, hushed, owed, stroll]);

  useEffect(() => {
    if (!hopping) return;
    const id = window.setTimeout(() => setHopping(false), HOP_MS);
    return () => window.clearTimeout(id);
  }, [hopping]);

  // An unanswered hello leaves by itself, so the ground keeps its height: the
  // search under it must not move beneath a thumb.
  const [heldHeight, setHeldHeight] = useState<number | null>(null);
  const endHello = useCallback(() => setHello(null), []);
  useEffect(() => {
    if (!hello) return;
    const id = window.setTimeout(() => {
      setHeldHeight(groundRef.current?.offsetHeight || null);
      endHello();
    }, HELLO_MS);
    return () => window.clearTimeout(id);
  }, [endHello, groundRef, hello]);
  useEffect(() => {
    if (hushed || busy) endHello();
  }, [busy, endHello, hushed]);
  const lastLine = useRef(line);
  useEffect(() => {
    if (lastLine.current === line) return;
    lastLine.current = line;
    endHello();
  }, [endHello, line]);

  const idle = !stroll && !hello && !owed && !hushed && !busy && !resting;
  useEffect(() => {
    if (!idle) return;
    const id = window.setInterval(() => {
      if (!document.hidden) startStroll();
    }, IDLE_STROLL_MS);
    return () => window.clearInterval(id);
  }, [idle, startStroll]);

  return { stroll, hopping, hello, endHello, heldHeight };
}
