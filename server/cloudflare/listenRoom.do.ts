import { DurableObject } from "cloudflare:workers";
import {
  ROOM_TTL_MS,
  constantTimeEqual,
  generateHostToken,
  isValidRoomCode,
  normalizeRoomStation,
  parseClientRoomMessage,
  sha256Hex,
  type ListenRoomSnapshot,
  type ListenRoomStation,
  type ServerRoomMessage,
} from "../../app/services/room/listenRoomProtocol";

type RoomRow = {
  id: number;
  code: string;
  host_token_hash: string;
  station_json: string;
  updated_at: number;
  expires_at: number;
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json",
      "Cache-Control": "no-store",
    },
  });
}

export class ListenRoomDO extends DurableObject<Record<string, unknown>> {
  constructor(ctx: DurableObjectState, env: Record<string, unknown>) {
    super(ctx, env);
    void this.ctx.blockConcurrencyWhile(async () => {
      this.ctx.storage.sql.exec(`
        CREATE TABLE IF NOT EXISTS room_state (
          id INTEGER PRIMARY KEY CHECK (id = 1),
          code TEXT NOT NULL,
          host_token_hash TEXT NOT NULL,
          station_json TEXT NOT NULL,
          updated_at INTEGER NOT NULL,
          expires_at INTEGER NOT NULL
        )
      `);
    });
  }

  private readRow(): RoomRow | null {
    const rows = this.ctx.storage.sql
      .exec<RoomRow>(
        "SELECT id, code, host_token_hash, station_json, updated_at, expires_at FROM room_state WHERE id = 1",
      )
      .toArray();
    return rows[0] ?? null;
  }

  private readActiveRow(now = Date.now()): RoomRow | null {
    const row = this.readRow();
    if (!row || row.expires_at <= now) return null;
    return row;
  }

  private snapshotFromRow(row: RoomRow, listeners?: number): ListenRoomSnapshot | null {
    let parsed: unknown;
    try {
      parsed = JSON.parse(row.station_json);
    } catch {
      return null;
    }
    const station = normalizeRoomStation(parsed);
    if (!station) return null;
    return {
      code: row.code,
      station,
      listeners: listeners ?? this.ctx.getWebSockets().length,
      updatedAt: row.updated_at,
    };
  }

  private broadcast(message: ServerRoomMessage, exclude?: WebSocket): void {
    const payload = JSON.stringify(message);
    for (const ws of this.ctx.getWebSockets()) {
      if (ws === exclude) continue;
      try {
        ws.send(payload);
      } catch {
        // Ignore sockets already closing or disconnected.
      }
    }
  }

  private broadcastState(row: RoomRow, exclude?: WebSocket): void {
    const sockets = exclude
      ? this.ctx.getWebSockets().filter((ws) => ws !== exclude)
      : this.ctx.getWebSockets();
    const room = this.snapshotFromRow(row, sockets.length);
    if (!room) return;
    this.broadcast({ type: "state", room }, exclude);
  }

