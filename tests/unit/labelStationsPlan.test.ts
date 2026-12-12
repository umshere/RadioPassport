import { existsSync, mkdtempSync, readFileSync, readdirSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  STATION_LABEL_MIN_CONFIDENCE,
  allStationShelfLabels,
  stationLabelsFor,
  stationPrimaryLabel,
  stationShelfLabels,
  type StationLabelsFile,
} from "~/services/catalog/stationLabels.server";
import productionVocab from "~/data/stationLabelVocab.json";
import catalogFile from "../fixtures/labels/catalog.json";
import responsesFile from "../fixtures/labels/responses.json";
import vocab from "../fixtures/labels/vocab.json";
import {
  buildRequestBody,
  buildServableIndex,
  CONSERVATIVE_BYTES_PER_TOKEN,
  CONSERVATIVE_TOKEN_OVERHEAD,
  estimateInputTokens,
  isVerifiedRow,
  jevTransport,
  normalizeStreamUrl,
  rowFromPayload,
  planLabelRun,
  runLabelJob,
  sourceFingerprint,
  vocabularyVersion,
} from "../../scripts/label-stations.mjs";

// K01 · features/01-intelligence.feature
// "Retain evidence and suppress weak or stale classification"
// "A partial batch cannot replace the last good index"

const PREVIOUS_PATH = fileURLToPath(new URL("../fixtures/labels/previous-snapshot.json", import.meta.url));

type RawStation = {
  stationuuid: string;
  name: string;
  tags: string;
  language: string;
  country: string;
  homepage: string;
  url: string;
};

type StoredRow = {
  stationId?: string;
  sourceFingerprint?: string;
  model?: string;
  vocabularyVersion?: string;
  format?: { choice: string; confidence: number | null; probabilities?: unknown } | null;
  family?: { choice: string; confidence: number | null; probabilities?: unknown } | null;
  label1?: { choice: string; confidence: number | null; probabilities?: unknown } | null;
  label2?: { choice: string; confidence: number | null; probabilities?: unknown } | null;
};

type JobSnapshot = StationLabelsFile & { stations: Record<string, StoredRow> };

const catalog = catalogFile as RawStation[];
const responses = responsesFile as Record<string, unknown>;

let networkCalls = 0;

beforeEach(() => {
  networkCalls = 0;
  vi.stubGlobal("fetch", () => {
    networkCalls += 1;
    throw new Error("network forbidden");
  });
});

