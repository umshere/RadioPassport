import { execSync } from "node:child_process";
import { createHash, timingSafeEqual } from "node:crypto";
import type { ActionFunctionArgs, LoaderFunctionArgs } from "@remix-run/node";
import { json, redirect } from "@remix-run/node";
import { useState, type ReactNode } from "react";
import { Form, useActionData, useLoaderData } from "@remix-run/react";
import { ruleClassify } from "~/components/keeper/keeperIntent";
import { trimEnv } from "~/services/ai/completeFallback";
import { adminAttempts, counterStoreKind, readCounters } from "~/services/admin/counters.server";
import { classifyKeeperQuestion, jevDecide } from "~/services/keeper/jev.server";
import { isKeeperAskEnabled } from "~/services/keeper/flag.server";
import { readTrailSummary } from "~/services/keeper/trail.server";
import { readStreamHealthReport, runStreamHealthTriage } from "~/services/health/streamHealth.server";

/**
 * /admin: a private console. It answers 404 to everyone except
 *  - a developer machine (localhost), and
 *  - a browser that opened /admin?key=<ADMIN_KEY> once; that sets a 30-day
 *    httpOnly cookie scoped to /admin and redirects to a clean URL.
 * With no ADMIN_KEY set on the server, the live site answers 404 always.
 * It shows traffic, what is switched on, and lets you test the Keeper's
 * question routing (Jev vs the keyword rules) with a real key.
 */
export const handle = { admin: true };
export const meta = () => [{ title: "Admin · Elsewhere" }, { name: "robots", content: "noindex, nofollow" }];

const COOKIE = "ew_admin";
const digest = (value: string) => createHash("sha256").update(`ew-admin:${value}`).digest();

function sameSecret(a: string, b: string) {
  return timingSafeEqual(digest(a), digest(b));
}

function adminKey() {
  return trimEnv(process.env.ADMIN_KEY);
}

function isLocal(request: Request) {
  const host = new URL(request.url).hostname;
  const local = host === "localhost" || host === "127.0.0.1" || host === "[::1]" || host === "::1";
  return local && !process.env.VERCEL;
}

function cookieValue(request: Request) {
  const match = (request.headers.get("cookie") ?? "").match(new RegExp(`(?:^|;\\s*)${COOKIE}=([^;]+)`));
  return match?.[1] ?? "";
}

function hasAccess(request: Request) {
  if (isLocal(request)) return true;
  const key = adminKey();
  return Boolean(key && sameSecret(cookieValue(request), digest(key).toString("hex")));
}

function assertAccess(request: Request) {
  if (!hasAccess(request)) throw new Response("Not Found", { status: 404 });
}

function unlockCookie(key: string) {
  return `${COOKIE}=${digest(key).toString("hex")}; Path=/admin; Max-Age=${60 * 60 * 24 * 30}; HttpOnly; Secure; SameSite=Lax`;
}

function callerId(request: Request) {
  const ip =
    request.headers.get("cf-connecting-ip")?.trim() ||
    (request.headers.get("x-forwarded-for") ?? "").split(",")[0]?.trim() ||
    "unknown";
  return digest(`caller:${ip}`).toString("hex").slice(0, 24);
}

type Test = {
  at: string;
  question: string;
  ms: number;
  routed: { intent: string; source: string; confidence: number | null };
  rules: string;
  jev: { intent: string; confidence: number | null } | { error: string } | null;
};
const recent: Test[] = [];

function git(cmd: string) {
  try {
    return execSync(cmd, { cwd: process.cwd(), stdio: ["ignore", "pipe", "ignore"] }).toString().trim();
  } catch {
    return "";
  }
}

export async function loader({ request }: LoaderFunctionArgs) {
  const given = new URL(request.url).searchParams.get("key");
  const key = adminKey();
  if (given !== null && key && sameSecret(given, key)) {
    const days = new URL(request.url).searchParams.get("days");
    const dest = days && /^\d+$/.test(days) ? `/admin?days=${days}` : "/admin";
    return redirect(dest, { headers: { "Set-Cookie": unlockCookie(key), "Cache-Control": "no-store" } });
  }
  // No access yet: ask for the code. The server has no code set → still a 404.
  if (!hasAccess(request)) {
    if (!key) throw new Response("Not Found", { status: 404 });
    return json({ locked: true as const }, { headers: { "Cache-Control": "no-store" } });
  }
  const asked = Number(new URL(request.url).searchParams.get("days"));
  const rangeDays = RANGES.some((r) => r.days === asked) ? asked : 30;
  const tab = tabFrom(new URL(request.url).searchParams.get("tab"));
  // Twice the range, so each total can be set against the period before it.
  const compare = rangeDays <= 90;
  let storeError = false;
  const [allDays, trails, streamHealth] = await Promise.all([
    readCounters(compare ? rangeDays * 2 : rangeDays).catch(() => {
      storeError = true;
      return [] as Awaited<ReturnType<typeof readCounters>>;
    }),
    readTrailSummary(8),
    readStreamHealthReport(),
  ]);
  const flag = (name: string) => Boolean(trimEnv(process.env[name]));
  return json({
    store: counterStoreKind(),
    storeError,
    tab,
    rangeDays,
    counters: allDays.slice(-rangeDays),
    previous: compare ? previousPeriod(allDays.slice(0, -rangeDays)) : null,
    trails,
    streamHealth,
    system: {
      commit: trimEnv(process.env.BUILD_COMMIT) || git("git rev-parse --short HEAD"),
      subject: trimEnv(process.env.BUILD_SUBJECT) || git("git log -1 --pretty=%s"),
      node: process.version,
      keeperAsk: isKeeperAskEnabled(),
      jevKey: flag("TYPESAFE_API_KEY"),
      aiProvider: process.env.AI_PROVIDER ?? "(default)",
      providers: {
        heuristics: flag("HEURISTICS_API_KEY"),
        openai: flag("OPENAI_API_KEY"),
        gemini: flag("GEMINI_API_KEY"),
        openrouter: flag("OPENROUTER_API_KEY"),
      },
      redis: flag("KV_REST_API_URL") || flag("UPSTASH_REDIS_REST_URL"),
    },
    recent,
  }, { headers: { "Cache-Control": "no-store" } });
}

