import { json, type LoaderFunctionArgs } from "@remix-run/node";
import { classifyIcyStreamTitle } from "~/services/keeper/icyClassifier.server";
import { repairMojibake } from "~/utils/repairMojibake";
import type { NowPlayingResponse } from "~/types/nowPlaying";
import { fetchPublicUrl, isPublicHttpUrl } from "~/server/http/publicUrl";
import { createDeadline, DeadlineExceeded } from "~/server/http/deadline";

const REQUEST_TIMEOUT_MS = 8000;
const MAX_METADATA_BLOCKS = 3;
const MAX_METAINT = 65_536;
const MAX_METADATA_BYTES = 255 * 16;
// Three complete blocks, with room for the last network chunk.
const MAX_STREAM_BYTES = 256 * 1024;
const CACHE_HEADERS = { "Cache-Control": "public, max-age=10, s-maxage=15" };

function metadataResponse(body: NowPlayingResponse) {
  return json(body, { headers: CACHE_HEADERS });
}

function parseStreamTitle(raw: string) {
  const cleaned = raw.replace(/\s+/g, " ").trim();
  if (!cleaned) {
    return { title: null, artist: null };
  }

  const separatorMatch = cleaned.match(/\s[-–—]\s/);
  if (!separatorMatch) {
    return { title: cleaned, artist: null };
  }

  const separator = separatorMatch[0];
  const [left = "", ...rest] = cleaned.split(separator);
  const right = rest.join(separator).trim();
  const leftTrimmed = left.trim();

  if (!leftTrimmed && right) {
    return { title: right, artist: null };
  }

  if (leftTrimmed && right) {
    return { title: right, artist: leftTrimmed };
  }

  return { title: cleaned, artist: null };
}

function sanitizeMetadata(raw: string) {
  return raw.replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, " ").trim();
}

function decodeMetadataPayload(payload: Uint8Array) {
  const utf8 = new TextDecoder("utf-8").decode(payload);
  const needsFallback = /\uFFFD/.test(utf8) || /[\u0000-\u0008\u000B\u000C\u000E-\u001F]/.test(utf8);
  if (!needsFallback) return repairMojibake(sanitizeMetadata(utf8));
  const latin1 = new TextDecoder("iso-8859-1").decode(payload);
  return repairMojibake(sanitizeMetadata(latin1));
}

async function readIcyMetadata(
  stream: ReadableStream<Uint8Array>,
  metaint: number,
  deadline: ReturnType<typeof createDeadline>,
) {
  const reader = stream.getReader();
  const metadata = new Uint8Array(MAX_METADATA_BYTES);
  let chunk: Uint8Array = new Uint8Array(0);
  let offset = 0;
  let bytesReceived = 0;

  async function readBytes(length: number, target?: Uint8Array): Promise<boolean> {
    let copied = 0;
    while (copied < length) {
      if (offset === chunk.length) {
        const { value, done } = await deadline.wait(reader.read());
        if (done) return false;
        bytesReceived += value.byteLength;
        if (bytesReceived > MAX_STREAM_BYTES) return false;
        chunk = value;
        offset = 0;
      }
      const count = Math.min(length - copied, chunk.length - offset);
      target?.set(chunk.subarray(offset, offset + count), copied);
      offset += count;
      copied += count;
    }
    return true;
  }

  try {
    for (let block = 0; block < MAX_METADATA_BLOCKS; block += 1) {
      if (!(await readBytes(metaint)) || !(await readBytes(1, metadata))) return null;
      const length = (metadata[0] ?? 0) * 16;
      if (length === 0) continue;
      if (!(await readBytes(length, metadata))) return null;
      const raw = decodeMetadataPayload(metadata.subarray(0, length)).replace(/\0+$/, "").trim();
      if (raw) return raw;
    }
    return null;
  } finally {
    const canceled = reader.cancel().catch(() => {});
    reader.releaseLock();
    await deadline.wait(canceled).catch(() => {});
  }
}

export async function loader({ request }: LoaderFunctionArgs) {
  const url = new URL(request.url);
  const streamUrl = url.searchParams.get("url");
  const stationName = url.searchParams.get("station");
  const country = url.searchParams.get("country");
  const language = url.searchParams.get("language");
  const previousRaw = url.searchParams.get("prev");

  if (!streamUrl) {
    return json<NowPlayingResponse>(
      { status: "error", reason: "Missing stream URL." },
      { status: 400 }
    );
  }

  let parsed: URL;
  try {
    parsed = new URL(streamUrl);
  } catch {
    return json<NowPlayingResponse>(
      { status: "error", reason: "Invalid stream URL." },
      { status: 400 }
    );
  }

  if (!["http:", "https:"].includes(parsed.protocol)) {
    return json<NowPlayingResponse>(
      { status: "error", reason: "Unsupported stream URL protocol." },
      { status: 400 }
    );
  }

  if (!isPublicHttpUrl(parsed)) {
    return json<NowPlayingResponse>(
      { status: "error", reason: "Stream host is not allowed." },
      { status: 400 }
    );
  }
  const deadline = createDeadline(REQUEST_TIMEOUT_MS);

  try {
    const response = await fetchPublicUrl(streamUrl, {
      method: "GET",
      headers: {
        "Icy-MetaData": "1",
        "User-Agent": "radio-passport/1.0",
      },
    }, deadline.response);

    const metaintHeader = response.headers.get("icy-metaint");
    const metaint = metaintHeader && /^\d+$/.test(metaintHeader) ? Number(metaintHeader) : 0;
    if (!response.ok || !response.body || metaint < 1 || metaint > MAX_METAINT) {
      void response.body?.cancel().catch(() => {});
      return metadataResponse({
        status: "empty",
        reason: "No ICY metadata available.",
      });
    }

    const rawMetadata = await readIcyMetadata(response.body, metaint, deadline);
    deadline.close();
    if (!rawMetadata) {
      return metadataResponse({
        status: "empty",
        reason: "No ICY metadata blocks found.",
      });
    }

    const streamTitleMatch = rawMetadata.match(/StreamTitle='([^']*)'/i);
    const streamTitle = streamTitleMatch?.[1]?.trim() ?? "";
    if (!streamTitle) {
      return metadataResponse({
        status: "empty",
        reason: "Stream metadata is empty.",
      });
    }

    const parsedTitle = parseStreamTitle(streamTitle);
    const classified = await classifyIcyStreamTitle({
      raw: streamTitle,
      previousRaw,
      stationName,
      country,
      language,
      parsedArtist: parsedTitle.artist,
      parsedTitle: parsedTitle.title,
    });

    if (!classified.isRealSong) {
      return metadataResponse({
        status: "empty",
        reason: "Station ident or programme line.",
      });
    }

    return metadataResponse({
      status: "ok",
      track: {
        raw: streamTitle,
        title: classified.title ?? parsedTitle.title,
        artist: classified.artist ?? parsedTitle.artist,
        source: "icy",
        fetchedAt: new Date().toISOString(),
        isNew: classified.isNewSong,
        worthNote: classified.worthNote,
      },
    });
  } catch (error) {
    const reason =
      error instanceof DeadlineExceeded
        ? "Stream metadata timed out."
        : "Failed to read stream metadata.";
    return json<NowPlayingResponse>({ status: "error", reason }, { status: 500 });
  } finally {
    deadline.close();
  }
}
