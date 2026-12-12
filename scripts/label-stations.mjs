#!/usr/bin/env node
// Offline station labelling with TypeSafe Jev. Run once, commit the JSON; the
// app never calls Jev for labels at request time.
//
//   node scripts/label-stations.mjs --catalog tests/fixtures/labels/catalog.json --dry-run --ceiling 20000
//   TYPESAFE_API_KEY=... node scripts/label-stations.mjs --limit 200 --ceiling 200000
//
// Flags: --limit N (default 500) --concurrency N (accepted, calls stay serial)
//        --dry-run --ceiling N --catalog PATH --vocab PATH
//        --out PATH (default app/data/stationLabels.json) --stats PATH
//
// --dry-run prints a plan and does not use the network or publish. The plan
// lists unique ids (deduped by id and normalized stream URL), a conservative
// input-token estimate, cache hits, invalidations (source fingerprint or
// vocabulary version changed), and the batch ceiling. A completed batch
// replaces the previous snapshot with one atomic rename. Before publication,
// only its invalidated ids may change. Legacy rows remain readable while
// queued for verification. The journal holds verified rows and cumulative
// reservations until publication, including retries and uncertain attempts.
// The key comes from the environment only and is never printed.
//
// Row evidence:
// stationId, sourceFingerprint, model, vocabularyVersion. sourceFingerprint is
// sha256 of the canonical station state (name, tags, language, country,
// homepage domain, normalized stream). vocabularyVersion is sha256 of the
// canonical { formats, families, labels }.
import { createHash } from "node:crypto";
import { closeSync, existsSync, fsyncSync, mkdirSync, openSync, readFileSync, renameSync, unlinkSync, writeFileSync } from "node:fs";
import { basename, dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { validLabelAnswer } from "../app/services/catalog/stationLabelAnswer.mjs";
import { normalizedStreamQuery } from "../app/utils/normalizedStreamQuery.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const vocab = JSON.parse(readFileSync(resolve(root, "app/data/stationLabelVocab.json"), "utf8"));

const JEV_URL = "https://api.typesafe.ai/v1/systemone";
const JEV_MODEL = "jev-latest";
const RB_MIRRORS = [
  "https://de1.api.radio-browser.info",
  "https://nl1.api.radio-browser.info",
  "https://at1.api.radio-browser.info",
  "https://all.api.radio-browser.info",
];
const LABEL_SLOTS = 3;
const ANSWER_KEYS = ["format", "family", "label1", "label2", "label3"];

// Reserve one token per UTF-8 byte of the full JSON request (byte fallback
// without any merges), plus framing. Never refund a smaller usage report.
export const CONSERVATIVE_BYTES_PER_TOKEN = 1;
export const CONSERVATIVE_TOKEN_OVERHEAD = 64;

let tmpSeq = 0;

function parseArgs(argv) {
  const args = {
    limit: 500,
    concurrency: 4,
    dryRun: false,
    out: "app/data/stationLabels.json",
    stats: null,
    catalog: null,
    vocab: null,
    ceiling: null,
  };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === "--dry-run") args.dryRun = true;
    else if (a === "--limit") args.limit = Number(argv[++i]);
    else if (a === "--concurrency") args.concurrency = Number(argv[++i]);
    else if (a === "--out") args.out = argv[++i];
    else if (a === "--stats") args.stats = argv[++i];
    else if (a === "--catalog") args.catalog = argv[++i];
    else if (a === "--vocab") args.vocab = argv[++i];
    else if (a === "--ceiling") args.ceiling = Number(argv[++i]);
    else throw new Error(`unknown flag ${a}`);
  }
  if (!Number.isInteger(args.limit) || args.limit < 1) throw new Error("--limit must be a positive integer");
  if (!Number.isInteger(args.concurrency) || args.concurrency < 1) throw new Error("--concurrency must be a positive integer");
  if (args.ceiling != null && (!Number.isSafeInteger(args.ceiling) || args.ceiling < 0)) {
    throw new Error("--ceiling must be a non-negative integer");
  }
  return args;
}

export function homepageDomain(url) {
  if (!url) return null;
  try {
    return new URL(/^https?:/i.test(url) ? url : `https://${url}`).hostname.replace(/^www\./, "") || null;
  } catch {
    return null;
  }
}