  private async persistTune(
    row: RoomRow,
    hostToken: string,
    station: ListenRoomStation,
  ): Promise<{ ok: true; room: ListenRoomSnapshot } | { ok: false; status: 403; error: string }> {
    const tokenHash = await sha256Hex(hostToken);
    if (!constantTimeEqual(tokenHash, row.host_token_hash)) {
      return { ok: false, status: 403, error: "forbidden" };
    }
    const now = Date.now();
    const expiresAt = now + ROOM_TTL_MS;
    const stationJson = JSON.stringify(station);
    this.ctx.storage.sql.exec(
      "UPDATE room_state SET station_json = ?, updated_at = ?, expires_at = ? WHERE id = 1",
      stationJson,
      now,
      expiresAt,
    );
    await this.ctx.storage.setAlarm(expiresAt);
    const updatedRow: RoomRow = {
      ...row,
      station_json: stationJson,
      updated_at: now,
      expires_at: expiresAt,
    };
    const room = this.snapshotFromRow(updatedRow);
    if (!room) {
      return { ok: false, status: 403, error: "invalid_station" };
    }
    this.broadcast({ type: "state", room });
    return { ok: true, room };
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    const path = url.pathname;

    if (request.method === "POST" && path === "/init") {
      let body: unknown;
      try {
        body = await request.json();
      } catch {
        return jsonResponse({ error: "invalid_json" }, 400);
      }
      const record = body && typeof body === "object" ? (body as Record<string, unknown>) : null;
      const code = record?.code;
      const station = normalizeRoomStation(record?.station);
      if (!isValidRoomCode(code) || !station) {
        return jsonResponse({ error: "invalid_room_payload" }, 400);
      }
      const existing = this.readActiveRow();
      if (existing) {
        return jsonResponse({ error: "room_exists" }, 409);
      }
      const hostToken = generateHostToken();
      const hostTokenHash = await sha256Hex(hostToken);
      const now = Date.now();
      const expiresAt = now + ROOM_TTL_MS;
      const stationJson = JSON.stringify(station);
      this.ctx.storage.sql.exec(
        "INSERT OR REPLACE INTO room_state (id, code, host_token_hash, station_json, updated_at, expires_at) VALUES (1, ?, ?, ?, ?, ?)",
        code,
        hostTokenHash,
        stationJson,
        now,
        expiresAt,
      );
      await this.ctx.storage.setAlarm(expiresAt);
      const room: ListenRoomSnapshot = {
        code,
        station,
        listeners: this.ctx.getWebSockets().length,
        updatedAt: now,
      };
      return jsonResponse({ code, hostToken, room }, 200);
    }

    if (request.method === "GET" && path === "/state") {
      const row = this.readActiveRow();
      if (!row) return jsonResponse({ error: "room_not_found" }, 404);
      const room = this.snapshotFromRow(row);
      if (!room) return jsonResponse({ error: "room_not_found" }, 404);
      return jsonResponse({ room }, 200);
    }

    if (request.method === "POST" && path === "/tune") {
      const row = this.readActiveRow();
      if (!row) return jsonResponse({ error: "room_not_found" }, 404);
      let body: unknown;
      try {
        body = await request.json();
      } catch {
        return jsonResponse({ error: "invalid_json" }, 400);
      }
      const record = body && typeof body === "object" ? (body as Record<string, unknown>) : null;
      const hostToken = typeof record?.hostToken === "string" ? record.hostToken.trim() : "";
      const station = normalizeRoomStation(record?.station);
      if (!hostToken || !station) {
        return jsonResponse({ error: "invalid_tune_payload" }, 400);
      }
      const result = await this.persistTune(row, hostToken, station);
      if (!result.ok) {
        return jsonResponse({ error: result.error }, result.status);
      }
      return jsonResponse({ room: result.room }, 200);
    }

    if (
      request.method === "GET" &&
      path === "/ws" &&
      request.headers.get("Upgrade")?.toLowerCase() === "websocket"
    ) {
      const row = this.readActiveRow();
      if (!row) return jsonResponse({ error: "room_not_found" }, 404);
      const pair = new WebSocketPair();
      const client = pair[0];
      const server = pair[1];
      this.ctx.acceptWebSocket(server);
      this.broadcastState(row);
      return new Response(null, { status: 101, webSocket: client });
    }

    return jsonResponse({ error: "not_found" }, 404);
  }

  async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    if (typeof message !== "string") {
      ws.send(JSON.stringify({ type: "error", message: "unsupported_message" } satisfies ServerRoomMessage));
      return;
    }
    const parsed = parseClientRoomMessage(message);
    if (!parsed) {
      ws.send(JSON.stringify({ type: "error", message: "invalid_message" } satisfies ServerRoomMessage));
      return;
    }
    if (parsed.type === "ping") {
      ws.send(JSON.stringify({ type: "pong" } satisfies ServerRoomMessage));
      return;
    }
    const row = this.readActiveRow();
    if (!row) {
      ws.send(JSON.stringify({ type: "error", message: "room_not_found" } satisfies ServerRoomMessage));
      return;
    }
    const result = await this.persistTune(row, parsed.hostToken, parsed.station);
    if (!result.ok) {
      ws.send(JSON.stringify({ type: "error", message: result.error } satisfies ServerRoomMessage));
    }
  }

  webSocketClose(ws: WebSocket): void {
    const row = this.readActiveRow();
    if (row) {
      this.broadcastState(row, ws);
    }
  }

  webSocketError(ws: WebSocket): void {
    const row = this.readActiveRow();
    if (row) {
      this.broadcastState(row, ws);
    }
  }

  async alarm(): Promise<void> {
    if (this.ctx.getWebSockets().length > 0) return;
    const row = this.readRow();
    if (!row) return;
    if (row.expires_at <= Date.now()) {
      this.ctx.storage.sql.exec("DELETE FROM room_state WHERE id = 1");
    } else {
      await this.ctx.storage.setAlarm(row.expires_at);
    }
  }
}
