import { describe, expect, it } from "vitest";
import { keeperMoves, type MoveContext } from "~/components/keeper/keeperMoves";
import type { KeeperFacts } from "~/components/keeper/keeperFacts";

const facts = (over: Partial<KeeperFacts> = {}): KeeperFacts =>
  ({
    station: { name: "Mohanlal hits", country: "India", language: "malayalam", bitrate: 128, codec: "mp3", tags: [] },
    city: "Kerala",
    hour: { clock: "23:17", localHour: 23, solar: "Night" },
    titles: "none",
    track: null,
    dossier: null,
    ...over,
  }) as KeeperFacts;

const ctx = (over: Partial<MoveContext> = {}): MoveContext => ({
  facts: facts(),
  askEnabled: true,
  offline: false,
  subject: "Mohanlal",
  topics: ["Kerala", "India", "Malayalam"],
  hasSimilar: true,
  canShare: true,
  hushed: false,
  surface: "sheet",
  last: null,
  asked: new Set(),
  ...over,
});

const ids = (c: MoveContext) => keeperMoves(c).map((m) => m.id);

describe("keeperMoves", () => {
  it("never offers more than three", () => {
    expect(keeperMoves(ctx()).length).toBeLessThanOrEqual(3);
    expect(keeperMoves(ctx({ last: { role: "topic", topic: "Kerala" } })).length).toBeLessThanOrEqual(3);
  });

  it("leads with the person a station is named for", () => {
    expect(ids(ctx())[0]).toBe("subject");
    expect(keeperMoves(ctx())[0]!.label).toBe("Tell me about Mohanlal");
  });

  it("asks about the artist only once confirmed, and never for what the screen already says", () => {
    const sent = facts({ titles: "sent", track: { artist: "Yesudas", title: "Song" } });
    expect(keeperMoves(ctx({ facts: sent, subject: null, artist: "Yesudas" }))[0]!.label).toBe("Tell me about Yesudas");
    for (const surface of ["sheet", "desk"] as const) {
      const labels = keeperMoves(ctx({ facts: sent, subject: null, topics: [], surface })).map((m) => m.label);
      expect(labels.join("|")).not.toMatch(/playing|this song|this artist|language|hour there|this station/i);
    }
  });

  it("after a person's story offers their facts first, then the place", () => {
    const moves = keeperMoves(ctx({ last: { role: "subject", topic: "Mohanlal" }, asked: new Set(["subject"]) }));
    expect(moves[0]!.id).toMatch(/^facts:/);
    expect(moves[0]!.label).toBe("A few facts about Mohanlal");
    expect(moves.map((m) => m.id)).toContain("topic:kerala");
  });

  it("drops a move once used, and the facts move once the facts are shown", () => {
    const moves = ids(ctx({ last: { role: "facts", topic: "Mohanlal" }, asked: new Set(["subject", "topic:kerala"]) }));
    expect(moves.some((id) => id.startsWith("facts:"))).toBe(false);
    expect(moves).not.toContain("topic:kerala");
    expect(moves[0]).toBe("topic:india");
  });

  it("offers only what works with the notebook shut or unreachable", () => {
    const shut = keeperMoves(ctx({ askEnabled: false }));
    expect(shut.every((m) => m.role !== "subject" && m.role !== "topic" && m.role !== "facts")).toBe(true);
    const offline = keeperMoves(ctx({ offline: true, last: { role: "typed" } }));
    expect(offline.every((m) => m.role !== "subject" && m.role !== "topic" && m.role !== "facts")).toBe(true);
  });

  it("leaves out what the desk already shows", () => {
    const moves = ids(ctx({ surface: "desk", subject: null, topics: [], facts: facts({ titles: "sent", track: { artist: "A", title: "T" } }) }));
    expect(moves).not.toContain("similar");
  });

  it("offers 'Quiet, please' only when opened from a murmur or already hushed", () => {
    expect(ids(ctx())).not.toContain("hush");
    const fromMurmur = keeperMoves(ctx({ last: { role: "murmur", topic: "Kerala" } }));
    expect(fromMurmur.map((m) => m.id)).toContain("hush");
    expect(fromMurmur.find((m) => m.id === "hush")!.label).toBe("Quiet, please");
    expect(keeperMoves(ctx({ hushed: true, last: { role: "hush" } })).find((m) => m.id === "hush")!.label).toBe("Speak up again");
  });

});

describe("keeperMoves: the sheet keeps to the music", () => {
  const zeppelin = facts({
    station: { name: "Exclusively Led Zeppelin", country: "The United Arab Emirates", language: "english", bitrate: 128, codec: "mp3", tags: ["classic rock"] },
    city: "",
    titles: "sent",
    track: { artist: "Led Zeppelin", title: "Kashmir" },
  });
  const music = (over: Partial<MoveContext> = {}) =>
    ctx({ facts: zeppelin, subject: "Led Zeppelin", topics: ["classic rock"], focus: "music", ...over });
  const placeIds = ["hop"];

  it("opens on the artist, when confirmed, and more like this", () => {
    const moves = keeperMoves(music({ artist: "Led Zeppelin", subject: null }));
    expect(moves.map((m) => m.label)).toEqual(["Tell me about Led Zeppelin", "More like this", "Tell me about classic rock"]);
  });

  it("never offers the place, its hour or its language, whatever was just said", () => {
    const lasts: Array<MoveContext["last"]> = [
      null,
      { role: "similar" },
      { role: "subject", topic: "Led Zeppelin" },
      { role: "typed" },
    ];
    for (const last of lasts) {
      for (const asked of [new Set<string>(), new Set(["similar", "subject"])]) {
        const moves = keeperMoves(music({ last, asked }));
        expect(moves.map((m) => m.id).filter((id) => placeIds.includes(id))).toEqual([]);
        expect(moves.some((m) => /United Arab Emirates|hour|language/i.test(m.label))).toBe(false);
      }
    }
  });

  it("with no song names, leads with the artist the station is for and the sound", () => {
    const quiet = music({ facts: { ...zeppelin, titles: "none", track: null } });
    expect(ids(quiet)).toEqual(["similar", "subject", "topic:classicrock"]);
  });

  it("leaves the desk as it was: the place is still the desk's to tell", () => {
    expect(ids(ctx())).toContain("topic:kerala");
    expect(keeperMoves(ctx({ subject: null })).some((m) => m.id === "language" || m.id === "topic:kerala")).toBe(true);
  });
});