export function stationState(raw) {
  return {
    name: String(raw.name ?? "").trim(),
    tags: String(raw.tags ?? "").trim() || null,
    language: String(raw.language ?? "").trim() || null,
    country: String(raw.country ?? "").trim() || null,
    homepage_domain: homepageDomain(raw.homepage),
  };
}

function stationIdOf(raw) {
  return typeof raw?.stationuuid === "string" ? raw.stationuuid.trim() : "";
}

function streamUrlOf(raw) {
  if (typeof raw?.url_resolved === "string" && raw.url_resolved.trim()) return raw.url_resolved;
  if (typeof raw?.url === "string" && raw.url.trim()) return raw.url;
  if (typeof raw?.streamUrl === "string" && raw.streamUrl.trim()) return raw.streamUrl;
  return "";
}

// Keep the offline www mirror convention and share query identity with ranking.
export function normalizeStreamUrl(raw) {
  if (typeof raw !== "string") return null;
  const trimmed = raw.trim();
  if (!trimmed) return null;
  let url;
  try {
    url = new URL(/^https?:/i.test(trimmed) ? trimmed : `http://${trimmed}`);
  } catch {
    return null;
  }
  const host = url.hostname.replace(/^www\./i, "").toLowerCase();
  if (!host) return null;
  const port = url.port && url.port !== "80" && url.port !== "443" ? `:${url.port}` : "";
  let path = url.pathname || "";
  if (path.length > 1) path = path.replace(/\/+$/, "");
  if (path === "/") path = "";
  const query = normalizedStreamQuery(url.searchParams);
  return `${host}${port}${path}${query ? `?${query}` : ""}`;
}

function canonical(value) {
  if (value === null || typeof value !== "object") return JSON.stringify(value);
  if (Array.isArray(value)) return `[${value.map((item) => canonical(item)).join(",")}]`;
  const keys = Object.keys(value).sort();
  return `{${keys.map((key) => `${JSON.stringify(key)}:${canonical(value[key])}`).join(",")}}`;
}

function sha256(text) {
  return createHash("sha256").update(text).digest("hex");
}

export function sourceFingerprint(raw) {
  const state = stationState(raw);
  return sha256(canonical({
    name: state.name,
    tags: state.tags,
    language: state.language,
    country: state.country,
    homepage_domain: state.homepage_domain,
    stream: normalizeStreamUrl(streamUrlOf(raw)),
  }));
}

export function vocabularyVersion(vocabulary) {
  return sha256(canonical({
    formats: vocabulary.formats,
    families: vocabulary.families,
    labels: vocabulary.labels,
  }));
}

export function estimateInputTokens(body) {
  const bytes = Buffer.byteLength(JSON.stringify(body), "utf8");
  return Math.ceil(bytes / CONSERVATIVE_BYTES_PER_TOKEN) + CONSERVATIVE_TOKEN_OVERHEAD;
}

function usageInput(usage) {
  if (!usage || typeof usage !== "object") return null;
  for (const key of ["input_tokens", "prompt_tokens", "input"]) {
    const value = usage[key];
    if (typeof value === "number" && Number.isFinite(value) && value >= 0) return value;
  }
  return null;
}

const STATE_NOTE =
  "A radio station as it describes itself in a public directory: its name, the free-text tags its listeners and owners typed (messy, any language), its language, country and website domain. Judge only how the station presents itself, not what is on air right now.";

export function buildRequestBody(raw, vocabulary = vocab) {
  const labelOptions = Object.fromEntries(
    vocabulary.labels.map((l) => [l, l === "none" ? "No further label fits the station's own name and tags" : null]),
  );
  const labelQuestion = (n) => ({
    type: "choice",
    instructions:
      `Using the station's name and tags (translate them if needed), pick the readable label that best describes ` +
      (n === 1
        ? "this station. This is the most defining label."
        : `this station as its number ${n} most defining label, after the obvious first one. Pick none if fewer than ${n} labels truly fit.`) +
      " Only use what the station says about itself; do not guess beyond it.",
    criteria: labelOptions,
  });
  const questions = {
    format: {
      type: "choice",
      instructions:
        "Judging by how the station presents itself (name and tags), what kind of station is it? A station is mostly_music only if the name or tags indicate music; news, talk, sport or radio-show words mean mostly_talk_or_news.",
      criteria: vocabulary.formats,
    },
    family: {
      type: "choice",
      instructions:
        "Which one music family best matches what this station presents itself as playing? Use none if it is a talk station or nothing about music is stated.",
      criteria: vocabulary.families,
    },
  };
  for (let n = 1; n <= LABEL_SLOTS; n++) questions[`label${n}`] = labelQuestion(n);
  return { model: JEV_MODEL, state: { note: STATE_NOTE, station: stationState(raw) }, questions };
}

