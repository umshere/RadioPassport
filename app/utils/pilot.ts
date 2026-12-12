/**
 * The return ticket pilot's own counters: platform, variant and step, nothing
 * else. No station, no text, no id, no place. Kept apart from the Desk's
 * existing recommendation counters.
 */
export const PILOT_PLATFORMS = ["web", "android"] as const;
export const PILOT_VARIANTS = ["control", "treatment"] as const;
export const PILOT_STEPS = [
  "eligible",
  "impression",
  "tune",
  "audio_started",
  "listened_30s",
  "return_requested",
  "return_started",
  "tune_failed",
] as const;

export type PilotPlatform = (typeof PILOT_PLATFORMS)[number];
export type PilotVariant = (typeof PILOT_VARIANTS)[number];
export type PilotStep = (typeof PILOT_STEPS)[number];
export type PilotEvent = { platform: PilotPlatform; variant: PilotVariant; step: PilotStep };

/** The counter field for a well-formed pilot beacon, else null. Extra keys refuse the whole beacon. */
export function pilotField(body: unknown): string | null {
  if (!body || typeof body !== "object" || Array.isArray(body)) return null;
  const { event, platform, variant, step, ...rest } = body as Record<string, unknown>;
  if (event !== "pilot" || Object.keys(rest).length) return null;
  if (!(PILOT_PLATFORMS as readonly unknown[]).includes(platform)) return null;
  if (!(PILOT_VARIANTS as readonly unknown[]).includes(variant)) return null;
  if (!(PILOT_STEPS as readonly unknown[]).includes(step)) return null;
  return `pilot:${platform}:${variant}:${step}`;
}

export type PilotRow = {
  platform: PilotPlatform;
  variant: PilotVariant;
  counts: Record<PilotStep, number>;
  /** null means unknown: no denominator, or the step was never instrumented. */
  rates: { listened: number | null; started: number | null; failed: number | null; returned: number | null };
};

const rate = (top: number, bottom: number) => (bottom > 0 ? top / bottom : null);

/** Compare like with like: one row per platform and variant over the days given. */
export function pilotReport(days: ReadonlyArray<{ counts: Record<string, number> }>): PilotRow[] {
  return PILOT_PLATFORMS.flatMap((platform) =>
    PILOT_VARIANTS.map((variant) => {
      const counts = Object.fromEntries(
        PILOT_STEPS.map((step) => [
          step,
          days.reduce((sum, day) => sum + (day.counts[`pilot:${platform}:${variant}:${step}`] ?? 0), 0),
        ]),
      ) as Record<PilotStep, number>;
      // A platform that never reported an audio start cannot measure listening.
      const measured = counts.audio_started > 0;
      return {
        platform,
        variant,
        counts,
        rates: {
          listened: measured ? rate(counts.listened_30s, counts.eligible) : null,
          started: rate(counts.audio_started, counts.tune),
          failed: rate(counts.tune_failed, counts.tune),
          returned: rate(counts.return_started, counts.return_requested),
        },
      };
    }),
  );
}
