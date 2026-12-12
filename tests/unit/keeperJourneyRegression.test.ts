import { describe, expect, it, vi } from "vitest";
import { buildKeeperFacts } from "~/components/keeper/keeperFacts";
import { handleKeeperAsk } from "~/services/keeper/keeper.server";
import { createTokenBucket } from "~/services/keeper/rateLimit.server";
import { EMPTY_ROOM } from "~/state/roomStore";
import { CURATED_STATIONS } from "~/utils/curatedStations";

/* K02 "Route a listening request before looking up a topic": the legacy Ask
   route must not answer a change request with an encyclopedia or a Dawn hop. */

const mango = CURATED_STATIONS.find((s) => s.uuid === "ew-curated-radio-mango")!;
const facts = buildKeeperFacts(
  mango,
  { signal: { status: "empty", track: null, message: null }, dossier: EMPTY_ROOM.dossier },
  new Date("2026-12-12T15:10:00Z"),
);
const ON = { KEEPER_ASK_ENABLED: "true" } as unknown as NodeJS.ProcessEnv;

async function ask(question: string) {
  const fetchImpl = vi.fn(async () => new Response(JSON.stringify({
    type: "standard",
    title: "City",
    extract: "A city is a human settlement of a substantial size.",
  }), { status: 200, headers: { "Content-Type": "application/json" } }));
  const response = await handleKeeperAsk(
    new Request("http://localhost/api/keeper/ask", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ question, facts }),
    }),
    {
      env: ON,
      fetchImpl: fetchImpl as unknown as typeof fetch,
      bucket: createTokenBucket({ capacity: 5, refillPerHour: 5 }),
    },
  );
  return { body: await response.json(), fetchImpl };
}

describe("K02 legacy Ask: change requests are not lookups or hour hops", () => {
  for (const question of ["Same city, less talk", "Keep Malayalam but take me outside India"]) {
    it(`"${question}"`, async () => {
      const { body, fetchImpl } = await ask(question);
      expect(body.intent ?? "").not.toMatch(/^knowledge_/);
      expect(body.intent).not.toBe("hour_hop");
      expect(body.action).toBeUndefined();
      expect(fetchImpl).not.toHaveBeenCalled();
    });
  }
  it("city pop still works as a genre", async () => {
    const { body } = await ask("Tell me about city pop");
    expect(body.topic).toBe("city pop");
  });
});
