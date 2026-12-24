import { json, type LoaderFunctionArgs, type MetaFunction } from "@remix-run/node";
import { useLoaderData, useNavigate } from "@remix-run/react";
import { ticketImagePath, ticketPlace } from "~/components/share/ticketModel";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import { SignalTableIcon } from "~/components/share/RoomIcons";
import { TICKET_VOICE } from "~/components/share/ticketVoice";
import { useListenRoomStore } from "~/state/listenRoomStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import {
  devGetRoom,
  isValidRoomCode,
  roomNamespaceFromContext,
  type ListenRoomSnapshot,
} from "~/services/room/listenRoomProtocol";

/** The root drops its house card for this page: the room card is the preview. */
export const handle = { socialCard: true };

export async function loader({ request, params, context }: LoaderFunctionArgs) {
  const code = (params.code ?? "").trim().toLowerCase();
  const origin = new URL(request.url).origin;

  if (!isValidRoomCode(code)) {
    return json({ code, room: null as ListenRoomSnapshot | null, origin }, { headers: { "Cache-Control": "no-store" } });
  }

  let room: ListenRoomSnapshot | null = null;
  const ns = roomNamespaceFromContext(context);
  if (ns) {
    try {
      const stub = ns.get(ns.idFromName(code));
      const doResponse = await stub.fetch("https://do/state", { method: "GET" });
      if (doResponse.ok) {
        const payload = (await doResponse.json()) as { room?: ListenRoomSnapshot };
        room = payload.room ?? null;
      }
    } catch {
      room = null;
    }
  } else {
    room = devGetRoom(code);
  }

  return json({ code, room, origin }, { headers: { "Cache-Control": "no-store" } });
}

export const meta: MetaFunction<typeof loader> = ({ data }) => {
  if (!data) return [{ title: "Listen together · Elsewhere" }];
  const { origin, code, room } = data;
  const pageUrl = `${origin}/r/${encodeURIComponent(code)}`;

  if (!room) {
    const title = "Listen together · Elsewhere";
    const description = "This room has closed. Live radio from someone else’s now.";
    const image = `${origin}/elsewhere-og.jpg`;
    return [
      { title },
      { name: "description", content: description },
      { property: "og:title", content: title },
      { property: "og:description", content: description },
      { property: "og:url", content: pageUrl },
      { property: "og:image", content: image },
      { property: "og:image:width", content: "1200" },
      { property: "og:image:height", content: "630" },
      { name: "twitter:card", content: "summary_large_image" },
      { name: "twitter:title", content: title },
      { name: "twitter:description", content: description },
      { name: "twitter:image", content: image },
    ];
  }

  const { station } = room;
  const place = ticketPlace(station);
  const title = `${station.name} · Listen together · Elsewhere`;
  const description = `A live room is open in ${place}. Tune in together on Elsewhere.`;
  const image = `${origin}/ticket/${encodeURIComponent(station.uuid)}.png`;
  return [
    { title },
    { name: "description", content: description },
    { tagName: "link", rel: "canonical", href: pageUrl },
    { property: "og:title", content: title },
    { property: "og:description", content: description },
    { property: "og:url", content: pageUrl },
    { property: "og:image", content: image },
    { property: "og:image:type", content: "image/png" },
    { property: "og:image:width", content: "1200" },
    { property: "og:image:height", content: "630" },
    { name: "twitter:card", content: "summary_large_image" },
    { name: "twitter:title", content: title },
    { name: "twitter:description", content: description },
    { name: "twitter:image", content: image },
  ];
};

export default function ListenRoomPage() {
  const { code, room } = useLoaderData<typeof loader>();
  const navigate = useNavigate();

  if (!room) {
    return (
      <main className="ew-ticket-page">
        <p className="rp-eyebrow text-foil">Listen together</p>
        <p className="ew-ticket-lead">This room has closed.</p>
        <a className="ew-ticket-page-go" href="/">
          Back to Elsewhere
        </a>
        <a
          className="ew-ticket-page-android"
          href={TICKET_VOICE.androidAppUrl}
          target="_blank"
          rel="noreferrer"
        >
          {TICKET_VOICE.androidAppCta}
        </a>
      </main>
    );
  }

  const place = ticketPlace(room.station);
  const listenerLine =
    room.listeners > 1 ? `${room.listeners} listening together` : "A seat is open";

  return (
    <main className="ew-ticket-page">
      <p className="rp-eyebrow text-foil">{TICKET_VOICE.roomGuestEyebrow}</p>
      <img
        className="ew-ticket-page-img"
        src={ticketImagePath(room.station.uuid)}
        alt={TICKET_VOICE.alt(room.station.name, place)}
        width={1200}
        height={630}
      />
      <h1 className="ew-tune-name" title={room.station.name}>
        {tidyStationName(room.station.name)}
      </h1>
      <p className="ew-tune-place">{[place, listenerLine].filter(Boolean).join(" · ")}</p>
      <p className="ew-ticket-room-sub">{TICKET_VOICE.roomGuestStory(place)}</p>
      <a
        className="ew-ticket-page-go"
        href={`/?room=${encodeURIComponent(code)}`}
        onClick={(event) => {
          if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) return;
          event.preventDefault();
          usePlayerStore.getState().startStation(room.station as Station, { autoPlay: true });
          void useListenRoomStore.getState().joinRoom(code);
          navigate("/", { replace: true });
        }}
      >
        <SignalTableIcon size={16} live />
        <span>{TICKET_VOICE.roomJoinCta}</span>
      </a>
      <a
        className="ew-ticket-page-android"
        href={TICKET_VOICE.androidAppUrl}
        target="_blank"
        rel="noreferrer"
      >
        {TICKET_VOICE.androidAppCta}
      </a>
    </main>
  );
}