export async function action({ request }: ActionFunctionArgs) {
  const form = await request.formData();
  if (form.get("intent") === "unlock") {
    const key = adminKey();
    if (!key) throw new Response("Not Found", { status: 404 });
    const attempts = await adminAttempts(callerId(request));
    if (attempts.blocked) return json({ gateError: "Too many tries. Wait an hour." }, { status: 429 });
    if (!sameSecret(String(form.get("code") ?? "").trim(), key)) {
      await attempts.fail();
      return json({ gateError: "Not that one." }, { status: 401 });
    }
    const days = new URL(request.url).searchParams.get("days");
    const dest = days && /^\d+$/.test(days) ? `/admin?days=${days}` : "/admin";
    return redirect(dest, { headers: { "Set-Cookie": unlockCookie(key), "Cache-Control": "no-store" } });
  }
  assertAccess(request);
  if (form.get("intent") === "health_triage") {
    await runStreamHealthTriage({ limit: 24 });
    return json({ ok: true, healthChecked: true });
  }
  const question = String(form.get("question") ?? "").trim().slice(0, 200);
  if (!question) return json({ error: "Type a question first." });
  const started = performance.now();
  const routed = await classifyKeeperQuestion(question);
  const ms = Math.round(performance.now() - started);
  const apiKey = trimEnv(process.env.TYPESAFE_API_KEY);
  let jev: Test["jev"] = null;
  if (apiKey) {
    try {
      jev = await jevDecide(question, { apiKey });
    } catch (error) {
      jev = { error: error instanceof Error ? error.message : "failed" };
    }
  }
  recent.unshift({ at: new Date().toISOString(), question, ms, routed, rules: ruleClassify(question), jev });
  recent.length = Math.min(recent.length, 20);
  return json({ ok: true });
}

/** The period before, or null when counting had not started by then (an unfair comparison). */
function previousPeriod(days: Array<{ day: string; counts: Record<string, number> }>) {
  const started = days.findIndex((d) => Object.keys(d.counts).length > 0);
  return started >= 0 && started <= 2 ? days : null;
}

const RANGES = [
  { days: 7, label: "7 days" },
  { days: 30, label: "30 days" },
  { days: 90, label: "90 days" },
  { days: 400, label: "Everything" },
];

/** The journey, in the order people live it. */
const STEPS: Array<{ field: string; label: string; plain: string }> = [
  { field: "visit", label: "Opened Elsewhere", plain: "Once per browser per day." },
  { field: "land", label: "Started a station", plain: "Each time a station was tuned and played." },
  { field: "stamp", label: "Earned a passport stamp", plain: "Stayed about a minute, so the Keeper stamped the city." },
  { field: "keeper_open", label: "Opened the Keeper", plain: "Tapped the clerk for his sheet." },
  { field: "keeper_ask", label: "Asked the Keeper something", plain: "Typed a question (home or desk)." },
  { field: "ticket_open", label: "Opened a ticket", plain: "Looked at the ticket for a station." },
  { field: "ticket_share", label: "Sent a ticket", plain: "Shared it through the phone or Mac share menu." },
  { field: "tune_join", label: "A friend arrived from a ticket or link", plain: "Opened a shared link and landed on the station." },
];

const OTHER_ACTIONS: Array<[string, string]> = [
  ["ticket_copy", "Copied a ticket or its link"],
  ["ticket_save", "Saved a ticket image"],
  ["desk_view", "Opened the desk page"],
  ["station_share", "Shared a station"],
  ["room_create", "Opened a live room"],
  ["room_join", "Joined a live room"],
];

const RECOMMENDATION_ACTIONS: Array<[string, string]> = [
  ["desk_rec_eligible", "Desk recommendation available"],
  ["desk_rec_impression", "Recommendation at least half visible"],
  ["desk_rec_see_all", "Opened the recommendation shelf"],
  ["desk_rec_tune", "Tapped a Desk recommendation"],
  ["desk_rec_audio_started", "A suggested station started playing"],
  ["desk_rec_listened_30s", "Listened continuously for 30 seconds"],
];

const PAGE_NAMES: Record<string, string> = {
  home: "Home (the departures hall)",
  desk: "The desk (/listen)",
  artist: "Artist pages",
  genre: "Genre skies",
  about: "About",
  ticket: "A shared ticket page",
  other: "Anything else",
};

const REFERRER_NAMES: Record<string, string> = {
  instagram: "Instagram",
  facebook: "Facebook",
  threads: "Threads",
  whatsapp: "WhatsApp",
  x: "X / Twitter",
  reddit: "Reddit",
  youtube: "YouTube",
  tiktok: "TikTok",
  google: "Google",
  search: "Other search",
  other: "Other links",
  direct: "Direct / unknown",
};

