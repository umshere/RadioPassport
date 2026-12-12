import { mkdtempSync, readFileSync, readdirSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  STATION_LABEL_MIN_CONFIDENCE,
  stationLabelsFor,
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
  normalizeStreamUrl,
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
    expect(plan.cacheHits).toBe(2);
    expect(plan.cacheHitIds).toEqual(["ew-legacy", "ew-olive"]);
    expect(plan.invalidations).toEqual([{ stationId: "ew-suno", reason: "source_fingerprint" }]);
    expect(plan.batchCeiling).toBe(50_000);
    expect(plan.toLabelIds).toEqual(["ew-aaa-ok", "ew-bad", "ew-later", "ew-mango", "ew-suno"]);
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
          expect(mid.stations["ew-mango"]).toBeUndefined();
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
          expect(readJob(outPath).stations["ew-mango"]).toBeUndefined();
          sawVocabWithdrawal = true;
          return payload("ew-mango");
        },
      });
      expect(sawVocabWithdrawal).toBe(true);
      const refreshed = readJob(outPath);
      expect(row(refreshed, "ew-mango").vocabularyVersion).toBe(vocabularyVersion(nextVocab));
      expect(stationLabelsFor("ew-olive", { file: refreshed })?.labels).toEqual(["News"]);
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