function hasText(value) {
  return typeof value === "string" && value.trim() !== "";
}

function rowReadable(row, vocabulary) {
  if (!row || typeof row !== "object" || Array.isArray(row)) return false;
  for (const key of ANSWER_KEYS) {
    if (row[key] != null && !validLabelAnswer(key, row[key], vocabulary)) return false;
  }
  if (row.stationId != null && !hasText(row.stationId)) return false;
  if (row.sourceFingerprint != null && !hasText(row.sourceFingerprint)) return false;
  if (row.model != null && !hasText(row.model)) return false;
  if (row.vocabularyVersion != null && !hasText(row.vocabularyVersion)) return false;
  return true;
}

export function isVerifiedRow(row, raw, vocabulary) {
  if (!rowReadable(row, vocabulary)) return false;
  if (row.stationId !== stationIdOf(raw)) return false;
  if (!hasText(row.sourceFingerprint) || row.sourceFingerprint !== sourceFingerprint(raw)) return false;
  if (!hasText(row.vocabularyVersion) || row.vocabularyVersion !== vocabularyVersion(vocabulary)) return false;
  if (!hasText(row.model)) return false;
  return Boolean(row.format && row.family);
}

function isLegacyRow(row, vocabulary) {
  return rowReadable(row, vocabulary) && (!row.sourceFingerprint || !row.vocabularyVersion)
    && Boolean(row.format || row.family || row.label1);
}

function invalidationReason(row, raw, version) {
  if (!row || typeof row !== "object") return null;
  if (raw && hasText(row.sourceFingerprint) && row.sourceFingerprint !== sourceFingerprint(raw)) return "source_fingerprint";
  if (hasText(row.vocabularyVersion) && row.vocabularyVersion !== version) return "vocabulary_version";
  return null;
}

function stationMap(snapshot) {
  const out = Object.create(null);
  const stations = snapshot?.stations;
  if (!stations || typeof stations !== "object") return out;
  for (const id of Object.keys(stations)) out[id] = stations[id];
  return out;
}

function sortById(stations) {
  return [...stations].sort((a, b) => {
    const left = stationIdOf(a);
    const right = stationIdOf(b);
    if (left < right) return -1;
    if (left > right) return 1;
    return 0;
  });
}

export function dedupeStations(list) {
  const duplicates = [];
  const byId = new Map();
  for (const raw of Array.isArray(list) ? list : []) {
    const id = stationIdOf(raw);
    if (!id || !String(raw?.name ?? "").trim()) continue;
    if (byId.has(id)) {
      duplicates.push({ stationId: id, reason: "duplicate_id", keptId: id });
      continue;
    }
    byId.set(id, raw);
  }
  const streamWinner = new Map();
  const noStream = [];
  for (const raw of byId.values()) {
    const stream = normalizeStreamUrl(streamUrlOf(raw));
    if (!stream) {
      noStream.push(raw);
      continue;
    }
    const previous = streamWinner.get(stream);
    if (!previous) {
      streamWinner.set(stream, raw);
      continue;
    }
    // First seen wins, so a popularity-ordered pool keeps the busier mount.
    duplicates.push({ stationId: stationIdOf(raw), reason: "stream_url", keptId: stationIdOf(previous) });
  }
  const unique = sortById([...noStream, ...streamWinner.values()]);
  return { unique, duplicates, uniqueIds: unique.map((raw) => stationIdOf(raw)), byId };
}

function emptySnapshot(vocabulary) {
  return {
    generatedAt: null,
    model: null,
    vocabulary: vocabulary.labels,
    vocabularyVersion: vocabularyVersion(vocabulary),
    stations: {},
  };
}

function cleanCeiling(value) {
  if (value == null) return null;
  if (!Number.isSafeInteger(value) || value < 0) throw new Error("batch ceiling must be a non-negative integer");
  return value;
}

function cleanLimit(value) {
  if (value == null) return Number.POSITIVE_INFINITY;
  if (!Number.isInteger(value) || value < 1) throw new Error("limit must be a positive integer");
  return value;
}

