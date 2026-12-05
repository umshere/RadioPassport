/* Elsewhere service worker: serves a calm offline page for failed document
   navigations. Never intercepts or caches audio streams, media segments, or APIs. */

const CACHE_NAME = "elsewhere-offline-v1";
const OFFLINE_URL = "/offline.html";
const PRECACHE_URLS = [OFFLINE_URL];
const STREAM_EXT_RE = /\.(?:mp3|aac|aacp|ogg|oga|opus|m3u8|m3u|pls|ts|m4a|flac|wav)(?:$|\?)/i;

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches
      .open(CACHE_NAME)
      .then((cache) => cache.addAll(PRECACHE_URLS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key.startsWith("elsewhere-offline-") && key !== CACHE_NAME)
            .map((key) => caches.delete(key))
        )
      )
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (event) => {
  const { request } = event;

  // Never intercept non-GET, audio/video streams, or Range requests.
  if (request.method !== "GET") return;
  if (request.destination === "audio" || request.destination === "video") return;
  if (request.headers && request.headers.has("range")) return;

  // Only handle same-origin page navigations.
  if (request.mode !== "navigate") return;

  let url;
  try {
    url = new URL(request.url);
  } catch {
    return;
  }

  if (url.origin !== self.location.origin) return;
  if (url.pathname.startsWith("/api/")) return;
  if (STREAM_EXT_RE.test(url.pathname)) return;

  event.respondWith(
    fetch(request).catch(async () => {
      const cached = await caches.match(OFFLINE_URL, { cacheName: CACHE_NAME });
      return (
        cached ||
        new Response("You’re offline.", {
          status: 503,
          headers: { "Content-Type": "text/plain; charset=utf-8" },
        })
      );
    })
  );
});
