import { create } from "~/utils/zustand-lite";

/** Minutes the sleep timer offers. Off is `null`. */
export const SLEEP_CHOICES = [15, 30, 60] as const;
export type SleepMinutes = (typeof SLEEP_CHOICES)[number];

/** The sound fades over the last stretch, then pauses. */
export const SLEEP_FADE_MS = 30_000;

type SleepTimerState = {
  minutes: SleepMinutes | null;
  endsAt: number | null;
  start: (minutes: SleepMinutes, now?: number) => void;
  cancel: () => void;
};

/** Not persisted: a reload restores the station paused, so there is nothing to put to sleep. */
export const useSleepTimerStore = create<SleepTimerState>((set) => ({
  minutes: null,
  endsAt: null,
  start: (minutes, now = Date.now()) => set({ minutes, endsAt: now + minutes * 60_000 }),
  cancel: () => set({ minutes: null, endsAt: null }),
}));

/** Volume share left at this point: 1 until the fade, then down to 0 at the end. */
export function sleepVolumeShare(remainingMs: number, fadeMs = SLEEP_FADE_MS): number {
  if (remainingMs >= fadeMs) return 1;
  if (remainingMs <= 0) return 0;
  return remainingMs / fadeMs;
}

/** Whole minutes left, rounded up, so the last minute reads 1m and not 0m. */
export function sleepMinutesLeft(endsAt: number | null, now: number): number | null {
  if (endsAt === null) return null;
  return Math.max(0, Math.ceil((endsAt - now) / 60_000));
}
