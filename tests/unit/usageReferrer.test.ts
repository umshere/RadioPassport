import { describe, expect, it } from "vitest";
import { classifyReferrer, usagePage } from "~/utils/usage";

describe("classifyReferrer", () => {
  it("prioritizes utm_source aliases", () => {
    expect(classifyReferrer("?utm_source=ig&utm_medium=paid", "")).toBe("instagram");
    expect(classifyReferrer("?utm_source=Instagram", "https://google.com")).toBe("instagram");
    expect(classifyReferrer("?utm_source=fb", "")).toBe("facebook");
    expect(classifyReferrer("?utm_source=whatsapp", "")).toBe("whatsapp");
    expect(classifyReferrer("?utm_source=twitter", "")).toBe("x");
    expect(classifyReferrer("?utm_source=ddg", "")).toBe("search");
  });

  it("buckets document.referrer hostnames and ignores own host", () => {
    expect(classifyReferrer("", "https://l.instagram.com/")).toBe("instagram");
    expect(classifyReferrer("", "https://m.facebook.com/foo")).toBe("facebook");
    expect(classifyReferrer("", "https://www.threads.net/@elsewhere")).toBe("threads");
    expect(classifyReferrer("", "https://t.co/abc123")).toBe("x");
    expect(classifyReferrer("", "https://www.google.co.in/")).toBe("google");
    expect(classifyReferrer("", "https://duckduckgo.com/")).toBe("search");
    expect(classifyReferrer("", "https://elsewheremusic.com/listen")).toBe("direct");
    expect(classifyReferrer("", "https://example.org/blog")).toBe("other");
  });

  it("falls back to igshid/fbclid when referrer is stripped, else direct", () => {
    expect(classifyReferrer("?igshid=abc", "")).toBe("instagram");
    expect(classifyReferrer("?fbclid=xyz", "")).toBe("facebook");
    expect(classifyReferrer("?fbclid=xyz", "https://l.instagram.com/")).toBe("instagram");
    expect(classifyReferrer("", "")).toBe("direct");
  });
});

describe("usagePage", () => {
  it("buckets artist and genre pages separately", () => {
    expect(usagePage("/")).toBe("home");
    expect(usagePage("/listen")).toBe("desk");
    expect(usagePage("/artist/yesudas")).toBe("artist");
    expect(usagePage("/artists")).toBe("artist");
    expect(usagePage("/genre/malayalam")).toBe("genre");
    expect(usagePage("/genres")).toBe("genre");
    expect(usagePage("/about")).toBe("about");
    expect(usagePage("/t/1234")).toBe("ticket");
    expect(usagePage("/privacy")).toBe("other");
  });
});