function reusableRow(raw, snapshot, journal, vocabulary) {
  const id = stationIdOf(raw);
  const row = snapshot?.stations?.[id];
  if (!snapshot?.invalidated?.includes(id) && isVerifiedRow(row, raw, vocabulary)) return row;
  const pending = journal?.stations?.[id];
  return isVerifiedRow(pending, raw, vocabulary) ? pending : null;
}

function reservedTokens(journal) {
  // Pre-reservation journals contain verified rows only.
  if (!journal || !Object.hasOwn(journal, "tokenUse")) return 0;
  if (!Number.isSafeInteger(journal.tokenUse) || journal.tokenUse < 0) throw new Error("invalid journal tokenUse");
  return journal.tokenUse;
}

/**
 * @param {any} [_options]
 * @returns {any}
 */
export function planLabelRun({
  stations,
  snapshot = null,
  journal = null,
  vocab: vocabulary,
  batchCeiling = null,
  limit = null,
} = {}) {
  if (!vocabulary) throw new Error("vocab is required");
  const ceiling = cleanCeiling(batchCeiling);
  const capped = cleanLimit(limit);
  const { unique, duplicates, uniqueIds, byId: catalog } = dedupeStations(stations);
  const inScope = unique.slice(0, capped);
  const cacheHitIds = [];
  const invalidations = [];
  const invalidated = new Set(snapshot?.invalidated ?? []);
  const version = vocabularyVersion(vocabulary);
  // Even rows beyond the limit (or absent from the pool) can have stale vocabulary.
  for (const [id, row] of Object.entries(stationMap(snapshot))) {
    const reason = invalidationReason(row, catalog.get(id), version);
    if (reason) {
      invalidations.push({ stationId: id, reason });
      invalidated.add(id);
    }
  }
  invalidations.sort((a, b) => a.stationId.localeCompare(b.stationId));
  const legacy = [];
  const toLabel = [];
  for (const raw of inScope) {
    const id = stationIdOf(raw);
    if (reusableRow(raw, snapshot, journal, vocabulary)) {
      cacheHitIds.push(id);
      continue;
    }
    const row = snapshot?.stations?.[id] ?? journal?.stations?.[id];
    if (!invalidated.has(id) && isLegacyRow(row, vocabulary)) legacy.push(id);
    toLabel.push(raw);
  }
  const estimates = toLabel.map((raw) => ({
    id: stationIdOf(raw),
    tokens: estimateInputTokens(buildRequestBody(raw, vocabulary)),
  }));
  const reservedInputTokens = reservedTokens(journal);
  let running = reservedInputTokens;
  let ceilingHit = false;
  const deferredIds = [];
  for (const item of estimates) {
    // Once a call does not fit, the rest of this batch waits. Do not skip
    // ahead to a smaller station and publish a hole in the run.
    if (ceilingHit || (ceiling != null && running + item.tokens > ceiling)) {
      deferredIds.push(item.id);
      ceilingHit = true;
      continue;
    }
    running += item.tokens;
  }
  const deferred = new Set(deferredIds);
  return {
    uniqueIds,
    duplicates,
    estimatedInputTokens: estimates.reduce((sum, item) => sum + item.tokens, 0),
    reservedInputTokens,
    legacy_unverified: legacy,
    cacheHits: cacheHitIds.length,
    cacheHitIds,
    invalidations,
    batchCeiling: ceiling,
    toLabelIds: estimates.map((item) => item.id),
    deferredIds,
    callIds: estimates.filter((item) => !deferred.has(item.id)).map((item) => item.id),
    inScopeIds: inScope.map((raw) => stationIdOf(raw)),
  };
}

/**
 * @param {any} snapshot
 * @param {any} stations
 * @param {any} vocabulary
 * @returns {any}
 */
export function buildServableIndex(snapshot, stations, vocabulary) {
  const { byId, duplicates } = dedupeStations(stations);
  const dropped = new Set(duplicates.filter((item) => item.reason === "stream_url").map((item) => item.stationId));
  const out = Object.create(null);
  const invalidated = new Set(snapshot?.invalidated ?? []);
  const version = vocabularyVersion(vocabulary);
  for (const [id, row] of Object.entries(stationMap(snapshot))) {
    if (dropped.has(id) || invalidated.has(id) || !rowReadable(row, vocabulary)) continue;
    const raw = byId.get(id);
    if (invalidationReason(row, raw, version)) continue;
    if (!raw || isVerifiedRow(row, raw, vocabulary) || isLegacyRow(row, vocabulary)) out[id] = row;
  }
  return {
    generatedAt: snapshot?.generatedAt ?? null,
    model: snapshot?.model ?? null,
    vocabulary: vocabulary.labels,
    vocabularyVersion: vocabularyVersion(vocabulary),
    stations: out,
  };
}

