import { afterEach, describe, expect, it, vi } from "vitest";
import { action, loader } from "~/routes/admin";

const call = (url: string, headers: Record<string, string> = {}) =>
  loader({ request: new Request(url, { headers }), params: {}, context: {} } as never);

describe("/admin access", () => {
  afterEach(() => {
    vi.unstubAllEnvs();
  });

  it("is a 404 on the live host with no key set", async () => {
    vi.stubEnv("VERCEL", "1");
    vi.stubEnv("ADMIN_KEY", "");
    await expect(call("https://elsewheremusic.com/admin")).rejects.toMatchObject({ status: 404 });
  });

  it("asks for the code, and shows nothing else, without the cookie", async () => {
    vi.stubEnv("VERCEL", "1");
    vi.stubEnv("ADMIN_KEY", "sesame-sesame");
    for (const [url, headers] of [
      ["https://elsewheremusic.com/admin", {}],
      ["https://elsewheremusic.com/admin?key=nope", {}],
      ["https://elsewheremusic.com/admin", { cookie: "ew_admin=forged" }],
    ] as const) {
      const res = (await call(url, headers)) as Response;
      expect(await res.json()).toEqual({ locked: true });
    }
  });

  it("takes the typed code, sets the cookie, and blocks after six wrong tries", async () => {
    vi.stubEnv("VERCEL", "1");
    vi.stubEnv("ADMIN_KEY", "sesame-sesame");
    const post = (code: string, ip: string) => {
      const body = new URLSearchParams({ intent: "unlock", code });
      return action({
        request: new Request("https://elsewheremusic.com/admin", {
          method: "POST",
          body,
          headers: { "x-forwarded-for": ip },
        }),
        params: {},
        context: {},
      } as never) as Promise<Response>;
    };
    const ok = await post("sesame-sesame", "9.9.9.9");
    expect(ok.status).toBe(302);
    expect(ok.headers.get("set-cookie")).toMatch(/HttpOnly/);
    for (let i = 0; i < 6; i++) expect((await post("wrong", "8.8.8.8")).status).toBe(401);
    expect((await post("sesame-sesame", "8.8.8.8")).status).toBe(429);
    expect((await post("sesame-sesame", "7.7.7.7")).status).toBe(302);
  });

  it("trades the right key for a scoped httpOnly cookie, then lets that cookie in", async () => {
    vi.stubEnv("VERCEL", "1");
    vi.stubEnv("ADMIN_KEY", "sesame-sesame");
    const res = (await call("https://elsewheremusic.com/admin?key=sesame-sesame")) as Response;
    expect(res.status).toBe(302);
    expect(res.headers.get("location")).toBe("/admin");
    const set = res.headers.get("set-cookie") ?? "";
    expect(set).toMatch(/HttpOnly/);
    expect(set).toMatch(/Path=\/admin/);
    expect(set).not.toContain("sesame-sesame");
    const cookie = set.split(";")[0]!;
    const page = (await call("https://elsewheremusic.com/admin", { cookie })) as Response;
    expect(page.status).toBe(200);
  });
});

describe("/admin numbers", () => {
  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  /** A fake counter store: `counts(i)` is the visits on the i-th day asked for, oldest first. */
  const withStore = (counts: (i: number) => number) => {
    vi.stubEnv("KV_REST_API_URL", "https://store.test");
    vi.stubEnv("KV_REST_API_TOKEN", "t");
    vi.stubGlobal("fetch", async (_url: string, init: RequestInit) => {
      const commands = JSON.parse(String(init.body)) as unknown[][];
      return Response.json(
        commands.map((c, i) => ({ result: c[0] === "HGETALL" && counts(i) ? ["visit", String(counts(i))] : null }))
      );
    });
  };
  const read = async (query: string) => (await (await call(`http://localhost/admin${query}`)).json()) as {
    tab: string;
    storeError: boolean;
    counters: Array<{ counts: Record<string, number> }>;
    previous: Array<{ counts: Record<string, number> }> | null;
  };
  const visits = (days: Array<{ counts: Record<string, number> }>) =>
    days.reduce((n, d) => n + (d.counts.visit ?? 0), 0);

  it("splits the range from the period before it", async () => {
    withStore((i) => (i < 7 ? 1 : 3));
    const data = await read("?days=7&tab=visitors");
    expect(data.tab).toBe("visitors");
    expect(data.counters).toHaveLength(7);
    expect(visits(data.counters)).toBe(21);
    expect(visits(data.previous!)).toBe(7);
  });

  it("does not compare with a period counting only partly covered", async () => {
    withStore((i) => (i < 5 ? 0 : 3));
    expect((await read("?days=7")).previous).toBeNull();
  });

  it("falls back to the overview, and says so when the store fails", async () => {
    withStore(() => 1);
    vi.stubGlobal("fetch", async () => new Response("no", { status: 500 }));
    const data = await read("?tab=nonsense");
    expect(data.tab).toBe("overview");
    expect(data.storeError).toBe(true);
    expect(data.counters).toEqual([]);
  });
});
