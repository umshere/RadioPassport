import { json, type LoaderFunctionArgs } from "@remix-run/node";
import { BRAND } from "~/constants/brand";
import { HOME_NO_STORE, loadHomeBoard } from "~/services/home/homeBoard.server";
import { PassportPage } from "~/pages/PassportPage";

export const meta = () => [
  // The book is the listener's own, kept on their device: nothing to index.
  { name: "robots", content: "noindex, follow" },
  { title: `Your Passport · ${BRAND.name}` },
];

/** The stations are only there to replay a stamp. */
export async function loader(_args: LoaderFunctionArgs) {
  const { stations } = await loadHomeBoard();
  return json({ stations }, { headers: HOME_NO_STORE });
}

export default function PassportRoute() {
  return <PassportPage />;
}
