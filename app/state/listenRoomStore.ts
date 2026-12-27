import { create } from "~/utils/zustand-lite";
import { logUsage, type UsageEvent } from "~/utils/usage";
import type { Station } from "~/types/radio";
import type {
  ListenRoomSnapshot,
  ListenRoomStation,
  ServerRoomMessage,
} from "~/services/room/listenRoomProtocol";

export type ListenRoomRole = "host" | "guest" | null;
export type ListenRoomStatus = "idle" | "connecting" | "live" | "ended";

type ListenRoomState = {
  code: string | null;
  role: ListenRoomRole;
  hostToken: string | null;
  listeners: number;
  station: ListenRoomStation | null;
  status: ListenRoomStatus;
  error: string | null;
  startHostRoom: (
    station: Station | ListenRoomStation | { uuid: string; url?: string | null; streamUrl?: string | null },
  ) => Promise<{ code: string; url: string } | null>;
  joinRoom: (code: string) => Promise<ListenRoomSnapshot | null>;
  syncHostStation: (station: Station | ListenRoomStation) => Promise<void>;
  leaveRoom: () => void;
};

const PING_INTERVAL_MS = 30_000;
const POLL_INTERVAL_MS = 8_000;
const MAX_WS_RETRIES = 3;

let sessionGen = 0;
let clientId: string | undefined;
let latestRevision = 0;
let activeSocket: WebSocket | null = null;
let pingTimer: ReturnType<typeof setInterval> | null = null;
let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
let pollTimer: ReturnType<typeof setInterval> | null = null;

function clearTimers() {
  if (pingTimer !== null) {
    clearInterval(pingTimer);
    pingTimer = null;
  }
  if (reconnectTimer !== null) {
    clearTimeout(reconnectTimer);
    reconnectTimer = null;
  }
  if (pollTimer !== null) {
    clearInterval(pollTimer);
    pollTimer = null;
  }
}

function closeSocket() {
  if (!activeSocket) return;
  const ws = activeSocket;
  activeSocket = null;
  ws.onopen = null;
  ws.onmessage = null;
  ws.onclose = null;
  ws.onerror = null;
  try {
    ws.close();
  } catch {
    // Ignore close errors on already-closed sockets.
  }
}

function toRoomStation(station: Station | ListenRoomStation): ListenRoomStation {
  return {
    uuid: station.uuid,
    name: station.name,
    url: station.url || station.streamUrl || "",
    streamUrl: station.streamUrl ?? null,
    favicon: station.favicon || undefined,
    city: station.city ?? null,
    state: station.state ?? null,
    country: station.country,
    countryCode: station.countryCode ?? null,
    latitude: station.latitude ?? null,
    hls: station.hls,
    longitude: station.longitude ?? null,
    language: station.language ?? null,
    bitrate: station.bitrate,
    codec: station.codec ?? null,
    tags: station.tags ?? null,
  };
}

function roomWsUrl(code: string): string | null {
  if (typeof window === "undefined") return null;
  const proto = window.location.protocol === "https:" ? "wss:" : "ws:";
  const url = new URL(`${proto}//${window.location.host}/api/listen-room/${encodeURIComponent(code)}/ws`);
  // Per visit, never persisted. Older browsers still work without an ID.
  clientId ??= window.crypto?.randomUUID?.();
  if (clientId) url.searchParams.set("clientId", clientId);
  return url.href;
}

