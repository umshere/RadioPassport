/**
 * The plain-English summary at the top of /admin: what happened, in a few
 * sentences a non-analyst can read, and what it might mean. Pure functions
 * over the same day → counts maps the counter store returns.
 */
export type SummaryDay = { day: string; counts: Record<string, number> };
export type Named = { name: string; n: number };

export type AdminSummary = {
  headline: string;
  rangeTitle: string | null;
  facts: Array<{ label: string; text: string }>;
  suggests: string[];
};

const fmt = (n: number) => n.toLocaleString("en-US");
const pct = (part: number, whole: number) => (whole > 0 ? Math.round((part / whole) * 100) : 0);
const visitsIn = (days: SummaryDay[]) => days.reduce((t, d) => t + (d.counts.visit ?? 0), 0);
const countIn = (days: SummaryDay[], field: string) => days.reduce((t, d) => t + (d.counts[field] ?? 0), 0);

/** "2026-12-06" → "Sun, Dec 6" (the stored days are UTC dates). */
export function dayLabel(iso: string) {
  const date = new Date(`${iso}T12:00:00Z`);
  if (Number.isNaN(date.getTime())) return iso;
  return date.toLocaleDateString("en-US", { weekday: "short", month: "short", day: "numeric", timeZone: "UTC" });
}

/** "A (52%) and B (41%)", the fewest names that cover most of the total. */
function leaders(rows: Named[], total: number, max = 3) {
  const picked: Named[] = [];
  let covered = 0;
  for (const row of rows) {
    if (picked.length >= max || (picked.length > 0 && covered >= 0.8 * total)) break;
    picked.push(row);
    covered += row.n;
  }
  const parts = picked.map((r) => `${r.name} (${pct(r.n, total)}%)`);
  if (parts.length <= 1) return parts[0] ?? "";
  return `${parts.slice(0, -1).join(", ")} and ${parts[parts.length - 1]}`;
}

function median(values: number[]) {
  if (values.length === 0) return 0;
  const sorted = [...values].sort((a, b) => a - b);
  const mid = Math.floor(sorted.length / 2);
  return sorted.length % 2 ? sorted[mid]! : (sorted[mid - 1]! + sorted[mid]!) / 2;
}

export function buildSummary(input: {
  rangeDays: number;
  rangeLabel: string;
  /** The chosen range, oldest first, today last. */
  days: SummaryDay[];
  /** The last 14 days, oldest first, whatever range is chosen. */
  lastTwoWeeks: SummaryDay[];
  countries: Named[];
  referrers: Named[];
}): AdminSummary {
  const thisWeek = visitsIn(input.lastTwoWeeks.slice(-7));
  const lastWeek = visitsIn(input.lastTwoWeeks.slice(-14, -7));
  const change = lastWeek > 0 ? Math.round(((thisWeek - lastWeek) / lastWeek) * 100) : null;

  let headline: string;
  if (thisWeek === 0) {
    headline = lastWeek > 0 ? `No visits in the last 7 days, after ${fmt(lastWeek)} the week before.` : "No visits in the last 7 days.";
  } else if (change === null) {
    headline = `${fmt(thisWeek)} ${thisWeek === 1 ? "visit" : "visits"} in the last 7 days. The week before had none.`;
  } else if (Math.abs(change) < 5) {
    headline = `${fmt(thisWeek)} visits in the last 7 days, about the same as the week before (${fmt(lastWeek)}).`;
  } else {
    headline = `${fmt(thisWeek)} visits in the last 7 days, ${change > 0 ? "up" : "down"} ${Math.abs(change)}% from ${fmt(lastWeek)} the week before.`;
  }

  const visits = visitsIn(input.days);
  const facts: AdminSummary["facts"] = [];
  if (input.rangeDays !== 7) facts.push({ label: "Visits", text: `${fmt(visits)} in all.` });

  const countryTotal = input.countries.reduce((t, c) => t + c.n, 0);
  if (countryTotal > 0) {
    const count = input.countries.length;
    facts.push({
      label: "Where",
      text:
        count === 1
          ? `All from ${input.countries[0]!.name}.`
          : `${count} countries. Most from ${leaders(input.countries, countryTotal)}.`,
    });
  }

  const best = input.days.reduce<{ day: string; n: number } | null>((top, d) => {
    const n = d.counts.visit ?? 0;
    return n > 0 && (!top || n > top.n) ? { day: d.day, n } : top;
  }, null);
  if (best) facts.push({ label: "Best day", text: `${dayLabel(best.day)}, with ${fmt(best.n)} ${best.n === 1 ? "visit" : "visits"}.` });

  const refTotal = input.referrers.reduce((t, r) => t + r.n, 0);
  if (refTotal > 0) {
    const known = refTotal < 0.95 * visits ? `Of the ${fmt(refTotal)} visits with a known source: ` : "";
    facts.push({ label: "Found us via", text: `${known}${leaders(input.referrers, refTotal, 2)}.` });
  }

  const stamps = countIn(input.days, "stamp");
  const stayed = visits > 0 ? pct(stamps, visits) : null;
  if (stayed !== null) {
    facts.push({ label: "Stayed to listen", text: `${stayed}% of visits stayed a minute or more on a station.` });
  }

  const suggests: string[] = [];
  const typical = median(input.days.map((d) => d.counts.visit ?? 0).filter((n) => n > 0));
  if (best && typical > 0 && best.n >= 20 && best.n >= 3 * typical) {
    suggests.push(
      `The best day was about ${Math.round(best.n / typical)} times a normal day. Whatever happened then (a post, a share, a mention) is worth repeating.`,
    );
  }
  if (change !== null && thisWeek > 0) {
    if (change >= 15) suggests.push("More people found Elsewhere this week. “Where visitors came from” below shows what brought them.");
    else if (change <= -15) suggests.push("Fewer visits than last week. A new post or a shared ticket is the quickest way to bring people back.");
  }
  if (stayed !== null && visits >= 30) {
    if (stayed < 25) suggests.push("Most visits end before a minute of listening, so the first station people hear matters most.");
    else if (stayed >= 50) suggests.push("Half or more of visitors stay to listen, so the radio itself is holding people.");
  }
  if (input.countries.length >= 2 && countryTotal >= 30) {
    const [a, b] = input.countries;
    if (pct(a!.n + b!.n, countryTotal) >= 85) {
      suggests.push(`Nearly everyone is in ${a!.name} or ${b!.name}, so posts timed for evenings there reach the most people.`);
    }
  }
  if (suggests.length === 0 && visits < 30) suggests.push("Too few visits yet to see a pattern. Check back after a few more days.");

  return {
    headline,
    rangeTitle: input.rangeDays === 7 ? null : input.rangeDays >= 400 ? "Everything so far" : `Last ${input.rangeLabel}`,
    facts,
    suggests: suggests.slice(0, 2),
  };
}
