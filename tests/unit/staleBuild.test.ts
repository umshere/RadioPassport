import { describe, expect, it } from "vitest";
import { STALE_BUILD_SCRIPT } from "~/utils/staleBuild";

function run(readyState = "loading") {
  const store = new Map<string, string>();
  let listener: (e: unknown) => void = () => {};
  let reloads = 0;
  new Function("addEventListener", "document", "sessionStorage", "location", STALE_BUILD_SCRIPT)(
    (_type: string, fn: (e: unknown) => void) => {
      listener = fn;
    },
    { readyState },
    { getItem: (k: string) => store.get(k) ?? null, setItem: (k: string, v: string) => store.set(k, v) },
    { reload: () => reloads++ },
  );
  return { fail: (target: unknown) => listener({ target }), reloads: () => reloads };
}

const css = { tagName: "LINK", href: "https://elsewheremusic.com/assets/tailwind-x.css" };

describe("a page caught mid-deploy", () => {
  it("reloads once for a missing build file, never in a loop", () => {
    const page = run();
    page.fail(css);
    page.fail({ tagName: "SCRIPT", src: "https://elsewheremusic.com/assets/entry-x.js" });
    expect(page.reloads()).toBe(1);
  });

  it("ignores images, other hosts' files and anything after the page has loaded", () => {
    const page = run();
    page.fail({ tagName: "IMG", src: "https://elsewheremusic.com/assets/a.webp" });
    page.fail({ tagName: "SCRIPT", src: "https://example.com/widget.js" });
    expect(page.reloads()).toBe(0);
    const later = run("complete");
    later.fail(css);
    expect(later.reloads()).toBe(0);
  });
});
