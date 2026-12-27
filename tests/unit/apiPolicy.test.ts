import { describe, expect, it } from "vitest";
import { apiPolicyResponse, isPublicOembed } from "~/server/http/apiPolicy";

const base = "https://elsewheremusic.com";

describe("Worker API policy", () => {
  it("scopes public CORS to the two oEmbed paths", () => {
    expect(isPublicOembed("/api/oembed")).toBe(true);
    expect(isPublicOembed("/oembed")).toBe(true);
    expect(isPublicOembed("/api/now-playing")).toBe(false);
  });

  it("allows same-origin web and native room handshakes while rejecting cross-origin ones", () => {
    const url = `${base}/api/listen-room/example/ws`;
    expect(apiPolicyResponse(new Request(url, { headers: { Origin: base } }))).toBeNull();
    expect(apiPolicyResponse(new Request(url))).toBeNull();
    expect(apiPolicyResponse(new Request(url, { headers: { Origin: "https://other.example" } }))?.status).toBe(403);
    expect(apiPolicyResponse(new Request(url, { headers: { "Sec-Fetch-Site": "cross-site" } }))?.status).toBe(403);
  });

  it("bounds bursts of room creation per Cloudflare client", () => {
    const url = `${base}/api/listen-room`;
    const request = new Request(url, { method: "POST", headers: { "CF-Connecting-IP": "192.0.2.1" } });
    for (let i = 0; i < 12; i += 1) {
      expect(apiPolicyResponse(request)).toBeNull();
    }
    const limited = apiPolicyResponse(request);
    expect(limited?.status).toBe(429);
    expect(Number(limited?.headers.get("retry-after"))).toBeGreaterThan(0);
    expect(apiPolicyResponse(new Request(url, {
      method: "POST", headers: { "CF-Connecting-IP": "192.0.2.2" },
    }))).toBeNull();
  });
});