export const useListenRoomStore = create<ListenRoomState>((set, get) => {
  const applySnapshot = (room: ListenRoomSnapshot) => {
    if (room.code !== get().code || room.updatedAt < latestRevision) return;
    // Joins and exits change the headcount without changing the station.
    const station = room.updatedAt > latestRevision ? room.station : get().station;
    latestRevision = room.updatedAt;
    set({ station, listeners: room.listeners, status: "live", error: null });
  };

  const startPolling = (code: string, gen: number) => {
    if (pollTimer !== null || gen !== sessionGen) return;
    pollTimer = setInterval(() => {
      if (gen !== sessionGen) {
        clearTimers();
        return;
      }
      void fetch(`/api/listen-room/${encodeURIComponent(code)}`)
        .then(async (response) => {
          if (gen !== sessionGen) return;
          if (response.status === 404) {
            clearTimers();
            closeSocket();
            set({ status: "ended", error: "This room has closed." });
            return;
          }
          if (!response.ok) return;
          const payload = (await response.json()) as { room?: ListenRoomSnapshot };
          if (gen !== sessionGen || !payload.room) return;
          applySnapshot(payload.room);
        })
        .catch(() => {
          // Keep polling quietly on transient network hiccups.
        });
    }, POLL_INTERVAL_MS);
  };

  const connectSocket = (code: string, gen: number, allowReconnect: boolean, attempt = 0) => {
    if (typeof window === "undefined" || typeof WebSocket === "undefined") {
      if (allowReconnect) startPolling(code, gen);
      return;
    }
    const wsUrl = roomWsUrl(code);
    if (!wsUrl) return;

    closeSocket();
    let ws: WebSocket;
    try {
      ws = new WebSocket(wsUrl);
    } catch {
      if (allowReconnect) startPolling(code, gen);
      return;
    }
    activeSocket = ws;

    let opened = false;

    ws.onopen = () => {
      if (gen !== sessionGen || activeSocket !== ws) return;
      opened = true;
      attempt = 0;
      if (pollTimer !== null) {
        clearInterval(pollTimer);
        pollTimer = null;
      }
      set({ status: "live", error: null });
      if (pingTimer !== null) clearInterval(pingTimer);
      pingTimer = setInterval(() => {
        if (activeSocket?.readyState === WebSocket.OPEN) {
          try {
            activeSocket.send(JSON.stringify({ type: "ping" }));
          } catch {
            // Socket close handler will manage recovery.
          }
        }
      }, PING_INTERVAL_MS);
    };

    ws.onmessage = (event) => {
      if (gen !== sessionGen || activeSocket !== ws || typeof event.data !== "string") return;
      let parsed: ServerRoomMessage | null = null;
      try {
        parsed = JSON.parse(event.data) as ServerRoomMessage;
      } catch {
        return;
      }
      if (!parsed || typeof parsed !== "object") return;
      if (parsed.type === "state" && parsed.room) {
        applySnapshot(parsed.room);
      }
    };

    ws.onclose = (event) => {
      if (gen !== sessionGen || activeSocket !== ws) return;
      if (pingTimer !== null) {
        clearInterval(pingTimer);
        pingTimer = null;
      }
      activeSocket = null;
      if (event.code === 4001) {
        set({ status: "ended", error: "This room has closed." });
        return;
      }

      if (!allowReconnect) {
        return;
      }
      const nextAttempt = opened ? 1 : attempt + 1;
      if (nextAttempt <= MAX_WS_RETRIES) {
        const delayMs = 1000 * Math.pow(2, nextAttempt - 1);
        reconnectTimer = setTimeout(() => {
          reconnectTimer = null;
          if (gen === sessionGen) {
            connectSocket(code, gen, true, nextAttempt);
          }
        }, delayMs);
      } else {
        startPolling(code, gen);
      }
    };

    ws.onerror = () => {
      // onclose handles reconnect / HTTP poll fallback.
    };
  };

  return {
    code: null,
    role: null,
    hostToken: null,
    listeners: 0,
    station: null,
    status: "idle",
    error: null,

    async startHostRoom(station) {
      sessionGen += 1;
      clientId = undefined;
      const gen = sessionGen;
      clearTimers();
      closeSocket();

      const hasStreamUrl = Boolean(station.url || station.streamUrl);
      const payloadStation = hasStreamUrl
        ? toRoomStation(station as Station | ListenRoomStation)
        : null;
      set({
        code: null,
        role: "host",
        hostToken: null,
        listeners: 0,
        station: payloadStation,
        status: "connecting",
        error: null,
      });

      try {
        const response = await fetch("/api/listen-room", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payloadStation ? { station: payloadStation } : { uuid: station.uuid }),
        });
        if (gen !== sessionGen) return null;
        if (!response.ok) {
          set({ status: "ended", error: "Could not open room." });
          return null;
        }
        const data = (await response.json()) as {
          code: string;
          hostToken: string;
          room: ListenRoomSnapshot;
        };
        if (gen !== sessionGen) return null;

        latestRevision = data.room.updatedAt;
        set({
          code: data.code,
          role: "host",
          hostToken: data.hostToken,
          listeners: data.room.listeners,
          station: data.room.station,
          status: "connecting",
          error: null,
        });
        logUsage("room_create" as UsageEvent);
        connectSocket(data.code, gen, false);

        const origin = typeof window !== "undefined" ? window.location.origin : "";
        return { code: data.code, url: `${origin}/r/${encodeURIComponent(data.code)}` };
      } catch {
        if (gen === sessionGen) {
          set({ status: "ended", error: "Could not open room." });
        }
        return null;
      }
    },

    async joinRoom(code) {
      const normalizedCode = code.trim().toLowerCase();
      sessionGen += 1;
      clientId = undefined;
      const gen = sessionGen;
      clearTimers();
      closeSocket();

      set({
        code: normalizedCode,
        role: "guest",
        hostToken: null,
        listeners: 0,
        station: null,
        status: "connecting",
        error: null,
      });

      try {
        const response = await fetch(`/api/listen-room/${encodeURIComponent(normalizedCode)}`);
        if (gen !== sessionGen) return null;
        if (!response.ok) {
          set({ status: "ended", error: "This room has closed." });
          return null;
        }
        const data = (await response.json()) as { room?: ListenRoomSnapshot };
        if (gen !== sessionGen) return null;
        if (!data.room) {
          set({ status: "ended", error: "This room has closed." });
          return null;
        }
        latestRevision = data.room.updatedAt;
        set({
          code: data.room.code,
          role: "guest",
          hostToken: null,
          listeners: data.room.listeners,
          station: data.room.station,
          status: "connecting",
          error: null,
        });
        logUsage("room_join" as UsageEvent);
        connectSocket(data.room.code, gen, true);
        return data.room;
      } catch {
        if (gen === sessionGen) {
          set({ status: "ended", error: "This room has closed." });
        }
        return null;
      }
    },

    async syncHostStation(station) {
      const current = get();
      if (current.role !== "host" || !current.code || !current.hostToken) return;
      if (station.uuid === current.station?.uuid) return;

      const gen = sessionGen;
      const code = current.code;
      const hostToken = current.hostToken;
      const payloadStation = toRoomStation(station);
      set({ station: payloadStation });

      if (activeSocket && activeSocket.readyState === WebSocket.OPEN) {
        try {
          activeSocket.send(
            JSON.stringify({
              type: "tune",
              hostToken,
              station: payloadStation,
            }),
          );
          return;
        } catch {
          // Fall through to HTTP POST below.
        }
      }

      try {
        const response = await fetch(`/api/listen-room/${encodeURIComponent(code)}`, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ hostToken, station: payloadStation }),
        });
        if (gen !== sessionGen || !response.ok) return;
        const data = (await response.json()) as { room?: ListenRoomSnapshot };
        if (gen !== sessionGen || !data.room) return;
        applySnapshot(data.room);
      } catch {
        // Host audio continues uninterrupted even if room sync fails.
      }
    },

    leaveRoom() {
      sessionGen += 1;
      clientId = undefined;
      clearTimers();
      closeSocket();
      set({
        code: null,
        role: null,
        hostToken: null,
        listeners: 0,
        station: null,
        status: "idle",
        error: null,
      });
    },
  };
});
