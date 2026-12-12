import type { ActionFunctionArgs } from "@remix-run/node";
import { json } from "@remix-run/node";
import { handleKeeperJourney } from "~/services/keeper/journey.server";

/** POST /api/keeper/journey — names one station for a listening change. Dark unless KEEPER_JOURNEY_ENABLED. */
export async function action({ request }: ActionFunctionArgs) {
  return handleKeeperJourney(request);
}

export function loader() {
  return json({ error: "method_not_allowed" }, { status: 405 });
}
