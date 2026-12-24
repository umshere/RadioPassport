import { json, type ActionFunctionArgs } from "@remix-run/node";
import { runStreamHealthTriage } from "~/services/health/streamHealth.server";

export function loader() {
  return new Response("Not Found", { status: 404 });
}

export async function action({ context }: ActionFunctionArgs) {
  const isCron =
    (context as { cloudflare?: { cron?: boolean } } | undefined)?.cloudflare?.cron === true;
  if (!isCron) {
    return new Response("Not Found", { status: 404 });
  }

  const report = await runStreamHealthTriage({ limit: 24 });
  return json({ ok: true, report }, { headers: { "Cache-Control": "no-store" } });
}
