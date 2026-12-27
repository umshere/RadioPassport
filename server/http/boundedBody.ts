export async function readBoundedBody(
  response: Pick<Response, "headers" | "body">,
  maxBytes: number,
  wait: <T>(result: Promise<T>) => Promise<T>,
): Promise<Uint8Array | null> {
  if (!response.body) return null;
  if (Number(response.headers.get("content-length")) > maxBytes) {
    void response.body.cancel().catch(() => {});
    return null;
  }

  const reader = response.body.getReader();
  let buffer = new Uint8Array(Math.min(maxBytes, 16 * 1024));
  let size = 0;
  let finished = false;
  try {
    for (;;) {
      const { value, done } = await wait(reader.read());
      if (done) {
        finished = true;
        return buffer.subarray(0, size);
      }
      const nextSize = size + value.byteLength;
      if (nextSize > maxBytes) return null;
      if (nextSize > buffer.length) {
        const grown = new Uint8Array(Math.min(maxBytes, Math.max(nextSize, buffer.length * 2)));
        grown.set(buffer);
        buffer = grown;
      }
      buffer.set(value, size);
      size = nextSize;
    }
  } finally {
    if (!finished) void reader.cancel().catch(() => {});
    reader.releaseLock();
  }
}
