import { readFileSync } from "node:fs";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it, vi } from "vitest";
import { DeskOnAir } from "~/components/desk/DeskOnAir";
import { TicketPaper, TicketStatus, type TicketTransport } from "~/components/desk/DeskTicket";
import { canInvite, matchesStationAudio, watchTicketMinute } from "~/components/desk/ticketInvitation";
import { buildKeeperFacts } from "~/components/keeper/keeperFacts";
import { VOICE } from "~/components/keeper/keeperVoice";
import {
  interpretDeskListening, journeyPlayable, requestJourney, type Proposal,
} from "~/services/keeper/journeyClient";
import { CURATED_STATIONS } from "~/utils/curatedStations";

// Frozen k1212 cases.json values, kept here so the suite runs without the private packet.
const now = new Date("2026-12-12T15:10:00Z");
const station = (id: string) => CURATED_STATIONS.find((item) => item.uuid === "ew-curated-" + id)!;
const origin = station("radio-mango");
const target = station("radio-suno-917");
const kochi = station("akashvani-kochi");
const rainbow = station("fm-rainbow-kochi");
const question = "Keep Malayalam but take me outside India";
const choice = { choice: "language_abroad", language: "ml" } as const;
const base = { v: 1, originId: origin.uuid };
const wire = { ...base, status: "proposal", intent: "language_abroad", targetId: target.uuid,
  reason: "same_language_other_country", language: "ml" };
const proposal: Proposal = { status: "proposal", origin, target, intent: "language_abroad", language: "ml" };
const replies = (...values: unknown[]) => {
  const requests: unknown[] = [];
  const fetchImpl: typeof fetch = async (path, init) => {
    requests.push([path, init?.method, JSON.parse(String(init?.body))]);
    return Response.json(values.shift());
  };
  return { requests, fetchImpl, compatible: () => true, current: () => true };
};
const paper = (trip: Proposal = proposal, onSwitch = vi.fn()) =>
  renderToStaticMarkup(createElement(TicketPaper, { proposal: trip, now, onStay: vi.fn(), onSwitch }));

function media() {
  const audio = Object.assign(new EventTarget(), {
    currentTime: 0, currentSrc: origin.streamUrl!, readyState: 4, paused: false,
    played: { length: 0, start: () => 0, end: () => 60 },
  });
  const tick = (seconds: number) => {
    for (let i = 0; i < seconds; i++) {
      audio.currentTime++;
      audio.dispatchEvent(new Event("timeupdate"));
    }
  };
  return { audio: audio as unknown as HTMLAudioElement, tick };
}

describe("K05 · A single invitation at the right moment", () => {
  it("uses 60 seconds of matching media, offers once and leaves audio alone", () => {
    const { audio, tick } = media();
    const invite = vi.fn();
    const detach = watchTicketMinute(audio, true, () => matchesStationAudio(audio, origin), () => true, invite);
    tick(59);
    expect(invite).not.toHaveBeenCalled();
    tick(1);
    expect(invite).toHaveBeenCalledOnce();
    // A pause after the offer neither repeats nor withdraws it.
    audio.dispatchEvent(new Event("pause"));
    tick(80);
    expect(invite).toHaveBeenCalledOnce();
    expect(audio.currentSrc).toBe(origin.streamUrl);
    expect(VOICE.journey.inviteLanguage("Malayalam", "Doha")).toBe("Malayalam is on air in Doha too.");
    detach();
  });

  it("recognizes a late Desk entry, including an already stamped city", () => {
    const { audio } = media();
    audio.currentTime = 60;
    Object.assign(audio.played, { length: 1 });
    const invite = vi.fn();
    watchTicketMinute(audio, true, () => true, () => true, invite)();
    expect(invite).toHaveBeenCalledOnce();
    watchTicketMinute(audio, false, () => true, () => true, invite)();
    expect(invite).toHaveBeenCalledOnce();
  });

  it("replaces the existing recommendation while shown and leaves it intact otherwise", () => {
    const card = {
      onAir: { kind: "silent" } as const, facts: buildKeeperFacts(origin, null, now), playing: true,
      plate: null, pick: kochi, onTune: vi.fn(), onSeeAll: vi.fn(),
    };
    const old = renderToStaticMarkup(createElement(DeskOnAir, card));
    const offered = renderToStaticMarkup(createElement(DeskOnAir, { ...card, ticket: VOICE.journey.inviteAction }));
    expect(old).toContain('data-qa="desk-recommendation"');
    expect(old).not.toContain("Show me where");
    expect(offered).toContain("Show me where");
    expect(offered).not.toContain('data-qa="desk-recommendation"');
    expect(card.onTune).not.toHaveBeenCalled();
  });
});

