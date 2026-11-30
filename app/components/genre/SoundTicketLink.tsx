import { Link } from "@remix-run/react";
import { VOICE } from "~/components/keeper/keeperVoice";
import { genrePath, type SoundTicket } from "./genrePage";

/**
 * One style word as a ticket: the word on the body, a torn stub with an arrow,
 * and a tap that lands on that sound's sky. A word with nowhere to go stays a
 * plain word in the same shape, without the stub.
 */
export function SoundTicketLink({ ticket, tabIndex }: { ticket: SoundTicket; tabIndex?: number }) {
  if (!ticket.genre) {
    return (
      <span className="ew-sound-ticket is-plain">
        <span className="ew-sound-ticket-name">{ticket.text}</span>
      </span>
    );
  }
  const label = VOICE.soundTicket(ticket.text, ticket.genre.name);
  return (
    <Link
      className="ew-sound-ticket"
      to={genrePath(ticket.genre.slug)}
      prefetch="intent"
      aria-label={label}
      title={label}
      tabIndex={tabIndex}
      data-sound={ticket.genre.slug}
    >
      <span className="ew-sound-ticket-name">{ticket.text}</span>
      <span className="ew-sound-ticket-stub" aria-hidden="true">
        →
      </span>
    </Link>
  );
}
