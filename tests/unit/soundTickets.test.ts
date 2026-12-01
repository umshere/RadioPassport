import { readFileSync } from "node:fs";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { StaticRouter } from "react-router-dom/server";
import { describe, expect, it } from "vitest";
import { genreBySlug, soundTickets, tagGenre } from "~/components/genre/genrePage";
import { SoundTicketLink } from "~/components/genre/SoundTicketLink";
import { siteBackFor } from "~/utils/hallReturn";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(new URL(`../../${path}`, import.meta.url), "utf8");
const slug = (tag: string) => tagGenre(tag)?.slug ?? null;

describe("style words as tickets to their sky", () => {
  it("sends Led Zeppelin's words to the right skies", () => {
    expect(slug("70s")).toBe("oldies");
    expect(slug("Album rock")).toBe("rock");
    expect(slug("Arena rock")).toBe("rock");
    expect(slug("Blues rock")).toBe("rock");
    expect(slug("British blues")).toBe("jazz");
    expect(slug("British metal")).toBe("metal");
    expect(slug("Classic rock")).toBe("rock");
    expect(slug("Hard rock")).toBe("rock");
  });

  it("reads the other sounds and their spellings", () => {
    expect(slug("Hip-hop")).toBe("hiphop-rnb");
    expect(slug("R&B")).toBe("hiphop-rnb");
    expect(slug("Bollywood")).toBe("film");
    expect(slug("Techno")).toBe("electronic");
    expect(slug("Dance pop")).toBe("electronic");
    expect(slug("Classic hits")).toBe("oldies");
    expect(slug("’80s")).toBe("oldies");
    expect(slug("Top 40")).toBe("pop");
    expect(slug("K-pop")).toBe("pop");
    expect(slug("Country")).toBe("country");
    expect(slug("Bluegrass")).toBe("country");
    expect(slug("Reggaeton")).toBe("latin");
    expect(slug("Salsa")).toBe("latin");
    expect(slug("Pop punk")).toBe("punk");
    expect(slug("Heavy metal")).toBe("metal");
    expect(slug("Christian rock")).toBe("christian");
    expect(slug("Gospel")).toBe("christian");
    expect(slug("Celtic")).toBe("folk");
    expect(slug("Baroque")).toBe("classical");
    expect(slug("Smooth jazz")).toBe("jazz");
  });

  it("gives no sky to words that name no sound", () => {
    expect(tagGenre("News")).toBeNull();
    expect(tagGenre("Talk")).toBeNull();
    expect(tagGenre("Merseybeat")).toBeNull();
    expect(tagGenre(" ")).toBeNull();
  });

  it("sends a word with no sky of its own to the fallback sky, or nowhere", () => {
    const rock = genreBySlug("rock");
    expect(soundTickets(["Hard rock", "Merseybeat"], rock)).toEqual([
      { text: "Hard rock", genre: rock, own: true },
      { text: "Merseybeat", genre: rock, own: false },
    ]);
    expect(soundTickets(["Merseybeat"])[0]!.genre).toBeNull();
  });

  it("draws a ticket that lands on the sky, and a plain word with nowhere to go", () => {
    const render = (text: string, genre = tagGenre(text)) =>
      renderToStaticMarkup(
        createElement(StaticRouter, { location: "/artist/x" }, createElement(SoundTicketLink, { ticket: { text, genre, own: true } })),
      );
    const ticket = render("Blues rock");
    expect(ticket).toContain('href="/genre/rock"');
    expect(ticket).toContain('class="ew-sound-ticket"');
    expect(ticket).toContain("ew-sound-ticket-stub");
    expect(ticket).toContain('aria-label="Blues rock: open the Rock sky"');
    const plain = render("Merseybeat", null);
    expect(plain).not.toContain("href");
    expect(plain).toContain("ew-sound-ticket is-plain");
  });

  it("puts tickets on the artist page and the desk, in place of the moving ticker", () => {
    const poster = read("app/components/artist/ArtistPoster.tsx");
    expect(poster).toContain("soundTickets(tags, skies[0] ?? null)");
    expect(poster).toContain("<SoundTicketLink ticket={ticket} />");
    expect(poster).not.toContain("ew-artist-page-ticker");
    const plays = read("app/components/desk/DeskPlays.tsx");
    expect(plays).toContain("tagGenre(text)");
    expect(plays).toContain("<SoundTicketLink");
    const css = readAppCss();
    expect(css).toContain(".ew-sound-ticket-stub");
    expect(css).not.toContain("ew-artist-ticker");
    // .ew-ticket is the share sheet's ticket; sound tickets keep their own name.
    expect(read("app/components/genre/SoundTicketLink.tsx")).not.toMatch(/"ew-ticket[ "-]/);
  });
});

describe("one small back arrow on every page but Home", () => {
  it("knows where back goes", () => {
    expect(siteBackFor("/", "abc")).toBe("none");
    expect(siteBackFor("/listen", "abc")).toBe("hall");
    expect(siteBackFor("/listen", "default")).toBe("hall");
    expect(siteBackFor("/artist/led-zeppelin", "k1")).toBe("history");
    expect(siteBackFor("/genre/rock", "default")).toBe("home");
    expect(siteBackFor("/about", null)).toBe("home");
  });

  it("sits in the site bar, left of the wordmark, and the desk drops its own row", () => {
    const bar = read("app/components/SiteBar.tsx");
    expect(bar.indexOf("<SiteBack />")).toBeGreaterThan(bar.indexOf('className="ew-site-bar-left"'));
    expect(bar.indexOf("<SiteBack />")).toBeLessThan(bar.indexOf("<SignalWordmark"));
    expect(bar).toContain("navigate(-1)");
    expect(read("app/pages/ListenRedesign.tsx")).not.toContain("ew-desk-return");
    expect(readAppCss()).toMatch(/\.ew-site-back \{[^}]*height: 44px/);
  });
});

describe("the mini player's station name opens the desk", () => {
  it("wraps the name in a link to the desk", () => {
    const dock = read("app/components/PlayerDock.tsx");
    const at = dock.indexOf('className="rp-dock-title min-w-0 flex-1"');
    expect(at).toBeGreaterThan(-1);
    expect(dock.lastIndexOf('to="/listen"', at)).toBeGreaterThan(dock.lastIndexOf("</Link>", at));
    expect(dock.indexOf("{nowPlaying.name}</strong>", at)).toBeGreaterThan(at);
    expect(dock).toContain("aria-label={`${nowPlaying.name}: open the desk`}");
  });
});
