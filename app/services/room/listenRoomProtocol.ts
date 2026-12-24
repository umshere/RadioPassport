import { isStationUuid } from "~/services/station/lookup.server";

export const ROOM_CODE_RE = /^[a-z0-9][a-z0-9-]{2,22}[a-z0-9]$/;
export const ROOM_TTL_MS = 12 * 60 * 60 * 1000;

const CODE_CHARSET = "abcdefghjkmnpqrstuvwxyz23456789";
const MAX_URL_LEN = 2048;

export type ListenRoomStation = {
  uuid: string;
  name: string;
  url: string;
  streamUrl?: string | null;
  favicon?: string;
  city?: string | null;
  state?: string | null;
  country: string;
  longitude?: number | null;
  language?: string | null;
  bitrate?: number;
  codec?: string | null;
  tags?: string | null;
};

export type ListenRoomSnapshot = {
  code: string;
  station: ListenRoomStation;
  listeners: number;
  updatedAt: number;
};

export type ClientRoomMessage =
  | { type: "ping" }
  | { type: "tune"; hostToken: string; station: ListenRoomStation };

export type ServerRoomMessage =
  | { type: "pong" }
  | { type: "state"; room: ListenRoomSnapshot }
  | { type: "error"; message: string };

export type ListenRoomBinding = {
  idFromName(name: string): unknown;
  get(id: unknown): {
    fetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response>;
  };
};

export function isValidRoomCode(code: unknown): code is string {
  return typeof code === "string" && ROOM_CODE_RE.test(code);
}

function randomChars(length: number): string {
  const bytes = new Uint8Array(length);
  crypto.getRandomValues(bytes);
  let out = "";
  for (let i = 0; i < length; i += 1) {
    const byte = bytes[i] ?? 0;
    out += CODE_CHARSET[byte % CODE_CHARSET.length] ?? "a";
  }
  return out;
}

const PLACE_SLUG_MAP: Record<string, string> = {
  "the russian federation": "russia",
  "russian federation": "russia",
  "the united states of america": "usa",
  "united states of america": "usa",
  "united states": "usa",
  "the united kingdom of great britain and northern ireland": "uk",
  "united kingdom": "uk",
  "the netherlands": "netherlands",
  "united arab emirates": "uae",
  "republic of korea": "korea",
  "south korea": "korea",
  "czech republic": "czechia",
  czechia: "czechia",
  "islamic republic of iran": "iran",
  "bolivarian republic of venezuela": "venezuela",
  "the philippines": "philippines",
};

