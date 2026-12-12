const VOLATILE_QUERY_KEYS = new Set([
  "icy",
  "nocache",
  "_",
  "cb",
  "cachebuster",
  "rand",
  "random",
  "t",
  "ts",
  "timestamp",
  "zs",
  "zt",
  "listenerid",
  "awparams",
  "uuid",
]);

/** Keep station selectors in stream identities, including repeated parameters.
 * @param {URLSearchParams} params
 */
export function normalizedStreamQuery(params) {
  return [...params.entries()]
    .map(([key, value]) => [key.toLowerCase(), value])
    .filter(([key]) => !VOLATILE_QUERY_KEYS.has(key) && !key.startsWith("utm_"))
    .map(([key, value]) => `${encodeURIComponent(key)}=${encodeURIComponent(value)}`)
    .sort()
    .join("&");
}
