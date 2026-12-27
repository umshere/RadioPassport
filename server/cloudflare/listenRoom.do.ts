import { DurableObject } from "cloudflare:workers";
import {
  ROOM_TTL_MS,
  constantTimeEqual,
  generateHostToken,
  isValidRoomCode,
  normalizeRoomStation,
  parseClientRoomMessage,
  readRoomJson,
  roomClientId,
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
    // The exact wire heartbeat can be answered without waking a hibernating room.
    this.ctx.setWebSocketAutoResponse(
      new WebSocketRequestResponsePair('{"type":"ping"}', '{"type":"pong"}'),
    );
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
      // Reclaim expired rows left by older alarms when a dormant room next wakes.
      this.readActiveRow();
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
    if (!row || row.expires_at > now) return row;
    // A room code may be reused before a delayed alarm runs. Old sockets must
    // never receive the next room's station or keep this row alive.
    this.ctx.storage.sql.exec("DELETE FROM room_state WHERE id = 1");
    for (const ws of this.ctx.getWebSockets()) {
      try {
        ws.close(4001, "room_expired");
      } catch {
        // Already disconnected.
      }
    }
    return null;
  }

  private openSockets(exclude?: WebSocket): WebSocket[] {
    return this.ctx.getWebSockets().filter((ws) => ws !== exclude && ws.readyState === WebSocket.OPEN);
  }

  private listenerCount(sockets: WebSocket[]): number {
    // Tags survive hibernation. Untagged legacy clients count per socket.
    return new Set(sockets.map((ws) => this.ctx.getTags(ws)[0] ?? ws)).size;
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
      listeners: listeners ?? this.listenerCount(this.openSockets()),
      updatedAt: row.updated_at,
    };
  }

  private broadcastState(row: RoomRow, exclude?: WebSocket): void {
    const sockets = this.openSockets(exclude);
    const room = this.snapshotFromRow(row, this.listenerCount(sockets));
    if (!room) return;
    this.sendState(sockets, room);
  }

  private sendState(sockets: WebSocket[], room: ListenRoomSnapshot): void {
    const payload = JSON.stringify({ type: "state", room } satisfies ServerRoomMessage);
    for (const ws of sockets) {
      try {
        ws.send(payload);
      } catch {
        // Ignore sockets already closing or disconnected.
      }
    }
  }

  private async persistTune(
    hostToken: string,
    station: ListenRoomStation,
  ): Promise<{ ok: true; room: ListenRoomSnapshot } | { ok: false; status: 403 | 404; error: string }> {
    const tokenHash = await sha256Hex(hostToken);
    // Read after hashing: the room may have expired, been recreated or tuned
    // while the digest was pending. No yield between validation and SQL update.
    const now = Date.now();
    const row = this.readActiveRow(now);
    if (!row) return { ok: false, status: 404, error: "room_not_found" };
    if (!constantTimeEqual(tokenHash, row.host_token_hash)) {
      return { ok: false, status: 403, error: "forbidden" };
    }
    const updatedAt = Math.max(now, row.updated_at + 1);
    const expiresAt = now + ROOM_TTL_MS;
    const stationJson = JSON.stringify(station);
    this.ctx.storage.sql.exec(
      "UPDATE room_state SET station_json = ?, updated_at = ?, expires_at = ? WHERE id = 1",
      stationJson,
      updatedAt,
      expiresAt,
    );
    await this.ctx.storage.setAlarm(expiresAt);
    const sockets = this.openSockets();
    const room = { code: row.code, station, updatedAt, listeners: this.listenerCount(sockets) };
    this.sendState(sockets, room);
    return { ok: true, room };
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    const path = url.pathname;

    if (request.method === "POST" && path === "/init") {
      const input = await readRoomJson(request);
      if (!input.ok) return jsonResponse({ error: input.error }, input.status);
      const { body } = input;
      const record = body && typeof body === "object" ? (body as Record<string, unknown>) : null;
      const code = record?.code;
      const station = normalizeRoomStation(record?.station);
      if (!isValidRoomCode(code) || !station) {
        return jsonResponse({ error: "invalid_room_payload" }, 400);
      }
      const hostToken = generateHostToken();
      const hostTokenHash = await sha256Hex(hostToken);
      return this.ctx.blockConcurrencyWhile(async () => {
        const now = Date.now();
        if (this.readActiveRow(now)) return jsonResponse({ error: "room_exists" }, 409);
        const expiresAt = now + ROOM_TTL_MS;
        this.ctx.storage.sql.exec(
          "INSERT INTO room_state (id, code, host_token_hash, station_json, updated_at, expires_at) VALUES (1, ?, ?, ?, ?, ?)",
          code,
          hostTokenHash,
          JSON.stringify(station),
          now,
          expiresAt,
        );
        await this.ctx.storage.setAlarm(expiresAt);
        const room: ListenRoomSnapshot = { code, station, listeners: 0, updatedAt: now };
        return jsonResponse({ code, hostToken, room });
      });
    }

    if (request.method === "GET" && path === "/state") {
      const row = this.readActiveRow();
      if (!row) return jsonResponse({ error: "room_not_found" }, 404);
      const room = this.snapshotFromRow(row);
      if (!room) return jsonResponse({ error: "room_not_found" }, 404);
      return jsonResponse({ room }, 200);
    }

    if (request.method === "POST" && path === "/tune") {
      const input = await readRoomJson(request);
      if (!input.ok) return jsonResponse({ error: input.error }, input.status);
      const { body } = input;
      const record = body && typeof body === "object" ? (body as Record<string, unknown>) : null;
      const hostToken = typeof record?.hostToken === "string" ? record.hostToken.trim() : "";
      const station = normalizeRoomStation(record?.station);
      if (!hostToken || !station) {
        return jsonResponse({ error: "invalid_tune_payload" }, 400);
      }
      const result = await this.persistTune(hostToken, station);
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
      const clientId = roomClientId(url);
      this.ctx.acceptWebSocket(server, clientId ? [clientId] : []);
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
    const result = await this.persistTune(parsed.hostToken, parsed.station);
    if (!result.ok && ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify({ type: "error", message: result.error } satisfies ServerRoomMessage));
    }
  }

  webSocketClose(ws: WebSocket): void {
    if (ws.readyState === WebSocket.CLOSING) ws.close();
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
    const row = this.readActiveRow();
    // A tune may have extended the lifetime while the old alarm was pending.
    if (row) await this.ctx.storage.setAlarm(row.expires_at);
  }
}
