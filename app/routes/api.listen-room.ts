import { json, type ActionFunctionArgs } from "@remix-run/node";
import {
  devCreateRoom,
  generateRoomCode,
  normalizeRoomStation,
  readRoomJson,
  roomNamespaceFromContext,
  type ListenRoomSnapshot,
} from "~/services/room/listenRoomProtocol";
import { lookupStation } from "~/services/station/lookup.server";

const NO_STORE = { "Cache-Control": "no-store" };

export function loader() {
  return json({ error: "method_not_allowed" }, { status: 405, headers: NO_STORE });
}

export async function action({ request, context }: ActionFunctionArgs) {
  if (request.method !== "POST") {
    return json({ error: "method_not_allowed" }, { status: 405, headers: NO_STORE });
  }

  const input = await readRoomJson(request);
  if (!input.ok) {
    return json({ error: input.error }, { status: input.status, headers: NO_STORE });
  }
  const { body } = input;
  const record = body && typeof body === "object" ? (body as Record<string, unknown>) : null;
  let station = normalizeRoomStation(record?.station);
  if (!station && typeof record?.uuid === "string") {
    const found = await lookupStation(record.uuid.trim()).catch(() => null);
    station = normalizeRoomStation(found);
  }
  if (!station) {
    return json({ error: "invalid_station" }, { status: 400, headers: NO_STORE });
  }

  const ns = roomNamespaceFromContext(context);
  const placeHint = station.city || station.country;

  if (ns) {
    for (let attempt = 0; attempt < 2; attempt += 1) {
      const code = generateRoomCode(placeHint);
      const stub = ns.get(ns.idFromName(code));
      const doResponse = await stub.fetch("https://do/init", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ code, station }),
      });
      if (doResponse.status === 409 && attempt === 0) continue;
      if (!doResponse.ok) {
        return json({ error: "room_create_failed" }, { status: doResponse.status, headers: NO_STORE });
      }
      const payload = (await doResponse.json()) as {
        code: string;
        hostToken: string;
        room: ListenRoomSnapshot;
      };
      return json(
        {
          code: payload.code,
          hostToken: payload.hostToken,
          room: payload.room,
          path: `/r/${payload.code}`,
        },
        { status: 200, headers: NO_STORE },
      );
    }
    return json({ error: "room_create_failed" }, { status: 500, headers: NO_STORE });
  }

  const code = generateRoomCode(placeHint);
  const created = await devCreateRoom(code, station);
  return json(
    {
      code: created.code,
      hostToken: created.hostToken,
      room: created.room,
      path: `/r/${created.code}`,
    },
    { status: 200, headers: NO_STORE },
  );
}