function referrerRows(days: Array<{ counts: Record<string, number> }>) {
  const totals = new Map<string, number>();
  for (const d of days) {
    for (const [field, n] of Object.entries(d.counts)) {
      if (field.startsWith("ref:")) {
        const key = field.slice(4);
        totals.set(key, (totals.get(key) ?? 0) + n);
      }
    }
  }
  return [...totals.entries()]
    .sort((a, b) => b[1] - a[1])
    .map(([key, n]) => ({ key, n, name: REFERRER_NAMES[key] ?? key }));
}

const sum = (days: Array<{ counts: Record<string, number> }>, field: string) =>
  days.reduce((total, d) => total + (d.counts[field] ?? 0), 0);

const flagOf = (code: string) =>
  String.fromCodePoint(...[...code.toUpperCase()].map((c) => 0x1f1a5 + c.charCodeAt(0)));

function countryRows(days: Array<{ counts: Record<string, number> }>) {
  const totals = new Map<string, number>();
  for (const d of days) {
    for (const [field, n] of Object.entries(d.counts)) {
      if (field.startsWith("country:")) totals.set(field.slice(8), (totals.get(field.slice(8)) ?? 0) + n);
    }
  }
  let names: Intl.DisplayNames | null = null;
  try {
    names = new Intl.DisplayNames(["en"], { type: "region" });
  } catch {
    names = null;
  }
  return [...totals.entries()]
    .sort((a, b) => b[1] - a[1])
    .map(([code, n]) => ({ code, n, name: names?.of(code) ?? code }));
}

function Bar({ value, max, tone = "foil" }: { value: number; max: number; tone?: "foil" | "dust" }) {
  const width = max > 0 ? Math.max(value > 0 ? 2 : 0, Math.round((value / max) * 100)) : 0;
  return (
    <span className="adm-bar" data-tone={tone} aria-hidden="true">
      <i style={{ width: `${width}%` }} />
    </span>
  );
}

type AdminTab = "overview" | "visitors" | "journey" | "streams" | "system";

const TABS: Array<{ id: AdminTab; label: string }> = [
  { id: "overview", label: "Overview" },
  { id: "visitors", label: "Visitors" },
  { id: "journey", label: "Journey" },
  { id: "streams", label: "Streams" },
  { id: "system", label: "System" },
];

function tabFrom(value: string | null): AdminTab {
  return TABS.find((t) => t.id === value)?.id ?? "overview";
}

const CF_ACCOUNT = "https://dash.cloudflare.com/85a769bf4c63f8b044252ba1c4278682";

/** "2026-12-26" → "Sat 26 Dec" (days are UTC). */
function dayLabel(day: string) {
  return new Date(`${day}T00:00:00Z`).toLocaleDateString("en-GB", {
    weekday: "short",
    day: "numeric",
    month: "short",
    timeZone: "UTC",
  });
}

function Tile({ label, now, before, children }: { label: string; now: number; before: number | null; children: ReactNode }) {
  return (
    <div>
      <span>{label}</span>
      <b>{now}</b>
      <small>{children}</small>
      {before !== null ? (
        <small className="adm-delta" data-up={now > before || undefined}>
          {now === before ? "Same as" : now > before ? `▲ ${now - before} on` : `▼ ${before - now} on`} the period before ({before})
        </small>
      ) : null}
    </div>
  );
}

const CAPTURED_GROUPS: Array<{ title: string; items: Array<[string, string]> }> = [
  {
    title: "Traffic & Geography",
    items: [
      ["visit", "One per browser per UTC day (localStorage date flag, no user ID)."],
      ["pageview:<bucket>", "Route bucket: home, desk, artist, genre, about, ticket, other."],
      ["ref:<source>", "Coarse source (instagram, google, whatsapp, direct, etc.) from utm_source or referrer host."],
      ["country:<ISO>", "Two-letter country code from Cloudflare cf-ipcountry (no IP kept)."],
    ],
  },
  {
    title: "Listening & Keeper",
    items: [
      ["land", "Each time a station stream starts playing."],
      ["stamp", "Listener stayed ~1 minute and earned a passport stamp."],
      ["keeper_open / keeper_ask", "Opened the Keeper sheet or asked a question."],
      ["ew:trail:<fromId>", "Anonymous A → B station hop after lingering ≥ 90s on A (90-day TTL)."],
    ],
  },
  {
    title: "Sharing & Recommendations",
    items: [
      ["ticket_open / share / copy / save", "Ticket card opens, native shares, link copies, and image saves."],
      ["room_create / room_join", "Listen Together live room opens and guest joins (zero accounts)."],
      ["tune_join:ticket | link", "Friend landed via a shared ticket or direct station link."],
      ["desk_rec_*", "Desk recommendation eligibility, visibility, tap, playback start, and 30s listen."],
      ["pilot:<platform>:<variant>:<step>", "Return-ticket experiment funnel across web and Android."],
    ],
  },
];

