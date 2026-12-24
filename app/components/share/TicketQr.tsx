import QRCode from "qrcode";

export type QrMatrix = {
  size: number;
  rows: boolean[][];
};

export type TicketQrProps = {
  url: string;
  stationName: string;
  label?: string;
};

const QUIET_ZONE_MODULES = 2;

export function buildQrMatrix(url: string): QrMatrix | null {
  const trimmed = url.trim();
  if (!trimmed) return null;

  const qr = QRCode.create(trimmed, { errorCorrectionLevel: "M" });
  const { size } = qr.modules;
  const rows: boolean[][] = [];

  for (let row = 0; row < size; row += 1) {
    const cells: boolean[] = [];
    for (let col = 0; col < size; col += 1) {
      cells.push(Boolean(qr.modules.get(row, col)));
    }
    rows.push(cells);
  }

  return { size, rows };
}

function matrixToPath(matrix: QrMatrix, quiet: number): string {
  const parts: string[] = [];

  for (let row = 0; row < matrix.size; row += 1) {
    const cells = matrix.rows[row];
    if (!cells) continue;

    let col = 0;
    while (col < matrix.size) {
      if (!cells[col]) {
        col += 1;
        continue;
      }
      const start = col;
      while (col < matrix.size && cells[col]) {
        col += 1;
      }
      const run = col - start;
      parts.push(`M${start + quiet} ${row + quiet}h${run}v1h-${run}z`);
    }
  }

  return parts.join("");
}

export function TicketQr({ url, stationName, label }: TicketQrProps) {
  const matrix = buildQrMatrix(url);
  if (!matrix) return null;

  const total = matrix.size + QUIET_ZONE_MODULES * 2;
  const pathData = matrixToPath(matrix, QUIET_ZONE_MODULES);
  const ariaLabel = label ?? `QR code for ${stationName} ticket`;

  return (
    <svg
      className="ew-ticket-qr"
      role="img"
      aria-label={ariaLabel}
      viewBox={`0 0 ${total} ${total}`}
      shapeRendering="crispEdges"
      width="100%"
      height="100%"
    >
      <rect width={total} height={total} fill="var(--ew-bone)" />
      {pathData ? <path d={pathData} fill="var(--ew-ink)" /> : null}
    </svg>
  );
}
