import { useEffect, useRef } from "react";
import { Link } from "@remix-run/react";
import { useAtmosphereStore } from "~/state/atmosphereStore";
import { useKeeperStore } from "~/state/keeperStore";
import { useMotionStore } from "~/state/motionStore";
import { usePlayerStore } from "~/state/playerStore";
import { SLEEP_CHOICES, useSleepTimerStore } from "~/state/sleepTimerStore";
import { useSleepTimer } from "~/hooks/useSleepTimer";
import { shareStation } from "~/components/share/shareStation";
import { TicketSheet } from "~/components/share/TicketSheet";
import { TICKET_VOICE } from "~/components/share/ticketVoice";
import { formatClock, localDateAtLongitude } from "~/utils/localTime";
import { PaperPlaneGlyph, useSendPulse } from "~/components/ui/PaperPlaneGlyph";

const FOCUSABLE = 'button:not([disabled]), a[href], [tabindex]:not([tabindex="-1"])';

export function SettingsSwitch({ label, checked, onChange }: { label: string; checked: boolean; onChange: (checked: boolean) => void }) {
  return <button type="button" className="ew-settings-switch" role="switch" aria-label={label} aria-checked={checked} onClick={() => onChange(!checked)}><span aria-hidden="true" /></button>;
}

export function SettingsSheet({ open, onClose }: { open: boolean; onClose: () => void }) {
  const panel = useRef<HTMLElement>(null);
  const closeRef = useRef<HTMLButtonElement>(null);
  const atmosphere = useAtmosphereStore((state) => state.atmosphere);
  const setAtmosphere = useAtmosphereStore((state) => state.setAtmosphere);
  const hushed = useKeeperStore((state) => state.hushed);
  const setHushed = useKeeperStore((state) => state.setHushed);
  const reduced = useMotionStore((state) => state.reduced);
  const setReduced = useMotionStore((state) => state.setReduced);
  const station = usePlayerStore((state) => state.nowPlaying);
  const isPlaying = usePlayerStore((state) => state.isPlaying);
  const sleep = useSleepTimer();
  const startSleep = useSleepTimerStore((state) => state.start);
  const cancelSleep = useSleepTimerStore((state) => state.cancel);
  const { launched: ticketLaunched, trigger: launchTicket } = useSendPulse(740);

  useEffect(() => {
    if (!open) return;
    const previous = document.activeElement as HTMLElement | null;
    document.body.classList.add("ew-settings-open");
    closeRef.current?.focus();
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") { event.preventDefault(); onClose(); return; }
      if (event.key !== "Tab" || !panel.current) return;
      const items = [...panel.current.querySelectorAll<HTMLElement>(FOCUSABLE)];
      if (!items.length) return;
      const first = items[0]!;
      const last = items[items.length - 1]!;
      if (event.shiftKey && (document.activeElement === first || !panel.current.contains(document.activeElement))) { event.preventDefault(); last.focus(); }
      else if (!event.shiftKey && (document.activeElement === last || !panel.current.contains(document.activeElement))) { event.preventDefault(); first.focus(); }
    };
    document.addEventListener("keydown", onKeyDown);
    return () => { document.removeEventListener("keydown", onKeyDown); document.body.classList.remove("ew-settings-open"); previous?.focus(); };
  }, [open, onClose]);

  const clock = station && typeof station.longitude === "number" ? formatClock(localDateAtLongitude(station.longitude)) : null;
  return <>
    <TicketSheet />
    {open ? <div className="ew-settings-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}>
      <section ref={panel} className="ew-settings-sheet" role="dialog" aria-modal="true" aria-labelledby="ew-settings-title" aria-describedby="ew-settings-description">
        <header className="ew-settings-head"><div><h2 id="ew-settings-title">Settings</h2><p id="ew-settings-description">For this browser.</p></div><button ref={closeRef} type="button" className="ew-settings-close" aria-label="Close settings" onClick={onClose}>×</button></header>
        <div className="ew-settings-content">
          <section className="ew-settings-section" aria-labelledby="ew-settings-theme">
            <h3 id="ew-settings-theme">Theme</h3>
            <div className="ew-settings-theme-row">
              <div className="ew-settings-choice is-theme" role="group" aria-label="Theme">
                <button type="button" aria-pressed={atmosphere === "day"} onClick={() => setAtmosphere("day")}>Day</button>
                <button type="button" aria-pressed={atmosphere === "night"} onClick={() => setAtmosphere("night")}>Night</button>
              </div>
              <button
                type="button"
                className="ew-theme-coin"
                data-face={atmosphere}
                aria-label={atmosphere === "day" ? "Switch to Night theme" : "Switch to Day theme"}
                title={atmosphere === "day" ? "Switch to Night" : "Switch to Day"}
                onClick={() => setAtmosphere(atmosphere === "day" ? "night" : "day")}
              >
                <span className="ew-theme-coin-body" aria-hidden="true">
                  <span className="ew-theme-coin-face is-night">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                      <path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z" />
                    </svg>
                  </span>
                  <span className="ew-theme-coin-face is-day">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" aria-hidden="true">
                      <circle cx="12" cy="12" r="4" />
                      <path d="M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2M5.3 5.3l1.6 1.6M17.1 17.1l1.6 1.6M18.7 5.3l-1.6 1.6M6.9 17.1l-1.6 1.6" />
                    </svg>
                  </span>
                </span>
              </button>
            </div>
          </section>
          <div className="ew-settings-row"><span>Quiet Keeper</span><SettingsSwitch label="Quiet Keeper" checked={hushed} onChange={setHushed} /></div>
          <div className="ew-settings-row"><span>Reduced motion</span><SettingsSwitch label="Reduced motion" checked={reduced} onChange={setReduced} /></div>
          <section className="ew-settings-section" aria-labelledby="ew-settings-sleep"><h3 id="ew-settings-sleep">Sleep timer{sleep.minutes && sleep.minutesLeft !== null ? ` · ${sleep.minutesLeft}m left` : ""}</h3><div className="ew-settings-choice is-sleep" role="group" aria-label="Sleep timer"><button type="button" aria-pressed={sleep.minutes === null} onClick={cancelSleep}>Off</button>{SLEEP_CHOICES.map((minutes) => <button key={minutes} type="button" aria-pressed={sleep.minutes === minutes} disabled={!isPlaying} onClick={() => startSleep(minutes)}>{minutes} min</button>)}</div></section>
          <nav className="ew-settings-links" aria-label="More"><Link to="/about" onClick={onClose}>How it works <span aria-hidden="true">→︎</span></Link>{station ? <button type="button" className="ew-send-moment" data-sent={ticketLaunched ? "true" : undefined} onClick={() => { launchTicket(); window.setTimeout(() => { onClose(); void shareStation(station, clock); }, 260); }}>Send a friend a ticket <PaperPlaneGlyph size={16} /></button> : null}<Link to="/" onClick={() => { try { window.sessionStorage.setItem("elsewhere-start-tour", "1"); } catch { /* tour remains available from the home */ } onClose(); window.dispatchEvent(new Event("elsewhere:show-tour")); }}>Show me around <span aria-hidden="true">→︎</span></Link><a href={TICKET_VOICE.androidAppUrl} target="_blank" rel="noopener noreferrer">{TICKET_VOICE.androidAppCta}</a></nav>
        </div>
      </section>
    </div> : null}
  </>;
}