function buildInsights(input: {
  visits: number;
  lands: number;
  stamps: number;
  keeperOpens: number;
  keeperAsks: number;
  ticketsShared: number;
  joined: number;
  countries: Array<{ code: string; name: string; n: number }>;
  countryTotal: number;
  referrers: Array<{ key: string; name: string; n: number }>;
  referrerTotal: number;
  days: Array<{ day: string; counts: Record<string, number> }>;
  trails: { activeSources: number; topEdges: Array<{ fromName: string; toName: string; count: number }> };
}) {
  const facts: Array<{ tag: string; text: string }> = [];
  if (input.visits > 0) {
    const stampPct = Math.round((input.stamps / input.visits) * 100);
    const landsPerVisit = (input.lands / input.visits).toFixed(1);
    facts.push({
      tag: "Stickiness",
      text: `${stampPct}% of visits earned a passport stamp (stayed ≥ 1 min), averaging ${landsPerVisit} station starts per visit.`,
    });
  }
  if (input.referrers.length > 0 && input.referrerTotal > 0) {
    const top = input.referrers[0]!;
    const pct = Math.round((top.n / input.referrerTotal) * 100);
    facts.push({
      tag: "Top gateway",
      text: `${top.name} brought ${pct}% of tracked visits (${top.n} of ${input.referrerTotal}).`,
    });
  }
  if (input.countries.length > 0 && input.countryTotal > 0) {
    const top = input.countries[0]!;
    const pct = Math.round((top.n / input.countryTotal) * 100);
    facts.push({
      tag: "Top country",
      text: `${flagOf(top.code)} ${top.name} leads with ${pct}% of visits across ${input.countries.length} ${input.countries.length === 1 ? "country" : "countries"}.`,
    });
  }
  const peak = input.days.reduce<{ day: string; n: number } | null>((best, d) => {
    const n = d.counts.visit ?? 0;
    return !best || n > best.n ? { day: d.day, n } : best;
  }, null);
  if (peak && peak.n > 0) {
    facts.push({
      tag: "Peak day",
      text: `Busiest day in this range was ${dayLabel(peak.day)} with ${peak.n} ${peak.n === 1 ? "visit" : "visits"}.`,
    });
  }
  if (input.keeperOpens > 0) {
    const askPct = Math.round((input.keeperAsks / input.keeperOpens) * 100);
    facts.push({
      tag: "Keeper",
      text: `${askPct}% of Keeper opens turned into a question (${input.keeperAsks} questions from ${input.keeperOpens} opens).`,
    });
  }
  if (input.trails.topEdges.length > 0) {
    const edge = input.trails.topEdges[0]!;
    facts.push({
      tag: "Community trail",
      text: `Most-followed hop: ${edge.fromName} → ${edge.toName} (${edge.count}×), across ${input.trails.activeSources} active trail stations.`,
    });
  } else if (input.ticketsShared > 0 || input.joined > 0) {
    facts.push({
      tag: "Word of mouth",
      text: `${input.ticketsShared} tickets sent and ${input.joined} friends arrived from shared links.`,
    });
  }
  return facts.slice(0, 4);
}