export function generateRoomCode(placeHint?: string | null): string {
  const normalized = (typeof placeHint === "string" ? placeHint : "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/\s+/g, " ")
    .trim();

  const mapped = PLACE_SLUG_MAP[normalized];
  let slug = "";
  if (mapped) {
    slug = mapped;
  } else {
    const stripped = normalized.replace(/^the\s+/, "");
    const words = stripped.split(/[^a-z0-9]+/).filter(Boolean);
    const first = words[0] ?? "";
    const second = words[1] ?? "";
    if (first.length >= 3) {
      slug = first.length <= 10 ? first : first.slice(0, 10);
    } else if (first && second && first.length + second.length <= 10) {
      slug = `${first}${second}`;
    } else if (first) {
      slug = `${first}${second}`.slice(0, 10);
    }
  }

  if (slug.length > 0) {
    return `${slug}-${randomChars(4)}`;
  }
  return randomChars(8);
}

export function generateHostToken(): string {
  return randomChars(32);
}

function cleanString(value: unknown, maxLen: number): string | null {
  if (typeof value !== "string") return null;
  const trimmed = value.trim();
  if (!trimmed) return null;
  return trimmed.length > maxLen ? trimmed.slice(0, maxLen) : trimmed;
}

function cleanStreamUrl(value: unknown): string | null {
  const trimmed = cleanString(value, MAX_URL_LEN);
  if (!trimmed) return null;
  if (!/^https?:\/\//i.test(trimmed) && !/^\/\//.test(trimmed)) return null;
  return trimmed;
}

export function normalizeRoomStation(raw: unknown): ListenRoomStation | null {
  if (!raw || typeof raw !== "object") return null;
  const record = raw as Record<string, unknown>;
  const uuid = cleanString(record.uuid, 128);
  if (!uuid || !isStationUuid(uuid)) return null;

  const name = cleanString(record.name, 160);
  if (!name) return null;

  const rawUrl = cleanStreamUrl(record.url);
  const rawStreamUrl = cleanStreamUrl(record.streamUrl);
  const url = rawUrl ?? rawStreamUrl;
  if (!url) return null;

  const station: ListenRoomStation = {
    uuid,
    name,
    url,
    country: cleanString(record.country, 120) ?? "",
  };

  if (rawStreamUrl !== null) {
    station.streamUrl = rawStreamUrl;
  } else if (record.streamUrl === null) {
    station.streamUrl = null;
  }

  const favicon = cleanStreamUrl(record.favicon);
  if (favicon !== null) station.favicon = favicon;

  const city = cleanString(record.city, 120);
  if (city !== null) station.city = city;
  else if (record.city === null) station.city = null;

  const state = cleanString(record.state, 120);
  if (state !== null) station.state = state;
  else if (record.state === null) station.state = null;

  if (
    typeof record.longitude === "number" &&
    Number.isFinite(record.longitude) &&
    record.longitude >= -180 &&
    record.longitude <= 180
  ) {
    station.longitude = record.longitude;
  } else if (record.longitude === null) {
    station.longitude = null;
  }

  const language = cleanString(record.language, 160);
  if (language !== null) station.language = language;
  else if (record.language === null) station.language = null;

  if (
    typeof record.bitrate === "number" &&
    Number.isFinite(record.bitrate) &&
    record.bitrate >= 0 &&
    record.bitrate <= 10000
  ) {
    station.bitrate = Math.round(record.bitrate);
  }

  const codec = cleanString(record.codec, 32);
  if (codec !== null) station.codec = codec;
  else if (record.codec === null) station.codec = null;

  const tags = cleanString(record.tags, 320);
  if (tags !== null) station.tags = tags;
  else if (record.tags === null) station.tags = null;

  return station;
}

export function parseClientRoomMessage(raw: unknown): ClientRoomMessage | null {
  let value: unknown = raw;
  if (typeof raw === "string") {
    if (raw.length > 16_384) return null;
    try {
      value = JSON.parse(raw);
    } catch {
      return null;
    }
  }
  if (!value || typeof value !== "object") return null;
  const obj = value as Record<string, unknown>;
  if (obj.type === "ping") {
    return { type: "ping" };
  }
  if (obj.type === "tune") {
    const hostToken = cleanString(obj.hostToken, 128);
    const station = normalizeRoomStation(obj.station);
    if (!hostToken || !station) return null;
    return { type: "tune", hostToken, station };
  }
  return null;
}

export async function sha256Hex(value: string): Promise<string> {
  const encoded = new TextEncoder().encode(value);
  const digest = await crypto.subtle.digest("SHA-256", encoded);
  const bytes = new Uint8Array(digest);
  let hex = "";
  for (let i = 0; i < bytes.length; i += 1) {
    hex += (bytes[i] ?? 0).toString(16).padStart(2, "0");
  }
  return hex;
}

export function constantTimeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder();
  const bytesA = enc.encode(a);
  const bytesB = enc.encode(b);
  if (bytesA.length !== bytesB.length) return false;
  let diff = 0;
  for (let i = 0; i < bytesA.length; i += 1) {
    diff |= (bytesA[i] ?? 0) ^ (bytesB[i] ?? 0);
  }
  return diff === 0;
}

type DevRoomRecord = {
  code: string;
  hostTokenHash: string;
  station: ListenRoomStation;
  updatedAt: number;
  expiresAt: number;
};

const devRooms = new Map<string, DevRoomRecord>();

export async function devCreateRoom(
  code: string,
  station: ListenRoomStation,
): Promise<{ code: string; hostToken: string; room: ListenRoomSnapshot }> {
  const hostToken = generateHostToken();
  const now = Date.now();
  const record: DevRoomRecord = {
    code,
    hostTokenHash: await sha256Hex(hostToken),
    station,
    updatedAt: now,
    expiresAt: now + ROOM_TTL_MS,
  };
  devRooms.set(code, record);
  return {
    code,
    hostToken,
    room: {
      code,
      station,
      listeners: 1,
      updatedAt: now,
    },
  };
}

export function devGetRoom(code: string): ListenRoomSnapshot | null {
  const record = devRooms.get(code);
  if (!record) return null;
  if (record.expiresAt <= Date.now()) {
    devRooms.delete(code);
    return null;
  }
  return {
    code: record.code,
    station: record.station,
    listeners: 1,
    updatedAt: record.updatedAt,
  };
}

export async function devTuneRoom(
  code: string,
  hostToken: string,
  station: ListenRoomStation,
): Promise<{ status: 200; room: ListenRoomSnapshot } | { status: 403 | 404; error: string }> {
  const record = devRooms.get(code);
  if (!record || record.expiresAt <= Date.now()) {
    if (record) devRooms.delete(code);
    return { status: 404, error: "room_not_found" };
  }
  const tokenHash = await sha256Hex(hostToken);
  if (!constantTimeEqual(tokenHash, record.hostTokenHash)) {
    return { status: 403, error: "forbidden" };
  }
  const now = Date.now();
  record.station = station;
  record.updatedAt = now;
  record.expiresAt = now + ROOM_TTL_MS;
  return {
    status: 200,
    room: {
      code: record.code,
      station: record.station,
      listeners: 1,
      updatedAt: record.updatedAt,
    },
  };
}

export function devResetRooms(): void {
  devRooms.clear();
}

export function roomNamespaceFromContext(context: unknown): ListenRoomBinding | null {
  if (!context || typeof context !== "object") return null;
  const cf = (context as Record<string, unknown>).cloudflare;
  if (!cf || typeof cf !== "object") return null;
  const env = (cf as Record<string, unknown>).env;
  if (!env || typeof env !== "object") return null;
  const ns = (env as Record<string, unknown>).LISTEN_ROOMS;
  if (!ns || typeof ns !== "object") return null;
  const binding = ns as Record<string, unknown>;
  if (typeof binding.idFromName !== "function" || typeof binding.get !== "function") {
    return null;
  }
  return ns as ListenRoomBinding;
}