export function rowFromPayload(raw, payload, vocabulary) {
  if (!payload || typeof payload !== "object" || !payload.answers || typeof payload.answers !== "object") return null;
  const model = typeof payload.model === "string" ? payload.model.trim() : "";
  if (!model) return null;
  const answers = {};
  for (const key of ANSWER_KEYS) {
    if (payload.answers[key] == null) {
      answers[key] = null;
      continue;
    }
    const answer = payload.answers[key];
    if (!validLabelAnswer(key, answer, vocabulary)) return null;
    answers[key] = { choice: answer.choice, confidence: answer.confidence, probabilities: answer.probabilities ?? null };
  }
  if (!answers.format || !answers.family) return null;
  return {
    name: String(raw.name ?? ""),
    tags: raw.tags ? String(raw.tags) : null,
    country: raw.country ? String(raw.country) : null,
    format: answers.format,
    family: answers.family,
    label1: answers.label1,
    label2: answers.label2,
    label3: answers.label3,
    stationId: stationIdOf(raw),
    sourceFingerprint: sourceFingerprint(raw),
    model,
    vocabularyVersion: vocabularyVersion(vocabulary),
  };
}

function stationsDiffer(left, right) {
  return canonical(left ?? {}) !== canonical(right ?? {});
}

function readJsonIfExists(path) {
  if (!path || !existsSync(path)) return null;
  return JSON.parse(readFileSync(path, "utf8"));
}

function writeJsonAtomic(path, value) {
  const dir = dirname(path);
  mkdirSync(dir, { recursive: true });
  const tmp = resolve(dir, `.${basename(path)}.${process.pid}.${tmpSeq++}.tmp`);
  const fd = openSync(tmp, "w");
  try {
    writeFileSync(fd, `${JSON.stringify(value, null, 1)}\n`);
    fsyncSync(fd);
  } catch (error) {
    closeSync(fd);
    if (existsSync(tmp)) unlinkSync(tmp);
    throw error;
  }
  closeSync(fd);
  try {
    renameSync(tmp, path);
  } catch (error) {
    if (existsSync(tmp)) unlinkSync(tmp);
    throw error;
  }
  try {
    const dirFd = openSync(dir, "r");
    try {
      fsyncSync(dirFd);
    } finally {
      closeSync(dirFd);
    }
  } catch {
    // A directory fsync is not available everywhere. The rename already replaced the file.
  }
}

function publishSnapshot(path, snapshot, vocabulary) {
  for (const [id, row] of Object.entries(snapshot.stations)) {
    if (!rowReadable(row, vocabulary)) return { ok: false, stationId: id, reason: "malformed" };
  }
  writeJsonAtomic(path, snapshot);
  return { ok: true };
}

function remainingAllowance(ceiling, tokenUse) {
  if (ceiling == null) return null;
  return Math.max(0, ceiling - tokenUse);
}

function assembleSnapshot(snapshot, stations, vocabulary, verified, model) {
  const index = buildServableIndex(snapshot, stations, vocabulary);
  // A successful subset must not reactivate unrelated withdrawn rows.
  index.invalidated = (snapshot.invalidated ?? []).filter((id) => !verified.has(id));
  for (const id of index.invalidated) {
    const row = snapshot.stations[id];
    if (rowReadable(row, vocabulary)) index.stations[id] = row;
  }
  for (const [id, row] of verified) index.stations[id] = row;
  if (model) index.model = model;
  return index;
}

/**
 * @param {any} [_options]
 * @returns {Promise<any>}
 */
