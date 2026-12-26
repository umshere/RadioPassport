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
import {
  CompassRouteGlyph,
  GooglePlayGlyph,
  KeeperQuietGlyph,
  ManualBookGlyph,
  MoonGlyph,
  MotionGlyph,
  SettingsDialGlyph,
  SleepClockGlyph,
  SunGlyph,
  TicketStubGlyph,
} from "./SettingsIcons";

const FOCUSABLE = 'button:not([disabled]), a[href], [tabindex]:not([tabindex="-1"])';

export function SettingsSwitch({ label, checked, onChange }: { label: string; checked: boolean; onChange: (checked: boolean) => void }) {
  return (
    <button
      type="button"
      className="ew-settings-switch"
      role="switch"
      aria-label={label}
      aria-checked={checked}
      onClick={() => onChange(!checked)}
    >
      <span className="ew-settings-switch-track" aria-hidden="true">
        <i className="ew-settings-switch-mark is-on">I</i>
        <i className="ew-settings-switch-mark is-off">0</i>
      </span>
      <span className="ew-settings-switch-thumb" aria-hidden="true" />
    </button>
  );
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
  const { launched: ticketLaunched, launchThen: launchTicketThen } = useSendPulse();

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
  const androidLabel = TICKET_VOICE.androidAppCta.replace(/\s*↗︎?$/, "");

  return <>
    <TicketSheet />
    {open ? <div className="ew-settings-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}>
      <section ref={panel} className="ew-settings-sheet" role="dialog" aria-modal="true" aria-labelledby="ew-settings-title" aria-describedby="ew-settings-description">
        <header className="ew-settings-head">
          <div className="ew-settings-head-group">
            <span className="ew-settings-badge" aria-hidden="true">
              <SettingsDialGlyph size={18} />
            </span>
            <div>
              <h2 id="ew-settings-title">Settings</h2>
              <p id="ew-settings-description">For this browser.</p>
            </div>
          </div>
          <button ref={closeRef} type="button" className="ew-settings-close" aria-label="Close settings" onClick={onClose}>×</button>
        </header>
        <div className="ew-settings-content">
          <section className="ew-settings-section" aria-labelledby="ew-settings-theme">
            <h3 id="ew-settings-theme" className="ew-settings-sec-head">
              {atmosphere === "day" ? <SunGlyph size={14} /> : <MoonGlyph size={14} />}
              <span>Theme</span>
            </h3>
            <div className="ew-settings-theme-row">
              <div className="ew-settings-choice is-theme" role="group" aria-label="Theme">
                <button type="button" aria-pressed={atmosphere === "day"} onClick={() => setAtmosphere("day")}>
                  <SunGlyph size={15} />
                  <span>Day</span>
                </button>
                <button type="button" aria-pressed={atmosphere === "night"} onClick={() => setAtmosphere("night")}>
                  <MoonGlyph size={15} />
                  <span>Night</span>
                </button>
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
                    <MoonGlyph size={17} />
                  </span>
                  <span className="ew-theme-coin-face is-day">
                    <SunGlyph size={17} />
                  </span>
                </span>
              </button>
            </div>
          </section>
          <div className="ew-settings-row">
            <div className="ew-settings-row-main">
              <span className="ew-settings-icon" data-active={hushed || undefined} aria-hidden="true">
                <KeeperQuietGlyph hushed={hushed} size={16} />
              </span>
              <div className="ew-settings-row-copy">
                <span className="ew-settings-row-label">Quiet Keeper</span>
                <small className="ew-settings-row-sub">
                  {hushed ? "Hushed — tap the Keeper anytime to speak up" : "Speaks up as you tune and wander"}
                </small>
              </div>
            </div>
            <SettingsSwitch label="Quiet Keeper" checked={hushed} onChange={setHushed} />
          </div>
          <div className="ew-settings-row">
            <div className="ew-settings-row-main">
              <span className="ew-settings-icon" data-active={reduced || undefined} aria-hidden="true">
                <MotionGlyph reduced={reduced} size={16} />
              </span>
              <div className="ew-settings-row-copy">
                <span className="ew-settings-row-label">Reduced motion</span>
                <small className="ew-settings-row-sub">
                  {reduced ? "Steady layout, no bobbing or glides" : "Gentle springs, glides and ambient motion"}
                </small>
              </div>
            </div>
            <SettingsSwitch label="Reduced motion" checked={reduced} onChange={setReduced} />
          </div>
          <section className="ew-settings-section" aria-labelledby="ew-settings-sleep">
            <h3 id="ew-settings-sleep" className="ew-settings-sec-head">
              <SleepClockGlyph active={sleep.minutes !== null} size={14} />
              <span>Sleep timer{sleep.minutes && sleep.minutesLeft !== null ? ` · ${sleep.minutesLeft}m left` : ""}</span>
            </h3>
            <div className="ew-settings-choice is-sleep" role="group" aria-label="Sleep timer">
              <button type="button" aria-pressed={sleep.minutes === null} onClick={cancelSleep}>Off</button>
              {SLEEP_CHOICES.map((minutes) => <button key={minutes} type="button" aria-pressed={sleep.minutes === minutes} disabled={!isPlaying} onClick={() => startSleep(minutes)}>{minutes} min</button>)}
            </div>
          </section>
          <nav className="ew-settings-links" aria-label="More">
            <Link to="/about" onClick={onClose}>
              <span className="ew-settings-link-main">
                <span className="ew-settings-icon" aria-hidden="true"><ManualBookGlyph size={16} /></span>
                <span className="ew-settings-link-label">How it works</span>
              </span>
              <span className="ew-settings-link-tail is-arrow" aria-hidden="true">→</span>
            </Link>
            {station ? (
              <button
                type="button"
                className="ew-send-moment"
                data-sent={ticketLaunched ? "true" : undefined}
                onClick={() => { launchTicketThen(() => { onClose(); void shareStation(station, clock); }); }}
              >
                <span className="ew-settings-link-main">
                  <span className="ew-settings-icon" aria-hidden="true"><TicketStubGlyph size={16} /></span>
                  <span className="ew-settings-link-label">Send a friend a ticket</span>
                </span>
                <span className="ew-settings-link-tail" aria-hidden="true"><PaperPlaneGlyph size={16} /></span>
              </button>
            ) : null}
            <Link
              to="/"
              onClick={() => {
                try { window.sessionStorage.setItem("elsewhere-start-tour", "1"); } catch { /* tour remains available from the home */ }
                onClose();
                window.dispatchEvent(new Event("elsewhere:show-tour"));
              }}
            >
              <span className="ew-settings-link-main">
                <span className="ew-settings-icon" aria-hidden="true"><CompassRouteGlyph size={16} /></span>
                <span className="ew-settings-link-label">Show me around</span>
              </span>
              <span className="ew-settings-link-tail is-arrow" aria-hidden="true">→</span>
            </Link>
          </nav>
          <a
            href={TICKET_VOICE.androidAppUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="ew-settings-android-card"
          >
            <span className="ew-settings-android-main">
              <span className="ew-settings-android-badge" aria-hidden="true">
                <GooglePlayGlyph size={18} />
              </span>
              <span className="ew-settings-android-copy">
                <strong>{androidLabel}</strong>
                <small>Background audio, Cast &amp; Live Rooms · Free on Google Play</small>
              </span>
            </span>
            <span className="ew-settings-android-cta" aria-hidden="true">Google Play ↗︎</span>
          </a>
        </div>
      </section>
    </div> : null}
  </>;
}