export default function Admin() {
  const data = useLoaderData<typeof loader>();
  const result = useActionData<typeof action>();
  const [tab, setTab] = useState<AdminTab>("tab" in data ? data.tab : "overview");
  const [picked, setPicked] = useState<string | null>(null);
  if ("locked" in data) return <Gate error={result && "gateError" in result ? result.gateError : null} />;
  const days = data.counters;
  const s = data.system;
  const yes = (v: boolean) => (v ? "on" : "off");
  const visits = sum(days, "visit");
  const lands = sum(days, "land");
  const stamps = sum(days, "stamp");
  const keeperOpens = sum(days, "keeper_open");
  const keeperAsks = sum(days, "keeper_ask");
  const ticketsShared = sum(days, "ticket_share");
  const stepCounts = STEPS.map((step) => ({ ...step, n: sum(days, step.field) }));
  const top = Math.max(1, ...stepCounts.map((step) => step.n));
  const countries = countryRows(days);
  const countryTotal = countries.reduce((t, c) => t + c.n, 0);
  const referrers = referrerRows(days);
  const referrerTotal = referrers.reduce((t, r) => t + r.n, 0);
  const maxDay = Math.max(1, ...days.map((d) => d.counts.visit ?? 0));
  const pages = Object.keys(PAGE_NAMES).map((k) => ({ k, n: sum(days, `pageview:${k}`) }));
  const maxPage = Math.max(1, ...pages.map((p) => p.n));
  const before = (field: string) => (data.previous ? sum(data.previous, field) : null);
  const shown = days.find((d) => d.day === picked) ?? days[days.length - 1];
  const chooseTab = (next: AdminTab) => {
    setTab(next);
    // Keep the tab in the address, so a reload or a new range stays on it.
    const url = new URL(window.location.href);
    url.searchParams.set("tab", next);
    window.history.replaceState(window.history.state, "", url);
    window.scrollTo(0, 0);
  };
  const rangeLabel = RANGES.find((r) => r.days === data.rangeDays)?.label ?? `${data.rangeDays} days`;
  const joined = sum(days, "tune_join");
  const eligibleRecommendations = sum(days, "desk_rec_eligible");
  const sustainedRecommendationListens = sum(days, "desk_rec_listened_30s");
  const insights = buildInsights({
    visits,
    lands,
    stamps,
    keeperOpens,
    keeperAsks,
    ticketsShared,
    joined,
    countries,
    countryTotal,
    referrers,
    referrerTotal,
    days,
    trails: data.trails,
  });

  return (
    <main className="adm">
      <style dangerouslySetInnerHTML={{ __html: CSS }} />
      <header className="adm-head">
        <div>
          <h1>How Elsewhere is doing</h1>
          <p className="adm-sub">
            {tab === "streams" ? "Station streams" : tab === "system" ? `Build ${s.commit || "dev"}` : `${rangeLabel} · days are UTC`}
          </p>
        </div>
        <nav>
          <a href="https://elsewheremusic.com" target="_blank" rel="noreferrer">Live site ↗</a>
          <a href={`${CF_ACCOUNT}/web-analytics`} target="_blank" rel="noreferrer">Cloudflare visits ↗</a>
        </nav>
      </header>

      <nav className="adm-tabs" aria-label="Dashboard sections">
        {TABS.map((t) => (
          <button
            key={t.id}
            type="button"
            aria-current={tab === t.id ? "page" : undefined}
            data-on={tab === t.id || undefined}
            onClick={() => chooseTab(t.id)}
          >
            {t.label}
          </button>
        ))}
      </nav>

      {tab === "overview" || tab === "visitors" || tab === "journey" ? (
        <Form method="get" reloadDocument className="adm-range" aria-label="Time range">
          <input type="hidden" name="tab" value={tab} />
          {RANGES.map((r) => (
            <button
              type="submit"
              key={r.days}
              name="days"
              value={r.days}
              aria-pressed={r.days === data.rangeDays}
              data-on={r.days === data.rangeDays || undefined}
            >
              {r.label}
            </button>
          ))}
        </Form>
      ) : null}

      {data.storeError ? (
        <p className="note" role="alert">The counter store did not answer, so these numbers are missing, not zero. Reload in a minute.</p>
      ) : data.store !== "redis" ? (
        <p className="note">
          {data.store === "file"
            ? "These counts are from this machine only. The live site's visitors are on the live /admin."
            : "No store is connected, so nothing is being counted."}
        </p>
      ) : null}

      {tab === "overview" ? (
        <>
          <section className="adm-tiles" aria-label="Summary">
            <Tile label="Visits" now={visits} before={before("visit")}>
              {countries.length ? `${countries.length} ${countries.length === 1 ? "country" : "countries"}` : "No countries yet"}
            </Tile>
            <Tile label="Stations started" now={lands} before={before("land")}>
              {visits > 0 ? `${(lands / visits).toFixed(1)} per visit` : "Waiting for plays"}
            </Tile>
            <Tile label="Passport stamps" now={stamps} before={before("stamp")}>
              {visits > 0 ? `${Math.round((stamps / visits) * 100)} per 100 visits` : "Stayed about a minute"}
            </Tile>
            <Tile label="Tickets sent" now={ticketsShared} before={before("ticket_share")}>
              {joined} {joined === 1 ? "friend" : "friends"} arrived
            </Tile>
          </section>

          <section className="adm-card">
            <h2>Visits by day</h2>
            {shown ? (
              <p className="adm-day-read" aria-live="polite">
                <b>{shown.counts.visit ?? 0}</b> {(shown.counts.visit ?? 0) === 1 ? "visit" : "visits"} on {dayLabel(shown.day)},{" "}
                {shown.counts.land ?? 0} {(shown.counts.land ?? 0) === 1 ? "station" : "stations"} started
              </p>
            ) : null}
            <div className="adm-days" role="group" aria-label={`Visits per day, ${rangeLabel}. Pick a day to read it.`}>
              {days.map((d) => (
                <button
                  type="button"
                  key={d.day}
                  aria-label={`${dayLabel(d.day)}: ${d.counts.visit ?? 0} visits`}
                  aria-pressed={d.day === shown?.day}
                  onClick={() => setPicked(d.day)}
                >
                  <i style={{ height: `${Math.max(2, ((d.counts.visit ?? 0) / maxDay) * 100)}%` }} />
                </button>
              ))}
            </div>
            <p className="adm-days-ends" aria-hidden="true">
              <span>{days[0] ? dayLabel(days[0].day) : ""}</span>
              <span>Tap a bar to read it</span>
              <span>Today</span>
            </p>
            <p className="note">
              One visit is one browser on one day. Cloudflare counts differently, so its number will not match.
            </p>
          </section>

          {insights.length > 0 ? (
            <section className="adm-insights" aria-label="Worth knowing">
              {insights.map((fact) => (
                <article key={fact.tag} className="adm-insight">
                  <span>{fact.tag}</span>
                  <p>{fact.text}</p>
                </article>
              ))}
            </section>
          ) : null}
        </>
      ) : null}

      {tab === "visitors" ? (
        <div className="adm-grid">
          <div className="adm-stack">
            <section className="adm-card">
              <h2>Where visitors came from</h2>
              {referrers.length === 0 ? (
                <p className="note">
                  No source buckets yet. New visits record a coarse bucket (Instagram, Google, WhatsApp, direct) from referrer or <code>utm_source</code>.
                </p>
              ) : (
                <ul className="adm-countries is-refs">
                  {referrers.map((r) => (
                    <li key={r.key}>
                      <span className="adm-country">{r.name}</span>
                      <Bar value={r.n} max={referrers[0]!.n} tone="foil" />
                      <b>{r.n}</b>
                      <small>{Math.round((r.n / referrerTotal) * 100)}%</small>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="adm-card">
              <h2>Where visitors are</h2>
              {countries.length === 0 ? (
                <p className="note">No countries yet. Recorded from Cloudflare <code>cf-ipcountry</code>; no IP is kept.</p>
              ) : (
                <ul className="adm-countries">
                  {countries.slice(0, 15).map((c) => (
                    <li key={c.code}>
                      <span className="adm-flag" aria-hidden="true">{flagOf(c.code)}</span>
                      <span className="adm-country">{c.name}</span>
                      <Bar value={c.n} max={countries[0]!.n} tone="dust" />
                      <b>{c.n}</b>
                      <small>{Math.round((c.n / countryTotal) * 100)}%</small>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>

          <section className="adm-card">
            <h2>Pages viewed</h2>
            <ul className="adm-countries is-pages">
              {pages.map((p) => (
                <li key={p.k}>
                  <span className="adm-country">{PAGE_NAMES[p.k]}</span>
                  <Bar value={p.n} max={maxPage} tone="dust" />
                  <b>{p.n}</b>
                </li>
              ))}
            </ul>
          </section>
        </div>
      ) : null}

      {tab === "journey" ? (
        <div className="adm-grid">
          <section className="adm-card">
            <h2>The journey</h2>
            <p className="note">What people do, in the order they do it.</p>
            <ol className="adm-steps">
              {stepCounts.map((step, i) => (
                <li key={step.field}>
                  <div className="adm-step-top">
                    <span className="adm-step-n">{i + 1}</span>
                    <span className="adm-step-label">{step.label}</span>
                    <b>{step.n}</b>
                  </div>
                  <Bar value={step.n} max={top} />
                  <small>
                    {step.plain}
                    {step.field !== "visit" && visits > 0 ? ` About ${Math.round((step.n / visits) * 100)} per 100 visits.` : ""}
                    {step.field === "tune_join" && step.n > 0
                      ? ` ${sum(days, "tune_join:ticket")} from a ticket, ${sum(days, "tune_join:link")} from a plain link.`
                      : ""}
                  </small>
                </li>
              ))}
            </ol>
            <details className="adm-more">
              <summary>Other actions</summary>
              <table>
                <tbody>
                  {OTHER_ACTIONS.map(([field, label]) => (
                    <tr key={field}><td>{label}</td><td>{sum(days, field)}</td></tr>
                  ))}
                </tbody>
              </table>
            </details>
          </section>

          <div className="adm-stack">
            <section className="adm-card">
              <h2>Community trails</h2>
              <p className="note">
                Anonymous A → B station hops recorded after a listener lingers ≥ 90s on A. Used to rank “More like this”.
              </p>
              {data.trails.topEdges.length === 0 ? (
                <p className="note">No trails recorded yet ({data.trails.activeSources} active keys).</p>
              ) : (
                <table>
                  <thead><tr><th>From</th><th>Next station</th><th>Hops</th></tr></thead>
                  <tbody>
                    {data.trails.topEdges.map((edge) => (
                      <tr key={`${edge.fromId}:${edge.toId}`}>
                        <td>{edge.fromName}</td>
                        <td>{edge.toName}</td>
                        <td>{edge.count}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </section>

            <section className="adm-card">
              <h2>Desk recommendations</h2>
              <p className="note">
                {eligibleRecommendations
                  ? `${((sustainedRecommendationListens / eligibleRecommendations) * 100).toFixed(1)}% of eligible Desk visits led to 30s on a suggested station.`
                  : "No eligible Desk visits counted in this range yet."}
              </p>
              <table aria-label="Desk recommendation counts">
                <tbody>
                  {RECOMMENDATION_ACTIONS.map(([field, label]) => (
                    <tr key={field}><th scope="row">{label}</th><td>{sum(days, field)}</td></tr>
                  ))}
                </tbody>
              </table>
            </section>
          </div>
        </div>
      ) : null}

      {tab === "streams" ? (
        <div className="adm-grid">
          <section className="adm-card">
            <h2>Stream check</h2>
            <p className="note">
              Featured and curated stations are checked every 3 hours. Checking never interrupts anyone listening.
            </p>
            <Form method="post" className="adm-form">
              <button type="submit" name="intent" value="health_triage">
                Run stream check
              </button>
            </Form>
            {result && "healthChecked" in result ? (
              <p className="note">Check complete.</p>
            ) : null}
            {data.streamHealth ? (
              <table>
                <tbody>
                  <tr><td>Checked</td><td>{data.streamHealth.checkedAt}</td></tr>
                  <tr><td>Total probed</td><td>{data.streamHealth.total}</td></tr>
                  <tr><td>Healthy (HTTPS)</td><td>{data.streamHealth.ok}</td></tr>
                  <tr><td>Slow (&gt; 1.8s)</td><td>{data.streamHealth.slow}</td></tr>
                  <tr><td>Down</td><td>{data.streamHealth.down}</td></tr>
                  <tr><td>HTTP-only</td><td>{data.streamHealth.mixedContent}</td></tr>
                </tbody>
              </table>
            ) : (
              <p className="note">No stream health report recorded yet. Run a check, or wait for the next one.</p>
            )}
          </section>

          <section className="adm-card">
            <h2>Flagged stations</h2>
            {!data.streamHealth ? (
              <p className="note">Nothing checked yet.</p>
            ) : data.streamHealth.flagged.length === 0 ? (
              <p className="note">No flagged stations in the latest check.</p>
            ) : (
              <table>
                <thead>
                  <tr><th>Station</th><th>Country</th><th>Status</th><th>Latency</th><th>Reason</th></tr>
                </thead>
                <tbody>
                  {data.streamHealth.flagged.map((row) => (
                    <tr key={row.uuid}>
                      <td>{row.name}</td>
                      <td>{row.country}</td>
                      <td>{row.status}</td>
                      <td>{row.latencyMs !== null ? `${row.latencyMs}ms` : "—"}</td>
                      <td><code>{row.reason}</code></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </section>
        </div>
      ) : null}

      {tab === "system" ? (
        <div className="adm-grid">
          <section className="adm-card">
            <h2>Test the Keeper</h2>
            <p className="note">
              Ask switch: <b>{yes(s.keeperAsk)}</b> · Jev key: <b>{s.jevKey ? "set" : "missing"}</b>.
            </p>
            <Form method="post" className="adm-form">
              <input name="question" placeholder="who is singing this?" maxLength={200} autoComplete="off" />
              <button type="submit">Route it</button>
            </Form>
            {result && "error" in result ? <p className="note">{result.error}</p> : null}
            <table>
              <thead><tr><th>Question</th><th>Used</th><th>Jev</th><th>Rules</th><th>ms</th></tr></thead>
              <tbody>
                {data.recent.length === 0 ? (
                  <tr><td colSpan={5}>No tests yet this session.</td></tr>
                ) : (
                  data.recent.map((t) => (
                    <tr key={t.at + t.question}>
                      <td>{t.question}</td>
                      <td>{t.routed.intent} <em>({t.routed.source}{t.routed.confidence !== null ? ` ${Math.round(t.routed.confidence * 100)}%` : ""})</em></td>
                      <td>{t.jev === null ? "no key" : "error" in t.jev ? t.jev.error : `${t.jev.intent}${t.jev.confidence !== null ? ` ${Math.round(t.jev.confidence * 100)}%` : ""}`}</td>
                      <td>{t.rules}</td>
                      <td>{t.ms}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </section>

          <div className="adm-stack">
            <section className="adm-card">
              <h2>System</h2>
              <table>
                <tbody>
                  <tr><td>Build</td><td>{s.commit} · {s.subject}</td></tr>
                  <tr><td>Node</td><td>{s.node}</td></tr>
                  <tr><td>Keeper questions</td><td>{yes(s.keeperAsk)}</td></tr>
                  <tr><td>Jev (TypeSafe) key</td><td>{s.jevKey ? "set" : "missing"}</td></tr>
                  <tr><td>AI provider</td><td>{s.aiProvider}</td></tr>
                  {Object.entries(s.providers).map(([name, on]) => (
                    <tr key={name}><td>{name} key</td><td>{on ? "set" : "missing"}</td></tr>
                  ))}
                  <tr><td>Counter store (redis)</td><td>{s.redis ? "connected" : "not set"}</td></tr>
                </tbody>
              </table>
            </section>

            <section className="adm-card">
              <h2>Preview a ticket</h2>
              <Form method="get" className="adm-form" onSubmit={(e) => { e.preventDefault(); const v = (e.currentTarget.elements.namedItem("uuid") as HTMLInputElement).value.trim(); if (v) window.open(`/ticket/${v}.png`, "_blank"); }}>
                <input name="uuid" placeholder="station uuid" autoComplete="off" />
                <button type="submit">Open ticket</button>
              </Form>
            </section>
          </div>
        </div>
      ) : null}

      {tab === "system" ? (
        <details className="adm-more">
          <summary>What we count, and what we never do</summary>
          <div className="adm-grid">
          {CAPTURED_GROUPS.map((group) => (
            <section key={group.title} className="adm-card">
              <h2>{group.title}</h2>
              <table>
                <tbody>
                  {group.items.map(([key, desc]) => (
                    <tr key={key}><td><code>{key}</code></td><td>{desc}</td></tr>
                  ))}
                </tbody>
              </table>
            </section>
          ))}
          <section className="adm-card">
            <h2>Never captured & how it helps</h2>
            <p className="note">
              Zero IP addresses, zero user IDs, zero raw URLs, zero search queries, and Do Not Track is respected.
            </p>
            <p className="note">
              Community trails already power <b>More like this</b> so listeners land on stations real people stayed on next, while referrer and stamp ratios show which campaigns bring true listeners rather than bounces.
            </p>
          </section>
          </div>
        </details>
      ) : null}
    </main>
  );
}

function Gate({ error }: { error: string | null }) {
  return (
    <main className="adm adm-gate">
      <style dangerouslySetInnerHTML={{ __html: CSS }} />
      <Form method="post" reloadDocument className="adm-form">
        <input type="hidden" name="intent" value="unlock" />
        <input
          name="code"
          type="password"
          autoComplete="off"
          autoFocus
          placeholder="Code"
          aria-label="Admin code"
        />
        <button type="submit">Enter</button>
      </Form>
      {error ? <p className="note" role="alert">{error}</p> : null}
    </main>
  );
}

// Set as raw HTML: React escapes quotes in <style> text on the server, which broke
// the fonts and made the browser rebuild the page on every load.
const CSS = `
.adm.adm-gate{max-width:360px;padding-top:38vh}
.adm-sub{margin:4px 0 0;color:var(--ew-dust);font:500 11px/1.4 "Azeret Mono",monospace;letter-spacing:.08em}
.adm-range,.adm-tabs{display:flex;gap:6px;margin:0 0 14px}
.adm-range button,.adm-tabs button{flex:1;min-height:44px;padding:0 6px;border:1px solid var(--ew-foil-line);background:none;color:var(--ew-dust);font:500 12px/1.1 "Schibsted Grotesk",sans-serif;cursor:pointer;border-radius:0}
.adm-range button[data-on],.adm-tabs button[data-on]{border-color:var(--ew-foil);color:var(--ew-foil)}
.adm button:focus-visible,.adm a:focus-visible,.adm input:focus-visible,.adm summary:focus-visible{outline:2px solid var(--ew-foil);outline-offset:2px}
.adm-delta[data-up]{color:var(--ew-foil)!important}
.adm-day-read{margin:0;color:var(--ew-bone)}
.adm-day-read b{font:italic 400 24px/1 "Newsreader",serif}
.adm-days-ends{display:flex;justify-content:space-between;gap:8px;margin:6px 0 8px;color:var(--ew-dust);font-size:12px}
.adm-insights{display:grid;grid-template-columns:repeat(auto-fit,minmax(230px,1fr));gap:10px;margin:14px 0 0}
.adm-insight{border:1px solid var(--ew-rule);padding:12px 14px;background:rgba(255,255,255,.015)}
.adm-insight span{display:block;font:500 10px/1.2 "Azeret Mono",monospace;letter-spacing:.14em;text-transform:uppercase;color:var(--ew-foil);margin-bottom:4px}
.adm-insight p{margin:0;color:var(--ew-bone);font-size:13px;line-height:1.45}
.adm-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:14px;align-items:start}
.adm-stack{display:grid;gap:14px}
.adm-card{min-width:0;overflow-x:auto;border:1px solid var(--ew-foil-line);padding:16px}
.adm .adm-card h2{margin:0 0 8px;font:italic 400 22px/1.15 "Newsreader",serif}
.adm-steps{list-style:none;margin:12px 0 0;padding:0;display:grid;gap:14px}
.adm-step-top{display:flex;align-items:baseline;gap:10px}
.adm-step-n{font:500 10px/1 "Azeret Mono",monospace;color:var(--ew-dust);min-width:14px}
.adm-step-label{flex:1}
.adm-step-top b{font:italic 400 24px/1 "Newsreader",serif}
.adm-steps small,.adm-countries small{display:block;color:var(--ew-dust);margin-top:4px}
.adm-bar{display:block;height:6px;background:var(--ew-rule);margin-top:6px}
.adm-bar i{display:block;height:100%;background:var(--ew-foil)}
.adm-bar[data-tone="dust"] i{background:var(--ew-dust)}
.adm-countries{list-style:none;margin:10px 0 0;padding:0;display:grid;gap:10px}
.adm-countries li{display:grid;grid-template-columns:auto minmax(110px,1fr) minmax(60px,2fr) auto auto;align-items:center;gap:10px}
.adm-countries li .adm-bar{margin:0}
.adm-countries.is-pages li{grid-template-columns:minmax(110px,1fr) minmax(60px,2fr) auto}
.adm-countries.is-refs li{grid-template-columns:minmax(130px,1fr) minmax(60px,2fr) auto auto}
.adm-countries small{margin:0;min-width:34px;text-align:right}
.adm-flag{font-size:18px}
.adm-days{display:flex;align-items:flex-end;gap:1px;height:120px;margin-top:10px;border-bottom:1px solid var(--ew-rule)}
.adm-days button{flex:1;min-width:0;height:100%;padding:0;border:0;background:none;display:flex;align-items:flex-end;cursor:pointer}
.adm-days i{display:block;width:100%;background:var(--ew-foil);opacity:.55}
.adm-days button[aria-pressed="true"] i{opacity:1;background:var(--ew-bone)}
.adm details>summary{cursor:pointer;margin-top:24px;font:500 11px/1.3 "Azeret Mono",monospace;letter-spacing:.14em;text-transform:uppercase;color:var(--ew-foil)}
.adm{max-width:1080px;margin:0 auto;padding:24px 16px 72px;color:var(--ew-bone);font:400 14px/1.5 "Schibsted Grotesk",sans-serif}
.adm h1{margin:0;font:italic 400 32px/1.1 "Newsreader",serif}
.adm h1 small,.adm h2 small{font:500 10px/1.3 "Azeret Mono",monospace;letter-spacing:.14em;text-transform:uppercase;color:var(--ew-dust);margin-left:10px}
.adm h2{margin:32px 0 10px;font:italic 400 24px/1.1 "Newsreader",serif}
.adm h3{margin:20px 0 6px;font:500 11px/1.3 "Azeret Mono",monospace;letter-spacing:.16em;text-transform:uppercase;color:var(--ew-foil)}
.adm-head{display:flex;flex-wrap:wrap;align-items:baseline;justify-content:space-between;gap:12px;margin-bottom:18px}
.adm-head nav{display:flex;gap:16px}
.adm a{color:var(--ew-foil);text-decoration:none;font:500 11px/1 "Azeret Mono",monospace;letter-spacing:.14em;text-transform:uppercase}
.adm table{width:100%;border-collapse:collapse;margin-top:8px}
.adm th{text-align:left;font:500 10px/1.3 "Azeret Mono",monospace;letter-spacing:.14em;text-transform:uppercase;color:var(--ew-dust)}
.adm td,.adm th{padding:7px 8px 7px 0;border-bottom:1px solid var(--ew-rule)}
.adm td:first-child{color:var(--ew-dust)}
.adm-tiles{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:10px;margin:0 0 14px}
.adm-tiles div{border:1px solid var(--ew-foil-line);padding:12px 14px}
.adm-tiles b{display:block;font:italic 400 30px/1.1 "Newsreader",serif;margin:4px 0 2px}
.adm-tiles span{font:500 10px/1.3 "Azeret Mono",monospace;letter-spacing:.12em;text-transform:uppercase;color:var(--ew-dust)}
.adm-tiles small{display:block;color:var(--ew-dust);font-size:12px}
.adm .note{margin:0 0 12px;color:var(--ew-dust);max-width:70ch}
.adm-form{display:flex;gap:8px;margin:10px 0}
.adm-form input{flex:1;min-height:44px;padding:0 12px;border:1px solid var(--ew-foil-line);background:none;color:var(--ew-bone);font:inherit;border-radius:0}
.adm-form button{min-height:44px;padding:0 16px;border:1px solid var(--ew-foil);background:none;color:var(--ew-foil);font:500 11px/1 "Azeret Mono",monospace;letter-spacing:.14em;text-transform:uppercase;cursor:pointer;border-radius:0}
@media (max-width:720px){
.adm{padding-bottom:calc(84px + env(safe-area-inset-bottom))}
.adm h1{font-size:26px}
.adm-head{margin-bottom:14px}
.adm-tabs{position:fixed;left:0;right:0;bottom:0;z-index:5;gap:0;margin:0;padding-bottom:env(safe-area-inset-bottom);background:var(--ew-ink);border-top:1px solid var(--ew-foil-line)}
.adm-tabs button{min-height:56px;border:0;border-top:2px solid transparent}
.adm-tabs button[data-on]{border-top-color:var(--ew-foil)}
}
`;