export async function runLabelJob({
  stations,
  outPath,
  journalPath = outPath ? `${outPath}.journal` : null,
  snapshot = null,
  journal = null,
  vocab: vocabulary,
  batchCeiling = null,
  limit = null,
  transport = null,
  dryRun = false,
  now = () => new Date().toISOString(),
} = {}) {
  if (!vocabulary) throw new Error("vocab is required");
  if (!dryRun && !outPath) throw new Error("outPath is required");
  const ceiling = cleanCeiling(batchCeiling);
  const onDisk = snapshot ?? (outPath ? readJsonIfExists(outPath) : null) ?? emptySnapshot(vocabulary);
  const saved = readJsonIfExists(journalPath) ?? journal;
  const journalFile = { tokenUse: reservedTokens(saved), stations: stationMap(saved) };
  const plan = planLabelRun({
    stations,
    snapshot: onDisk,
    journal: journalFile,
    vocab: vocabulary,
    batchCeiling: ceiling,
    limit,
  });
  const report = {
    plan,
    failures: [],
    tokenUse: journalFile.tokenUse,
    remainingAllowance: remainingAllowance(ceiling, journalFile.tokenUse),
    published: false,
    staleWithdrawn: false,
    calls: [],
  };
  if (dryRun) return report;
  if (typeof transport !== "function") throw new Error("a transport is required");

  if (ceiling == null || !journalPath) throw new Error("a ceiling and journal are required for a paid run");
  const { byId: scopeById } = dedupeStations(stations);
  const invalidated = new Set(onDisk.invalidated ?? []);
  for (const item of plan.invalidations) invalidated.add(item.stationId);
  const current = { ...onDisk, invalidated: [...invalidated].sort() };
  if (invalidated.size > (onDisk.invalidated?.length ?? 0)) {
    // Preserve every row and the original generation metadata, even on failure.
    writeJsonAtomic(outPath, current);
    report.staleWithdrawn = true;
  }

  // A lower ceiling on resume also applies when every row is in the journal.
  if (report.tokenUse > ceiling) {
    report.failures.push({ stationId: plan.toLabelIds[0] ?? null, reason: "over_ceiling" });
    return report;
  }

  function charge(tokens) {
    report.tokenUse += tokens;
    journalFile.tokenUse = report.tokenUse;
    writeJsonAtomic(journalPath, journalFile);
  }

  const verified = new Map();
  for (const id of plan.cacheHitIds) {
    verified.set(id, reusableRow(scopeById.get(id), current, journalFile, vocabulary));
  }
  let model = current.model ?? null;
  for (const id of plan.toLabelIds) {
    const raw = scopeById.get(id);
    const body = buildRequestBody(raw, vocabulary);
    const estimate = estimateInputTokens(body);
    const reserve = () => {
      if (report.tokenUse + estimate > ceiling) return false;
      charge(estimate);
      report.calls.push(id);
      return true;
    };
    const { payload, failure } = await callWithRetry(transport, { stationId: id, body, estimate }, reserve);
    if (failure) {
      report.failures.push({ stationId: id, reason: failure });
      break;
    }
    const actual = usageInput(payload?.usage);
    if (actual != null && actual > estimate) {
      charge(Math.ceil(actual) - estimate);
      if (report.tokenUse > ceiling) {
        report.failures.push({ stationId: id, reason: "over_ceiling" });
        break;
      }
    }
    const row = rowFromPayload(raw, payload, vocabulary);
    if (!row) {
      report.failures.push({ stationId: id, reason: "malformed" });
      continue;
    }
    model = row.model;
    verified.set(id, row);
    journalFile.stations[id] = row;
    writeJsonAtomic(journalPath, journalFile);
  }

  report.remainingAllowance = remainingAllowance(ceiling, report.tokenUse);
  if (report.failures.length) return report;

  const candidate = assembleSnapshot(current, stations, vocabulary, verified, model);
  if (!stationsDiffer(candidate.stations, current.stations) && candidate.invalidated.length === current.invalidated.length) return report;
  candidate.generatedAt = now();
  const wrote = publishSnapshot(outPath, candidate, vocabulary);
  if (!wrote.ok) {
    report.failures.push({ stationId: wrote.stationId, reason: "malformed" });
    return report;
  }
  // A completed publication ends this batch. Failed runs keep their reservations.
  if (existsSync(journalPath)) unlinkSync(journalPath);
  report.published = true;
  return report;
}

