import type { ReactNode } from "react";
import satori from "satori";
import { shapedNameImage, type TicketFont } from "~/services/ticket/renderTicket.server";
import { castArtNameSize, castArtSafeText } from "./castArtSource.server";

/**
 * The picture a TV shows while Elsewhere casts a station. Google's Default
 * Media Receiver lays it full screen (cover, so a 16:9 card shows whole),
 * puts its own label top left, its title, progress bar and speaker name
 * along the bottom, and repeats the picture as a square thumbnail top right.
 *
 * So the card keeps everything in one centred column 500px wide (whole inside
 * the square's centre crop) and in the top two thirds (clear of the bottom
 * bar): the wordmark, the gold ring with the station's logo (or the seal),
 * the station's name, and where it is. The name is on the card whether or
 * not there is a logo, so the station is never only a seal.
 */

export const CAST_ART_SIZE = { width: 1280, height: 720 } as const;
/** The column every mark stays inside. Tested. */
export const CAST_ART_SAFE = { width: 500, top: 40, bottom: 480 } as const;

export type CastArtFields = {
  name: string;
  /** "DUBAI · UAE", or "LIVE ELSEWHERE" when we have no place. */
  placeLine: string;
  /** The station's logo as a data URI, or null to show the seal. */
  logo: string | null;
  /** /icons/artwork-512.png as a data URI: the gold ring and seal. */
  seal: string | null;
};

export type CastArtAssets = { fonts: TicketFont[]; seal: string | null };

const C = {
  night: "#0C0B09",
  bone: "#E8DFD0",
  dust: "#9A8F80",
  foil: "#C6A56A",
  paper: "#F3EEE4",
};

const SERIF = "Newsreader";
const MONO = "Azeret Mono";

type Style = Record<string, string | number>;
type Shaped = { src: string; width: number; height: number } | null;

function Box({ style, children }: { style?: Style; children?: ReactNode }) {
  return <div style={{ display: "flex", ...style }}>{children}</div>;
}

function Name({ name, shaped }: { name: string; shaped: Shaped }) {
  if (shaped) {
    return <img src={shaped.src} width={shaped.width} height={shaped.height} />;
  }
  if (!name || !castArtSafeText(name)) return null;
  const size = castArtNameSize(name);
  return (
    <Box
      style={{
        maxWidth: CAST_ART_SAFE.width,
        justifyContent: "center",
        textAlign: "center",
        fontFamily: SERIF,
        fontStyle: "italic",
        fontWeight: 500,
        fontSize: size,
        lineHeight: 1.1,
        color: C.bone,
      }}
    >
      {name}
    </Box>
  );
}

function CastArt({ fields, shaped }: { fields: CastArtFields; shaped: Shaped }) {
  const ring = 250;
  const tile = 156;
  const seal = 112;
  return (
    <Box
      style={{
        width: CAST_ART_SIZE.width,
        height: CAST_ART_SIZE.height,
        flexDirection: "column",
        alignItems: "center",
        justifyContent: "flex-start",
        paddingTop: CAST_ART_SAFE.top + 8,
        backgroundColor: C.night,
        backgroundImage: `radial-gradient(circle at 50% 30%, rgba(198,165,106,0.16) 0%, rgba(12,11,9,0) 42%)`,
      }}
    >
      <Box style={{ fontFamily: MONO, fontWeight: 500, fontSize: 18, letterSpacing: 8, color: C.foil, marginBottom: 16 }}>
        ELSEWHERE
      </Box>
      <Box
        style={{
          position: "relative",
          width: ring,
          height: ring,
          flexShrink: 0,
          alignItems: "center",
          justifyContent: "center",
          borderRadius: ring / 2,
          border: `4px solid ${C.foil}`,
        }}
      >
        {fields.logo ? (
          <Box style={{ width: tile, height: tile, alignItems: "center", justifyContent: "center", backgroundColor: C.paper, padding: 12 }}>
            <img src={fields.logo} width={tile - 24} height={tile - 24} style={{ objectFit: "contain" }} />
          </Box>
        ) : fields.seal ? (
          // Only the wax seal from the artwork: a round window onto its middle.
          <Box style={{ width: seal, height: seal, borderRadius: seal / 2, overflow: "hidden", alignItems: "center", justifyContent: "center" }}>
            <img src={fields.seal} width={seal / 0.29} height={seal / 0.29} style={{ flexShrink: 0 }} />
          </Box>
        ) : null}
        {fields.logo && fields.seal ? (
          <Box style={{ position: "absolute", right: -4, bottom: 6, width: 72, height: 72 }}>
            <img src={fields.seal} width={72} height={72} style={{ borderRadius: 36 }} />
          </Box>
        ) : null}
      </Box>
      <Box style={{ marginTop: 20, maxWidth: CAST_ART_SAFE.width, justifyContent: "center" }}>
        <Name name={fields.name} shaped={shaped} />
      </Box>
      <Box
        style={{
          marginTop: 12,
          maxWidth: CAST_ART_SAFE.width,
          fontFamily: MONO,
          fontWeight: 400,
          fontSize: 19,
          letterSpacing: 4,
          color: C.dust,
        }}
      >
        {fields.placeLine}
      </Box>
    </Box>
  );
}

export async function renderCastArtSvg(fields: CastArtFields, assets: CastArtAssets) {
  // Scripts the fonts here can't draw (Malayalam, Arabic, Hindi…) are shaped into a picture, in bone.
  const shaped = castArtSafeText(fields.name)
    ? null
    : await shapedNameImage(fields.name, 36, CAST_ART_SAFE.width, C.bone);
  return satori(<CastArt fields={fields} shaped={shaped} />, {
    ...CAST_ART_SIZE,
    fonts: assets.fonts,
  });
}

export async function renderCastArtPng(fields: CastArtFields, assets: CastArtAssets) {
  const svg = await renderCastArtSvg(fields, assets);
  const { Resvg } = await import("@resvg/resvg-js");
  return new Resvg(svg, {
    fitTo: { mode: "width", value: CAST_ART_SIZE.width },
    font: { loadSystemFonts: false },
  })
    .render()
    .asPng();
}