afterEach(() => {
  expect(networkCalls).toBe(0);
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

function clone<T>(value: T): T {
  return JSON.parse(JSON.stringify(value)) as T;
}

function station(id: string): RawStation {
  const found = catalog.find((item) => item.stationuuid === id);
  if (!found) throw new Error(`missing station ${id}`);
  return clone(found);
}

function payload(id: string) {
  const found = responses[id];
  if (!found) throw new Error(`missing response ${id}`);
  return found;
}

function readJob(path: string): JobSnapshot {
  return JSON.parse(readFileSync(path, "utf8")) as JobSnapshot;
}

function row(file: JobSnapshot, id: string): StoredRow {
  const found = file.stations[id];
  if (!found) throw new Error(`missing row ${id}`);
  return found;
}

function tokensFor(raw: RawStation): number {
  return estimateInputTokens(buildRequestBody(raw, vocab));
}

function noTmp(dir: string) {
  expect(readdirSync(dir).filter((name) => name.endsWith(".tmp"))).toEqual([]);
}

async function withDir(run: (paths: { dir: string; outPath: string; journalPath: string }) => Promise<void>) {
  const dir = mkdtempSync(join(tmpdir(), "ew-labels-"));
  try {
    await run({ dir, outPath: join(dir, "stationLabels.json"), journalPath: join(dir, "stationLabels.json.journal") });
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

function seedSnapshot() {
  const olive = station("ew-olive");
  const suno = station("ew-suno");
  const legacy = station("ew-legacy");
  const mirror = station("ew-mango-mirror");
  const answer = (choice: string, confidence: number) => ({ choice, confidence, probabilities: null });
  return {
    generatedAt: "2026-10-17T00:00:00.000Z",
    model: "jev-test-1",
    vocabulary: vocab.labels,
    vocabularyVersion: vocabularyVersion(vocab),
    stations: {
      "ew-olive": {
        name: olive.name,
        tags: olive.tags,
        country: olive.country,
        format: answer("mostly_music", 0.9),
        family: answer("none", 0.9),
        label1: answer("News", 0.86),
        label2: null,
        label3: null,
        stationId: olive.stationuuid,
        sourceFingerprint: sourceFingerprint(olive),
        model: "jev-test-1",
        vocabularyVersion: vocabularyVersion(vocab),
      },
      "ew-suno": {
        name: suno.name,
        tags: "stale-tags",
        country: suno.country,
        format: answer("mostly_music", 0.9),
        family: answer("none", 0.9),
        label1: answer("Sports", 0.95),
        label2: null,
        label3: null,
        stationId: suno.stationuuid,
        sourceFingerprint: sourceFingerprint({ ...suno, tags: "stale-tags" }),
        model: "jev-test-1",
        vocabularyVersion: vocabularyVersion(vocab),
      },
      "ew-legacy": {
        name: legacy.name,
        tags: legacy.tags,
        country: legacy.country,
        format: answer("mostly_talk_or_news", 0.8),
        family: answer("none", 0.8),
        label1: answer("News", 0.8),
      },
      "ew-mango-mirror": {
        name: mirror.name,
        tags: mirror.tags,
        country: mirror.country,
        format: answer("mostly_music", 0.99),
        family: answer("pop", 0.99),
        label1: answer("Sports", 0.99),
      },
    },
  };
}

describe("K01 Retain evidence and suppress weak or stale classification", () => {
  it("plans unique ids, a conservative token estimate, cache hits, invalidations and the batch ceiling", async () => {
    expect(normalizeStreamUrl("https://WWW.Stream.example/mango/?utm_source=rb")).toBe("stream.example/mango");
    expect(normalizeStreamUrl("http://stream.example/mango")).toBe("stream.example/mango");
    expect(normalizeStreamUrl("https://stream.example:443/mango/")).toBe("stream.example/mango");
    expect(normalizeStreamUrl("https://stream.example:8443/later")).toBe("stream.example:8443/later");

    const productionBody = buildRequestBody(station("ew-mango"), productionVocab);
    const productionBytes = new TextEncoder().encode(JSON.stringify(productionBody)).length;
    expect(estimateInputTokens(productionBody)).toBe(
      Math.ceil(productionBytes / CONSERVATIVE_BYTES_PER_TOKEN) + CONSERVATIVE_TOKEN_OVERHEAD,
    );
    expect(estimateInputTokens(productionBody)).toBeGreaterThan(Math.ceil(productionBytes / 4));
    expect(estimateInputTokens(productionBody)).toBeGreaterThanOrEqual(2548);

    const snapshot = seedSnapshot();
    const plan = planLabelRun({ stations: catalog, snapshot, vocab, batchCeiling: 50_000, limit: 20 });
    expect(plan.uniqueIds).toEqual([
      "ew-aaa-ok",
      "ew-bad",
      "ew-later",
      "ew-legacy",
      "ew-mango",
      "ew-olive",
      "ew-suno",
    ]);
    expect(plan.duplicates).toEqual([
      { stationId: "ew-mango", reason: "duplicate_id", keptId: "ew-mango" },
      { stationId: "ew-mango-mirror", reason: "stream_url", keptId: "ew-mango" },
    ]);
    expect(plan.cacheHits).toBe(1);
    expect(plan.cacheHitIds).toEqual(["ew-olive"]);
    expect(plan.legacy_unverified).toEqual(["ew-legacy"]);
    expect(plan.invalidations).toEqual([{ stationId: "ew-suno", reason: "source_fingerprint" }]);
    expect(plan.batchCeiling).toBe(50_000);
    expect(plan.toLabelIds).toEqual(["ew-aaa-ok", "ew-bad", "ew-later", "ew-legacy", "ew-mango", "ew-suno"]);
    expect(plan.deferredIds).toEqual([]);
    const estimate = plan.toLabelIds.reduce((sum: number, id: string) => sum + tokensFor(station(id)), 0);
    expect(plan.estimatedInputTokens).toBe(estimate);
    expect(plan.estimatedInputTokens).toBeGreaterThan(0);

    const tight = planLabelRun({ stations: catalog, snapshot, vocab, batchCeiling: 1, limit: 20 });
    expect(tight.batchCeiling).toBe(1);
    expect(tight.deferredIds).toEqual(tight.toLabelIds);
    expect(tight.callIds).toEqual([]);
    expect(tight.estimatedInputTokens).toBeGreaterThan(tight.batchCeiling);

    const servable = buildServableIndex(snapshot, catalog, vocab);
    expect(servable.stations["ew-suno"]).toBeUndefined();
    expect(servable.stations["ew-mango-mirror"]).toBeUndefined();
    expect(servable.stations["ew-olive"]).toBeDefined();
    expect(servable.stations["ew-legacy"]).toBeDefined();

    await withDir(async ({ outPath }) => {
      const report = await runLabelJob({
        dryRun: true,
        stations: catalog,
        snapshot,
        vocab,
        outPath,
        batchCeiling: 1,
        transport: () => {
          throw new Error("dry-run called the model");
        },
      });
      expect(report.plan.batchCeiling).toBe(1);
      expect(report.calls).toEqual([]);
      expect(report.published).toBe(false);
    });
  });

  it("keeps a 0.59 label on the row, serves the 0.60 format, and reruns with zero model calls", async () => {
    expect(STATION_LABEL_MIN_CONFIDENCE).toBe(0.6);
    const mango = station("ew-mango");
    await withDir(async ({ outPath, journalPath }) => {
      const calls: string[] = [];
      const report = await runLabelJob({
        stations: [mango],
        outPath,
        journalPath,
        vocab,
        batchCeiling: 100_000,
        transport: async ({ stationId }: { stationId: string }) => {
          calls.push(stationId);
          return payload("ew-mango");
        },
      });
      expect(report.published).toBe(true);
      expect(calls).toEqual(["ew-mango"]);
      const file = readJob(outPath);
      const stored = row(file, "ew-mango");
      expect(stored.stationId).toBe("ew-mango");
      expect(stored.sourceFingerprint).toBe(sourceFingerprint(mango));
      expect(stored.model).toBe("jev-test-1");
      expect(stored.vocabularyVersion).toBe(vocabularyVersion(vocab));
      expect(stored.label2).toEqual({ choice: "News", confidence: 0.59, probabilities: null });
      const served = stationLabelsFor("ew-mango", { file });
      expect(served?.format).toBe("mostly_music");
      expect(served?.labels).toEqual(["Malayalam film songs"]);
      const published = readFileSync(outPath);

      const againCalls: string[] = [];
      const again = await runLabelJob({
        stations: [mango],
        outPath,
        journalPath,
        vocab,
        batchCeiling: 100_000,
        transport: async () => {
          againCalls.push("called");
          throw new Error("unchanged rerun called the model");
        },
      });
      expect(again.calls).toEqual([]);
      expect(againCalls).toEqual([]);
      expect(again.plan.cacheHits).toBe(1);
      expect(again.plan.estimatedInputTokens).toBe(0);
      expect(again.plan.invalidations).toEqual([]);
      expect(again.published).toBe(false);
      expect(readFileSync(outPath)).toEqual(published);
      noTmp(join(outPath, ".."));
    });
  });

  it("withdraws a label when source tags or the vocabulary changed, before the model is called", async () => {
    const mango = station("ew-mango");
    const olive = station("ew-olive");
    await withDir(async ({ outPath, journalPath }) => {
      await runLabelJob({
        stations: [mango, olive],
        outPath,
        journalPath,
        vocab,
        batchCeiling: 100_000,
        transport: async ({ stationId }: { stationId: string }) => payload(stationId === "ew-mango" ? "ew-mango-before" : "ew-olive"),
      });
      const before = readJob(outPath);
      expect(row(before, "ew-mango").label1?.choice).toBe("Sports");
      const changed = { ...mango, tags: "malayalam,kochi,talk" };
      const plan = planLabelRun({ stations: [changed, olive], snapshot: before, vocab, batchCeiling: 100_000 });
      expect(plan.invalidations).toEqual([{ stationId: "ew-mango", reason: "source_fingerprint" }]);
      expect(plan.cacheHitIds).toEqual(["ew-olive"]);
      expect(buildServableIndex(before, [changed, olive], vocab).stations["ew-mango"]).toBeUndefined();

      let sawWithdrawal = false;
      const report = await runLabelJob({
        stations: [changed, olive],
        outPath,
        journalPath,
        vocab,
        batchCeiling: 100_000,
        transport: async ({ stationId }: { stationId: string }) => {
          expect(stationId).toBe("ew-mango");
          const mid = readJob(outPath);
          expect(mid.stations).toEqual(before.stations);
          expect(mid.invalidated).toEqual(["ew-mango"]);
          expect(stationLabelsFor("ew-mango", { file: mid })).toBeNull();
          expect(stationLabelsFor("ew-olive", { file: mid })?.labels).toEqual(["News"]);
          sawWithdrawal = true;
          return payload("ew-mango");
        },
      });
      expect(sawWithdrawal).toBe(true);
      expect(report.staleWithdrawn).toBe(true);
      expect(report.published).toBe(true);
      const after = readJob(outPath);
      expect(row(after, "ew-mango").sourceFingerprint).toBe(sourceFingerprint(changed));
      expect(row(after, "ew-mango").model).toBe("jev-test-1");
      expect(row(after, "ew-mango").vocabularyVersion).toBe(vocabularyVersion(vocab));
      expect(row(after, "ew-mango").label1?.choice).toBe("Malayalam film songs");
      expect(row(after, "ew-mango").label2?.confidence).toBe(0.59);
      expect(stationLabelsFor("ew-mango", { file: after })?.format).toBe("mostly_music");
      expect(stationLabelsFor("ew-mango", { file: after })?.labels).toEqual(["Malayalam film songs"]);
      expect(stationLabelsFor("ew-olive", { file: after })?.labels).toEqual(["News"]);

      const nextVocab = clone(vocab);
      nextVocab.labels = [...vocab.labels, "Classical"];
      const vocabPlan = planLabelRun({
        stations: [changed, olive],
        snapshot: after,
        vocab: nextVocab,
        batchCeiling: 100_000,
      });
      expect(vocabPlan.invalidations).toEqual([
        { stationId: "ew-mango", reason: "vocabulary_version" },
        { stationId: "ew-olive", reason: "vocabulary_version" },
      ]);
      let sawVocabWithdrawal = false;
      await runLabelJob({
        stations: [changed],
        outPath,
        journalPath,
        vocab: nextVocab,
        batchCeiling: 100_000,
        transport: async () => {
          expect(readJob(outPath).invalidated).toEqual(["ew-mango", "ew-olive"]);
          sawVocabWithdrawal = true;
          return payload("ew-mango");
        },
      });
      expect(sawVocabWithdrawal).toBe(true);
      const refreshed = readJob(outPath);
      expect(row(refreshed, "ew-mango").vocabularyVersion).toBe(vocabularyVersion(nextVocab));
      expect(refreshed.invalidated).toEqual(["ew-olive"]);
      expect(stationLabelsFor("ew-olive", { file: refreshed })).toBeNull();
    });
  });
});

describe("K01 A partial batch cannot replace the last good index", () => {
  const batch = () => [station("ew-later"), station("ew-bad"), station("ew-aaa-ok")];

  async function failBatch(paths: { dir: string; outPath: string; journalPath: string }, transport: (stationId: string) => Promise<unknown> | unknown) {
    const previous = readFileSync(PREVIOUS_PATH);
    writeFileSync(paths.outPath, previous);
    const ceiling = tokensFor(station("ew-aaa-ok")) + tokensFor(station("ew-bad"));
    const calls: string[] = [];
    const report = await runLabelJob({
      stations: batch(),
      outPath: paths.outPath,
      journalPath: paths.journalPath,
      vocab,
      batchCeiling: ceiling,
      transport: async ({ stationId }: { stationId: string }) => {
        calls.push(stationId);
        return transport(stationId);
      },
    });
    return { previous, ceiling, calls, report };
  }

  it("reports a malformed row and an over-ceiling call and leaves the previous snapshot readable", async () => {
    await withDir(async (paths) => {
      const { previous, ceiling, calls, report } = await failBatch(paths, (stationId) =>
        stationId === "ew-bad" ? payload("malformed") : payload(stationId),
      );
      expect(calls).toEqual(["ew-aaa-ok", "ew-bad"]);
      expect(report.failures).toEqual([
        { stationId: "ew-bad", reason: "malformed" },
        { stationId: "ew-later", reason: "over_ceiling" },
      ]);
      expect(report.tokenUse).toBe(ceiling);
      expect(report.remainingAllowance).toBe(0);
      expect(report.plan.batchCeiling).toBe(ceiling);
      expect(report.published).toBe(false);
      expect(readFileSync(paths.outPath)).toEqual(previous);
      const file = readJob(paths.outPath);
      expect(stationLabelsFor("ew-kept", { file })).toEqual({
        format: "mostly_talk_or_news",
        family: null,
        labels: ["News"],
      });
      const journal = readJob(paths.journalPath);
      expect(Object.keys(journal.stations)).toEqual(["ew-aaa-ok"]);
      const verified = row(journal, "ew-aaa-ok");
      expect(verified.stationId).toBe("ew-aaa-ok");
      expect(verified.sourceFingerprint).toBe(sourceFingerprint(station("ew-aaa-ok")));
      expect(verified.model).toBe("jev-test-1");
      expect(verified.vocabularyVersion).toBe(vocabularyVersion(vocab));
      noTmp(paths.dir);
    });
  });

  it("resumes by skipping verified rows and publishes only a complete snapshot", async () => {
    await withDir(async (paths) => {
      await failBatch(paths, (stationId) => (stationId === "ew-bad" ? payload("malformed") : payload(stationId)));
      const calls: string[] = [];
      const report = await runLabelJob({
        stations: batch(),
        outPath: paths.outPath,
        journalPath: paths.journalPath,
        vocab,
        batchCeiling: 1_000_000,
        transport: async ({ stationId }: { stationId: string }) => {
          calls.push(stationId);
          if (stationId === "ew-aaa-ok") throw new Error("verified row was sent again");
          if (stationId === "ew-bad") return payload("ew-bad-recovered");
          return payload(stationId);
        },
      });
      expect(calls).toEqual(["ew-bad", "ew-later"]);
      expect(report.failures).toEqual([]);
      expect(report.published).toBe(true);
      const file = readJob(paths.outPath);
      expect(stationLabelsFor("ew-kept", { file })).toEqual({
        format: "mostly_talk_or_news",
        family: null,
        labels: ["News"],
      });
      expect(row(file, "ew-aaa-ok").sourceFingerprint).toBe(sourceFingerprint(station("ew-aaa-ok")));
      expect(row(file, "ew-bad").model).toBe("jev-test-1");
      expect(row(file, "ew-later").vocabularyVersion).toBe(vocabularyVersion(vocab));
      expect(row(file, "ew-later").stationId).toBe("ew-later");
      noTmp(paths.dir);
    });
  });

  it("keeps the previous snapshot when a call is interrupted, then skips the verified row", async () => {
    await withDir(async (paths) => {
      const previous = readFileSync(PREVIOUS_PATH);
      writeFileSync(paths.outPath, previous);
      const calls: string[] = [];
      const interrupted = await runLabelJob({
        stations: batch(),
        outPath: paths.outPath,
        journalPath: paths.journalPath,
        vocab,
        batchCeiling: 1_000_000,
        transport: async ({ stationId }: { stationId: string }) => {
          calls.push(stationId);
          if (stationId === "ew-bad") throw new Error("interrupted");
          return payload(stationId);
        },
      });
      expect(calls).toEqual(["ew-aaa-ok", "ew-bad"]);
      expect(interrupted.failures).toEqual([{ stationId: "ew-bad", reason: "transport" }]);
      expect(interrupted.published).toBe(false);
      expect(interrupted.tokenUse).toBe(tokensFor(station("ew-aaa-ok")) + tokensFor(station("ew-bad")));
      expect(readFileSync(paths.outPath)).toEqual(previous);
      expect(stationLabelsFor("ew-kept", { file: readJob(paths.outPath) })).toEqual({
        format: "mostly_talk_or_news",
        family: null,
        labels: ["News"],
      });
      expect(Object.keys(readJob(paths.journalPath).stations)).toEqual(["ew-aaa-ok"]);
      noTmp(paths.dir);

      const resumed: string[] = [];
      const report = await runLabelJob({
        stations: batch(),
        outPath: paths.outPath,
        journalPath: paths.journalPath,
        vocab,
        batchCeiling: 1_000_000,
        transport: async ({ stationId }: { stationId: string }) => {
          resumed.push(stationId);
          if (stationId === "ew-aaa-ok") throw new Error("verified row was sent again");
          if (stationId === "ew-bad") return payload("ew-bad-recovered");
          return payload(stationId);
        },
      });
      expect(resumed).toEqual(["ew-bad", "ew-later"]);
      expect(report.published).toBe(true);
      expect(stationLabelsFor("ew-kept", { file: readJob(paths.outPath) })?.labels).toEqual(["News"]);
    });
  });
});

describe("K01 offline label regressions", () => {
  it("W3 reserves every fetch before sending it and preserves uncertain charges on resume", async () => {
    vi.useFakeTimers();
    const mango = station("ew-mango");
    const allowance = tokensFor(mango);
    await withDir(async ({ outPath, journalPath }) => {
      const reservations: number[] = [];
      const send = vi.fn(async () => {
        reservations.push(existsSync(journalPath) ? JSON.parse(readFileSync(journalPath, "utf8")).tokenUse : 0);
        if (reservations.length < 4) throw new Error("timeout");
        return Response.json(payload("ew-mango"));
      });
      const options = { stations: [mango], outPath, vocab, transport: jevTransport("fake", send) };
      const run = async (batchCeiling: number) => {
        const pending = runLabelJob({ ...options, batchCeiling });
        await vi.runAllTimersAsync();
        return pending;
      };
      const first = await run(allowance);
      expect(reservations).toEqual([allowance]);
      expect(first.calls).toEqual(["ew-mango"]);
      expect(first.failures).toEqual([{ stationId: "ew-mango", reason: "over_ceiling" }]);
      expect(first.published).toBe(false);
      const resumed = await run(allowance);
      expect(resumed.plan.deferredIds).toEqual(["ew-mango"]);
      expect(resumed.calls).toEqual([]);
      expect(resumed.tokenUse).toBe(allowance);
      expect(resumed.remainingAllowance).toBe(0);
      const final = await run(allowance * 4);
      expect(reservations).toEqual([1, 2, 3, 4].map((n) => n * allowance));
      expect(final.calls).toEqual(Array(3).fill("ew-mango"));
      expect(final.tokenUse).toBe(allowance * 4);
      expect(final.published).toBe(true);
      expect((await run(0)).tokenUse).toBe(0);
    });
  });

  it("W3 charges HTTP retries and stops before the next station when allowance runs out", async () => {
    vi.useFakeTimers();
    const mango = station("ew-mango");
    await withDir(async ({ outPath }) => {
      const send = vi.fn()
        .mockResolvedValueOnce(new Response(null, { status: 429 }))
        .mockResolvedValueOnce(new Response(null, { status: 503 }))
        .mockResolvedValueOnce(Response.json(payload("ew-mango")));
      const batchCeiling = tokensFor(mango) * 3;
      const pending = runLabelJob({
        stations: [mango, station("ew-olive")], outPath, vocab, batchCeiling,
        transport: jevTransport("fake", send),
      });
      await vi.runAllTimersAsync();
      const report = await pending;
      expect(send).toHaveBeenCalledTimes(3);
      expect(report.calls).toEqual(Array(3).fill("ew-mango"));
      expect(report.tokenUse).toBe(batchCeiling);
      expect(report.failures).toEqual([{ stationId: "ew-olive", reason: "over_ceiling" }]);
      expect(report.published).toBe(false);

      // Even a cache-only resume must not publish over the new ceiling.
      const resumed = await runLabelJob({
        stations: [mango], outPath, vocab, batchCeiling: 0, transport: jevTransport("fake", send),
      });
      expect(resumed.published).toBe(false);
      expect(resumed.failures[0]?.reason).toBe("over_ceiling");
      expect(send).toHaveBeenCalledTimes(3);
      expect(existsSync(outPath)).toBe(false);
    });
  });

  it("W3 bounds input by UTF-8 bytes and carries any higher provider usage into resume", async () => {
    const raw = { ...station("ew-mango"), tags: "റേഡിയോ" };
    const estimate = tokensFor(raw);
    expect(estimate).toBeGreaterThanOrEqual(Buffer.byteLength(JSON.stringify(buildRequestBody(raw, vocab))));
    await withDir(async ({ outPath }) => {
      const options = { stations: [raw], outPath, vocab, batchCeiling: estimate,
        transport: async () => ({ ...responsesFile["ew-mango"], usage: { input_tokens: estimate + 10 } }) };
      const report = await runLabelJob(options);
      expect(report.published).toBe(false);
      expect(report.tokenUse).toBe(estimate + 10);
      expect((await runLabelJob(options)).calls).toEqual([]);
    });
  });

  it("W4 preserves every row on ceiling and transport failures, suppressing only stale ids until publication", async () => {
    await withDir(async ({ outPath, dir }) => {
      const before = seedSnapshot();
      writeFileSync(outPath, JSON.stringify(before));
      const options = { stations: [station("ew-suno")], outPath, vocab, transport: async () => { throw new Error("interrupted"); } };
      for (const batchCeiling of [0, 100_000]) {
        expect((await runLabelJob({ ...options, batchCeiling })).published).toBe(false);
        const file = readJob(outPath);
        expect(file).toEqual({ ...before, invalidated: ["ew-suno"] });
        expect(stationLabelsFor("ew-suno", { file })).toBeNull();
        expect(stationPrimaryLabel("ew-suno", { file })).toBeNull();
        expect(stationShelfLabels("ew-suno", { file })).toEqual([]);
        expect(allStationShelfLabels({ file })["ew-suno"]).toBeUndefined();
        expect(stationPrimaryLabel("ew-legacy", { file })).toBe("News");
        noTmp(dir);
      }
      const report = await runLabelJob({ ...options, batchCeiling: 100_000, transport: async () => payload("ew-suno") });
      expect(report.published).toBe(true);
      const after = readJob(outPath);
      expect(after.invalidated).toEqual([]);
      expect(stationPrimaryLabel("ew-suno", { file: after })).toBe("Malayalam film songs");
    });
  });

  it("W5 schedules legacy rows within the ceiling and keeps them readable until relabelled", async () => {
    await withDir(async ({ outPath }) => {
      const raw = station("ew-legacy");
      const before = seedSnapshot();
      writeFileSync(outPath, JSON.stringify(before));
      const options = { stations: [raw], outPath, vocab, transport: async () => payload("ew-olive") };
      const deferred = await runLabelJob({ ...options, batchCeiling: 0 });
      expect(deferred.plan.legacy_unverified).toEqual(["ew-legacy"]);
      expect(deferred.plan.deferredIds).toEqual(["ew-legacy"]);
      expect(deferred.plan.invalidations).toEqual([]);
      expect(readJob(outPath)).toEqual(before);
      expect(stationPrimaryLabel("ew-legacy", { file: readJob(outPath) })).toBe("News");
      const relabelled = await runLabelJob({ ...options, batchCeiling: tokensFor(raw) });
      expect(relabelled.calls).toEqual(["ew-legacy"]);
      expect(isVerifiedRow(row(readJob(outPath), "ew-legacy"), raw, vocab)).toBe(true);
    });
  });

  it("W5 checks vocabulary versions even outside the catalog and limit", () => {
    const snapshot = seedSnapshot();
    snapshot.stations["ew-olive"].vocabularyVersion = "old";
    expect(buildServableIndex(snapshot, [], vocab).stations["ew-olive"]).toBeUndefined();
    const plan = planLabelRun({ stations: [station("ew-mango"), station("ew-olive")], limit: 1, snapshot, vocab });
    expect(plan.invalidations).toEqual([{ stationId: "ew-olive", reason: "vocabulary_version" }]);
    expect(plan.toLabelIds).toEqual(["ew-mango"]);
  });

  it.each([
    ["format", { choice: "mostly_music", confidence: 2 }],
    ["family", { choice: "pop", confidence: -1 }],
    ["family", { choice: "constructor", confidence: 1 }],
    ["family", { choice: "mostly_music", confidence: 1 }],
    ["label1", { choice: "pop", confidence: 1 }],
    ["label2", { choice: "News", confidence: NaN }],
    ["label3", { choice: "News", confidence: Infinity }],
    ["label1", { choice: "News" }],
  ] as const)("W6 rejects malformed %s answers in responses, caches and journals (%j)", (key, answer) => {
    const raw = station("ew-olive");
    const valid = responsesFile["ew-olive"];
    const response = { ...valid, answers: { ...valid.answers, [key]: answer } };
    const stored = { ...seedSnapshot().stations["ew-olive"], [key]: answer };
    const file = { stations: { "ew-olive": stored } };
    expect(rowFromPayload(raw, response, vocab)).toBeNull();
    expect(isVerifiedRow(stored, raw, vocab)).toBe(false);
    for (const source of [{ snapshot: file }, { journal: file }]) {
      expect(planLabelRun({ stations: [raw], vocab, ...source }).callIds).toEqual(["ew-olive"]);
    }
    expect(buildServableIndex(file, [], vocab).stations["ew-olive"]).toBeUndefined();
  });

  it("W6 accepts null and boundary confidences but never serves out-of-range answers", () => {
    const valid = clone(responsesFile["ew-olive"]);
    const answers = { ...valid.answers, format: { choice: "mostly_music", confidence: null },
      family: { choice: "pop", confidence: 0 }, label1: { choice: "News", confidence: 1 } };
    expect(rowFromPayload(station("ew-olive"), { ...valid, answers }, vocab)).not.toBeNull();
    const file = { generatedAt: null, model: null, stations: { bad: {
      format: { choice: "mostly_music", confidence: 2 }, family: { choice: "pop", confidence: NaN },
      label1: { choice: "News", confidence: Infinity }, label2: { choice: "Sports", confidence: -1 },
    } } };
    expect(stationLabelsFor("bad", { file, minConfidence: -2 })).toBeNull();
    expect(stationPrimaryLabel("bad", { file })).toBeNull();
    expect(allStationShelfLabels({ file })).toEqual({});
  });

  it("W9 keeps station selectors distinct in dedupe and fingerprints while ignoring volatile query keys", () => {
    const music = { ...station("ew-mango"), url: "https://stream.example/live?station=music&lang=en" };
    const talk = { ...station("ew-olive"), url: "https://stream.example/live?station=talk&lang=en" };
    const mirror = { ...music, url: "http://stream.example/live/?ts=1&LANG=en&utm_source=x&station=music&icy=1" };
    expect(planLabelRun({ stations: [music, talk], vocab }).uniqueIds).toEqual(["ew-mango", "ew-olive"]);
    expect(sourceFingerprint(music)).not.toBe(sourceFingerprint({ ...music, url: talk.url }));
    expect(sourceFingerprint(music)).toBe(sourceFingerprint(mirror));
    expect(normalizeStreamUrl("https://stream.example/live?a=x%26b%3Dy"))
      .not.toBe(normalizeStreamUrl("https://stream.example/live?a=x&b=y"));
  });
});
