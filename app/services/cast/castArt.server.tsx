import type { ReactNode } from "react";
import satori from "satori";
import type { TicketFont } from "~/services/ticket/renderTicket.server";

/**
 * The picture a TV shows while Elsewhere casts a station. Google's Default
 * Media Receiver lays one image full-bleed behind its own text (title and
 * subtitle bottom left, its name top left) and repeats it as a square
 * thumbnail top right. So everything that matters sits in the centre third:
 * the Elsewhere gold ring with the station's own logo on a paper tile inside
 * it, the wax seal on the ring, the wordmark above and the place below.
 */

export const CAST_ART_SIZE = { width: 1280, height: 720 } as const;

export type CastArtFields = {
  /** "LIVE FROM KOCHI · INDIA", or "LIVE ELSEWHERE" when we have no place. */
  placeLine: string;
  /** The station's logo as a data URI, or null to show the Elsewhere seal alone. */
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

function Box({ style, children }: { style?: Style; children?: ReactNode }) {
  return <div style={{ display: "flex", ...style }}>{children}</div>;
}

function CastArt({ fields }: { fields: CastArtFields }) {
  const ring = 400;
  const tile = 232;
  return (
    <Box
      style={{
        width: CAST_ART_SIZE.width,
        height: CAST_ART_SIZE.height,
        flexDirection: "column",
        alignItems: "center",
        justifyContent: "center",
        backgroundColor: C.night,
        backgroundImage: `radial-gradient(circle at 50% 46%, rgba(198,165,106,0.16) 0%, rgba(12,11,9,0) 46%)`,
      }}
    >
      <Box style={{ fontFamily: MONO, fontWeight: 500, fontSize: 22, letterSpacing: 9, color: C.foil, marginBottom: 26 }}>
        ELSEWHERE
      </Box>
      <Box
        style={{
          position: "relative",
          width: ring,
          height: ring,
          alignItems: "center",
          justifyContent: "center",
          borderRadius: ring / 2,
          // The seal artwork carries its own gold ring; draw ours only around a logo.
          border: fields.logo ? `5px solid ${C.foil}` : "0px solid transparent",
        }}
      >
        {fields.logo ? (
          <Box style={{ width: tile, height: tile, alignItems: "center", justifyContent: "center", backgroundColor: C.paper, padding: 18 }}>
            <img src={fields.logo} width={tile - 36} height={tile - 36} style={{ objectFit: "contain" }} />
          </Box>
        ) : fields.seal ? (
          <img src={fields.seal} width={ring + 60} height={ring + 60} style={{ borderRadius: (ring + 60) / 2 }} />
        ) : null}
        {fields.logo && fields.seal ? (
          <Box style={{ position: "absolute", right: 4, bottom: 18, width: 104, height: 104 }}>
            <img src={fields.seal} width={104} height={104} style={{ borderRadius: 52 }} />
          </Box>
        ) : null}
      </Box>
      <Box style={{ fontFamily: MONO, fontWeight: 400, fontSize: 21, letterSpacing: 4, color: C.bone, marginTop: 30 }}>
        {fields.placeLine}
      </Box>
      <Box style={{ fontFamily: SERIF, fontStyle: "italic", fontSize: 30, color: C.dust, marginTop: 12 }}>
        You are not here.
      </Box>
    </Box>
  );
}

export async function renderCastArtPng(fields: CastArtFields, assets: CastArtAssets) {
  const svg = await satori(<CastArt fields={fields} />, {
    ...CAST_ART_SIZE,
    fonts: assets.fonts,
  });
  const { Resvg } = await import("@resvg/resvg-js");
  return new Resvg(svg, {
    fitTo: { mode: "width", value: CAST_ART_SIZE.width },
    font: { loadSystemFonts: false },
  })
    .render()
    .asPng();
}