describe("K05 · Respect listener attention", () => {
  it.each(["quiet", "sheet", "typing", "carSurface", "hidden"])("withholds the offer for %s", (key) => {
    const attention = { quiet: false, sheet: false, typing: false, carSurface: false, visible: true };
    expect(canInvite(attention)).toBe(true);
    expect(canInvite({ ...attention, [key]: true, visible: key !== "hidden" })).toBe(false);
  });

  it.each(["waiting", "pause", "stalled", "seeking", "emptied", "error", "loadstart"])(
    "restarts the minute after %s", (event) => {
      const { audio, tick } = media();
      const invite = vi.fn();
      const detach = watchTicketMinute(audio, false, () => true, () => true, invite);
      tick(59);
      audio.dispatchEvent(new Event(event));
      tick(60);
      expect(invite).not.toHaveBeenCalled();
      tick(1);
      expect(invite).toHaveBeenCalledOnce();
      detach();
    },
  );

  it("no compatible match · rematches once, repeating the typed request with the failed ID", async () => {
    const mock = replies(wire, wire);
    const result = await requestJourney(origin, { question }, { ...mock, compatible: () => false });
    expect(result?.status).toBe("no_match");
    expect(mock.requests).toEqual([
      ["/api/keeper/journey", "POST", { ...base, question }],
      ["/api/keeper/journey", "POST", { ...base, question, excludedIds: [target.uuid] }],
    ]);
    expect(journeyPlayable(target, { canPlayType: () => "" }, false)).toBe(false);
  });

  it("no compatible match · an ambiguous request carries the resolved language into the rematch", async () => {
    const mock = replies(wire, wire);
    await requestJourney(origin, { question: "Take me somewhere different" }, { ...mock, compatible: () => false });
    expect((mock.requests[1] as unknown[])[2]).toMatchObject({ language: "ml", excludedIds: [target.uuid] });
  });
});

