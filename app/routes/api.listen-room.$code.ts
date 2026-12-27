import { json, type ActionFunctionArgs, type LoaderFunctionArgs } from "@remix-run/node";
import {
  devGetRoom,
  devTuneRoom,
  isValidRoomCode,
  normalizeRoomStation,
  readRoomJson,
  roomNamespaceFromContext,
  type ListenRoomSnapshot,
} from "~/services/room/listenRoomProtocol";

const NO_STORE = { "Cache-Control": "no-store" };

export async function loader({ params, context }: LoaderFunctionArgs) {
  const code = (params.code ?? "").trim().toLowerCase();
  if (!isValidRoomCode(code)) {
    return json({ error: "room_not_found" }, { status: 404, headers: NO_STORE });
  }

  const ns = roomNamespaceFromContext(context);
  if (ns) {
    const stub = ns.get(ns.idFromName(code));
    const doResponse = await stub.fetch("https://do/state", { method: "GET" });
    if (doResponse.status === 404) {
      return json({ error: "room_not_found" }, { status: 404, headers: NO_STORE });
    }
    if (!doResponse.ok) {
      return json({ error: "room_lookup_failed" }, { status: doResponse.status, headers: NO_STORE });
    }
    const payload = (await doResponse.json()) as { room: ListenRoomSnapshot };
    return json({ room: payload.room }, { status: 200, headers: NO_STORE });
  }

  const room = devGetRoom(code);
  if (!room) {
    return json({ error: "room_not_found" }, { status: 404, headers: NO_STORE });
  }
  return json({ room }, { status: 200, headers: NO_STORE });
}

export async function action({ request, params, context }: ActionFunctionArgs) {
  if (request.method !== "POST") {
    return json({ error: "method_not_allowed" }, { status: 405, headers: NO_STORE });
  }

  const code = (params.code ?? "").trim().toLowerCase();
  if (!isValidRoomCode(code)) {
    return json({ error: "room_not_found" }, { status: 404, headers: NO_STORE });
  }

  const input = await readRoomJson(request);
  if (!input.ok) {
    return json({ error: input.error }, { status: input.status, headers: NO_STORE });
  }
  const { body } = input;
  const record = body && typeof body === "object" ? (body as Record<string, unknown>) : null;
  const hostToken = typeof record?.hostToken === "string" ? record.hostToken.trim() : "";
  const station = normalizeRoomStation(record?.station);
  if (!hostToken || !station) {
    return json({ error: "invalid_tune_payload" }, { status: 400, headers: NO_STORE });
  }

  const ns = roomNamespaceFromContext(context);
  if (ns) {
    const stub = ns.get(ns.idFromName(code));
    const doResponse = await stub.fetch("https://do/tune", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ hostToken, station }),
    });
    const payload = (await doResponse.json().catch(() => ({ error: "room_tune_failed" }))) as {
      room?: ListenRoomSnapshot;
      error?: string;
    };
    if (!doResponse.ok) {
      return json({ error: payload.error ?? "room_tune_failed" }, { status: doResponse.status, headers: NO_STORE });
    }
    return json({ room: payload.room }, { status: 200, headers: NO_STORE });
  }

  const result = await devTuneRoom(code, hostToken, station);
  if (result.status !== 200) {
    return json({ error: result.error }, { status: result.status, headers: NO_STORE });
  }
  return json({ room: result.room }, { status: 200, headers: NO_STORE });
}