async function fetchPool(limit) {
  const path = `/json/stations/search?limit=${limit}&hidebroken=true&order=clickcount&reverse=true&has_geo_info=true`;
  let lastError = "no mirror tried";
  for (const base of RB_MIRRORS) {
    try {
      const res = await fetch(base + path, { headers: { "User-Agent": "radio-passport/1.0 (offline labelling)" }, signal: AbortSignal.timeout(20000) });
      if (!res.ok) throw new Error(`status ${res.status}`);
      const list = await res.json();
      if (Array.isArray(list) && list.length) return list;
      throw new Error("empty list");
    } catch (e) {
      lastError = `${base}: ${e instanceof Error ? e.message : e}`;
    }
  }
  throw new Error(`Radio Browser unreachable (${lastError})`);
}

// One transport invocation is one physical attempt. The job owns retries.
export function jevTransport(apiKey, fetchImpl = fetch) {
  return async ({ body }) => {
    let res;
    try {
      res = await fetchImpl(JEV_URL, {
        method: "POST",
        redirect: "error",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
        body: JSON.stringify(body),
        signal: AbortSignal.timeout(30000),
      });
    } catch {
      throw Object.assign(new Error("jev network error"), { network: true });
    }
    if (!res.ok) throw Object.assign(new Error(`jev ${res.status}`), { status: res.status });
    return res.json();
  };
}

async function callWithRetry(transport, request, reserve) {
  for (let attempt = 0; ; attempt++) {
    // A failed journal write must propagate before fetch, never as a retry.
    if (!reserve()) return { failure: "over_ceiling" };
    try {
      return { payload: await transport(request) };
    } catch (e) {
      const status = e?.status;
      const retryable = e?.network === true || status === 429 || (typeof status === "number" && status >= 500);
      if (!retryable || attempt >= 3) return { failure: "transport" };
      await new Promise((r) => setTimeout(r, 1000 * 2 ** attempt));
    }
  }
}

function readCatalog(path) {
  const data = JSON.parse(readFileSync(path, "utf8"));
  if (Array.isArray(data)) return data;
  if (data && Array.isArray(data.stations)) return data.stations;
  throw new Error("catalog must be an array or { stations: [] }");
}

const SAMPLE = {
  stationuuid: "dry-run",
  name: "Radio Balera 80",
  tags: "anni 80,balera,italiana",
  language: "italian",
  country: "Italy",
  homepage: "https://www.example.it/radio",
  url: "https://stream.example/balera",
};

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const outPath = resolve(root, args.out);
  const vocabulary = args.vocab ? JSON.parse(readFileSync(resolve(root, args.vocab), "utf8")) : vocab;
  const journalPath = `${outPath}.journal`;

  if (args.dryRun) {
    const stations = args.catalog ? readCatalog(resolve(root, args.catalog)) : [SAMPLE];
    const plan = planLabelRun({
      stations,
      snapshot: readJsonIfExists(outPath),
      journal: readJsonIfExists(journalPath),
      vocab: vocabulary,
      batchCeiling: args.ceiling,
      limit: args.limit,
    });
    console.log(JSON.stringify(plan, null, 2));
    return;
  }

  // A paid run always names its limit; an unset ceiling would mean no limit.
  if (args.ceiling == null) throw new Error("--ceiling is required for a paid run (input tokens)");
  const apiKey = (process.env.TYPESAFE_API_KEY ?? "").trim();
  if (!apiKey) throw new Error("TYPESAFE_API_KEY is not set in the environment");
  const stations = args.catalog ? readCatalog(resolve(root, args.catalog)) : await fetchPool(args.limit);
  const report = await runLabelJob({
    stations,
    outPath,
    journalPath,
    vocab: vocabulary,
    batchCeiling: args.ceiling,
    limit: args.limit,
    transport: jevTransport(apiKey),
  });
  const summary = {
    published: report.published,
    staleWithdrawn: report.staleWithdrawn,
    tokenUse: report.tokenUse,
    remainingAllowance: report.remainingAllowance,
    failures: report.failures,
    calls: report.calls.length,
    cacheHits: report.plan.cacheHits,
    invalidations: report.plan.invalidations,
    legacy_unverified: report.plan.legacy_unverified,
    estimatedInputTokens: report.plan.estimatedInputTokens,
    batchCeiling: report.plan.batchCeiling,
  };
  if (args.stats) writeFileSync(resolve(root, args.stats), JSON.stringify(summary, null, 1));
  console.error(JSON.stringify(summary));
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url) && !process.env.VITEST) {
  main().catch((e) => {
    console.error(e instanceof Error ? e.message : String(e));
    process.exit(1);
  });
}