describe("K06 · Inspect a ticket while continuing to listen", () => {
  it("renders the two clocks, one notebook reason and the two actions in reading order", () => {
    const onSwitch = vi.fn();
    const html = paper(proposal, onSwitch);
    expect(html).toMatch(/Keeper’s notebook · Return ticket.*Kochi.*20:40.*Radio Mango.*Doha.*18:10.*Radio Suno 91.7 FM/);
    expect(html).toContain("Radio Suno in Doha also broadcasts in Malayalam. I’ll hold your place in Kochi.");
    expect(html).toMatch(/Listen to Radio Suno.*Stay in Kochi/);
    expect(html.match(/<button/g)).toHaveLength(2);
    expect(html).not.toMatch(/<audio|<img|https:/);
    expect(onSwitch).not.toHaveBeenCalled();
  });

  it("A usable web ticket · keeps the dock reachable and wires Back, Escape and focus restoration", () => {
    const controller = readFileSync("app/components/desk/useDeskTicket.tsx", "utf8");
    const ticket = readFileSync("app/components/desk/DeskTicket.tsx", "utf8");
    const css = readFileSync("app/styles/11-desk.css", "utf8");
    expect(controller).toContain('event.key !== "Escape"');
    expect(controller).toContain("control?.focus({ preventScroll: true })");
    expect(ticket).toContain('historyAction === "POP"');
    expect(ticket).toContain("onClick={onStay}");
    expect(ticket + controller).not.toMatch(/<audio|new Audio|\.stop\(|\.play\(|\.pause\(/);
    expect(css).toMatch(/\.ew-journey \{[^}]*scroll-margin-block: [^;]*--desk-floor/);
    expect(css).toMatch(/\.ew-journey button, \.ew-journey-choices button \{[^}]*min-height: 48px/);
  });
});

describe("K06 · A direct request needs no typing lesson", () => {
  it("keeps the typed question when a clarification adds the language", async () => {
    const mock = replies(wire);
    await requestJourney(origin, { question, language: "ml" }, mock);
    expect(mock.requests).toEqual([["/api/keeper/journey", "POST", { ...base, question, language: "ml" }]]);
  });

  it("takes geography from the catalog when the playing copy has none", async () => {
    const thin = { ...origin, countryCode: null, country: "", city: null, latitude: null, longitude: null };
    const result = await requestJourney(thin, choice, replies(wire));
    expect(result).toEqual(proposal);
  });

  it("resolves the chip and typed request to the same trusted local station", async () => {
    const mock = replies({ ...wire, url: "bogus", name: "bogus" }, wire);
    expect(interpretDeskListening(question).intent).toBe("language_abroad");
    expect(await requestJourney(origin, choice, mock)).toEqual(proposal);
    expect(await requestJourney(origin, { question }, mock)).toEqual(proposal);
    expect(mock.requests).toEqual([
      ["/api/keeper/journey", "POST", { ...base, ...choice }],
      ["/api/keeper/journey", "POST", { ...base, question }],
    ]);
    expect(VOICE.journey.chipLanguage("Malayalam")).toBe("Malayalam, another country");
  });

  it("distinguishes the city format from current speech and refuses weak matches", async () => {
    const text = "Same city, less talk";
    expect(interpretDeskListening(text).intent).toBe("city_music");
    const mock = replies({ ...base, status: "no_match", intent: "city_music", reason: "insufficient_evidence" },
      { ...base, status: "proposal", intent: "city_music", reason: "same_city_music_format", targetId: kochi.uuid });
    expect((await requestJourney(origin, { question: text }, mock))?.status).toBe("no_match");
    const match = await requestJourney(origin, { choice: "city_music" }, mock);
    if (match?.status !== "proposal") throw new Error("Expected city music ticket");
    expect(paper(match)).toContain("Akashvani Kochi is listed in Kochi as a music station. I’ll hold your place.");
  });

  it("keeps Return local and lets existing questions and pass-through reach Ask", async () => {
    expect(interpretDeskListening("Take me back").intent).toBe("return");
    for (const text of ["What’s playing?", "Tell me about city pop", "Take me to dawn", "Who’s this station?"]) {
      expect(interpretDeskListening(text).intent).toBe("existing_answer");
    }
    const mock = replies({ ...base, status: "pass_through", intent: "existing_answer" });
    expect(await requestJourney(origin, { question }, mock)).toEqual({ status: "pass_through" });
    expect(mock.requests).toHaveLength(1);
  });

  it("accepts only distinct listed languages for a clarification", async () => {
    const clarify = { ...base, originId: rainbow.uuid, status: "clarify", intent: "language_abroad" };
    const mock = replies({ ...clarify, options: ["ml", "en"] }, { ...clarify, options: ["ml", "unknown"] });
    const action = { question: "Same language abroad" };
    expect(await requestJourney(rainbow, action, mock)).toEqual({ status: "clarify", options: ["ml", "en"] });
    expect(await requestJourney(rainbow, action, mock)).toBeNull();
  });
});

describe("K06 · Ignore stale or future responses", () => {
  it("drops obsolete origins, generations, visits, versions and unknown destinations", async () => {
    const mock = replies({ ...wire, v: 2 }, { ...wire, originId: kochi.uuid }, { ...wire, targetId: "suno" }, wire);
    expect(await requestJourney(origin, choice, mock)).toBeNull();
    expect(await requestJourney(origin, choice, mock)).toBeNull();
    expect((await requestJourney(origin, choice, mock))?.status).toBe("no_match");
    let active = true;
    const pending = requestJourney(origin, choice, { ...mock, current: () => active });
    active = false;
    expect(await pending).toBeNull();
  });

  it("times out without a second interpretation or late rematch", async () => {
    const fetchImpl = vi.fn(() => new Promise<Response>(() => {}));
    expect(await requestJourney(origin, choice, { ...replies(), fetchImpl, timeoutMs: 1 })).toBeNull();
    expect(fetchImpl).toHaveBeenCalledOnce();
  });
});

describe("K09 · Use art and motion to show real changes", () => {
  it("shows the connecting, away and failed controls only in the corresponding state", () => {
    const status = (state: Exclude<TicketTransport["state"], "idle">) => renderToStaticMarkup(createElement(
      TicketStatus, { transport: { state, origin, target, intent: "language_abroad", onRetry: vi.fn(), onReturn: vi.fn() } },
    ));
    expect(status("connecting")).toMatch(/disabled.*Connecting to Radio Suno…/);
    expect(status("connecting")).not.toContain("Another shore");
    expect(status("away")).toMatch(/Same language. Another shore.*Back to Radio Mango/);
    expect(status("failed")).toMatch(/Radio Suno didn’t connect.*Try Radio Suno again.*Back to Radio Mango/);
    const css = readFileSync("app/styles/11-desk.css", "utf8").split("/* The Keeper’s return ticket")[1]!;
    expect(css).toMatch(/prefers-reduced-motion: no-preference[\s\S]*:not\(\[data-motion="reduced"\]\)[\s\S]*240ms/);
    expect(css).not.toContain("#");
  });

  it("Missing art and uncertain geography · omits unknown clocks and never borrows a state as city", () => {
    const html = paper({ ...proposal, target: { ...target, city: null, latitude: null, longitude: null } });
    expect(html).toContain("Radio Suno in Qatar");
    expect(html).not.toMatch(/Doha|18:10|--:--|<img/);
    expect(html).toContain("Listen to Radio Suno");
  });
});
