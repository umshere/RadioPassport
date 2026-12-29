import { useEffect, useRef, useState, type CSSProperties } from "react";
import { useNavigate } from "@remix-run/react";
import { CountryFlag } from "~/components/CountryFlag";
import { FlipBoard } from "~/components/radio-passport/FlipBoard";
import { Eyebrow } from "~/components/ui/Eyebrow";
import { Button, ButtonLink, Chip } from "~/components/ui/Button";
import { Keeper } from "~/components/keeper/Keeper";
import { KeeperRadialMenu } from "~/components/keeper/KeeperRadialMenu";
import { KeeperQuietGlyph } from "~/components/settings/SettingsIcons";
import { shareStation } from "~/components/share/shareStation";
import { useKeeperStore } from "~/state/keeperStore";
import { keeperAnchor } from "~/components/keeper/keeperRoamModel";
import { KeeperAskField, KeeperMoves } from "~/components/keeper/KeeperCounter";
import { hourWord, VOICE } from "~/components/keeper/keeperVoice";
import { keeperMood, type KeeperState } from "~/components/keeper/keeperState";
import { spokenHour } from "~/components/keeper/keeperFacts";
import { skyBody, skyHour } from "~/components/desk/deskModel";
import type { Station } from "~/types/radio";
import { flapLine, isSeekQuery, type ArrivalSky, type GuideChip, type HomePhase } from "./homeModel";
import { useSkyKeeper } from "~/hooks/home/useSkyKeeper";
import { useOpenDesk } from "~/hooks/useOpenDesk";
import { hallReturnToDesk } from "~/utils/hallReturn";

/**
 * The arrival card on the home's landing band: the arrival city's sky at
 * its own hour, compact beside the gates. The same sky as the desk (.ew-sky, shared classes, not a fork): tint
 * by the hour there, the sun or the moon where it stands, a split-flap clock,
 * the city on the board, and the keeper on the horizon with one line. One
 * call to action. While seeking, the sky folds to one flap line: the query.
 */
export function HomeSky({
  phase,
  place,
  station,
  sky,
  offset,
  playing,
  trackLine,
  query,
  keeperLine,
  keeperState,
  cta,
  firstVisit,
  ticketLanding,
  guide,
  onGuide,
  onAsk,
  onLand,
  onOpenKeeper,
}: {
  phase: HomePhase;
  place: string;
  station: Station | null | undefined;
  sky: ArrivalSky;
  /** "7 hours ahead of you"; null before hydration or without an hour. */
  offset: string | null;
  playing: boolean;
  /** Only what the stream sent; never invented. */
  trackLine: string | null;
  query: string;
  keeperLine: string;
  keeperState: KeeperState;
  cta: { label: string; kind: "land" | "continue" | "none" };
  firstVisit: boolean;
  /** A shared ticket has its own promise and keeps the original Land here copy. */
  ticketLanding: boolean;
  guide: GuideChip[];
  onGuide: (chip: GuideChip) => void;
  /** A question typed to the keeper; the home decides what it means. */
  onAsk: (question: string) => void;
  onLand: () => void;
  onOpenKeeper?: () => void;
}) {
  const openDesk = useOpenDesk();
  const navigate = useNavigate();
  const hushed = useKeeperStore((state) => state.hushed);
  const setHushed = useKeeperStore((state) => state.setHushed);
  const sheetOpen = useKeeperStore((state) => state.sheetOpen);
  const [asking, setAsking] = useState(false);
  const [draft, setDraft] = useState("");
  const [radialOpen, setRadialOpen] = useState(false);
  const keeperHostRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement | null>(null);
  const groundRef = useRef<HTMLDivElement>(null);
  const tint = skyHour(sky.solar);
  const body = sky.localHour === null ? null : skyBody(sky.localHour, sky.minute);
  // A typed question folds the sky, and it stays folded if the answer is
  // empty: no jump back to the full sky while the board says "no departures".
  const seeking = phase === "seek" || (phase === "empty" && isSeekQuery(query));

  const { stroll, hopping, hello, endHello, heldHeight } = useSkyKeeper({
    groundRef,
    figureRef: keeperHostRef,
    hushed,
    busy: seeking || radialOpen || sheetOpen || asking,
    resting: keeperState === "sleeping",
    line: keeperLine,
  });
  const say = hello ? VOICE.skyHello(hello) : keeperLine;

  useEffect(() => {
    triggerRef.current = keeperHostRef.current?.querySelector<HTMLButtonElement>(".ew-keeper-button") ?? null;
  }, []);

  useEffect(() => {
    if (sheetOpen || seeking) setRadialOpen(false);
  }, [sheetOpen, seeking]);
  const country = station?.country?.trim() || "";
  const sub = [
    country && country !== place ? country : null,
    sky.solar ? VOICE.homeThere(hourWord(sky.solar)) : null,
    offset,
  ].filter(Boolean);
  const cityFlap = flapLine(place, 22);
  const queryFlap = flapLine(query, 24);

  return (
    <section
      className="ew-sky ew-home-sky"
      data-hour={tint}
      data-phase={phase}
      data-compact={seeking || undefined}
      data-radial={radialOpen || undefined}
      aria-labelledby="ew-home-place"
      {...keeperAnchor("landing")}
    >
      <div className="ew-sky-field" aria-hidden="true">
        <i className="ew-sky-stars" />
        {body ? (
          <i className="ew-sky-lane">
            <i
              className="ew-sky-body"
              data-kind={body.kind}
              style={{ "--sky-x": body.x, "--sky-y": body.y } as CSSProperties}
            />
          </i>
        ) : null}
        <i className="ew-sky-grain" />
      </div>

      <div className="ew-sky-head">
        <span className="ew-sky-status" data-live={playing || undefined}>
          <i aria-hidden="true" />
          {playing ? VOICE.deskLive : VOICE.homeLeaving}
        </span>
      </div>

      {seeking ? (
        <div className="ew-sky-copy ew-home-sky-seek">
          <h1 id="ew-home-place" className="ew-home-sky-query">
            <FlipBoard text={queryFlap} className="is-city" />
            <span className="sr-only">{VOICE.homeSeeking(query.trim())}</span>
          </h1>
          <p className="ew-home-sky-line">{keeperLine}</p>
        </div>
      ) : (
        <div className="ew-sky-copy">
          {sky.clock ? (
            <p className="ew-sky-clock">
              <span className="sr-only">
                {VOICE.clockSpoken(spokenHour(sky.clock, sky.localHour ?? 0), place)}
              </span>
              <FlipBoard text={sky.clock} className="is-clock" />
            </p>
          ) : (
            <p className="ew-sky-clock is-unknown">{VOICE.hourUnknownShort}</p>
          )}
          <h1
            id="ew-home-place"
            className="ew-home-city"
            style={{ "--chars": Math.max(4, cityFlap.length) } as CSSProperties}
          >
            <FlipBoard text={cityFlap} className="is-city" />
            <span className="sr-only">{place}</span>
          </h1>
          <p className="ew-sky-sub">
            {station?.countryCode ? (
              <CountryFlag
                iso={station.countryCode}
                title={country || place}
                em={0.9}
                className="ew-sky-flag"
              />
            ) : null}
            <span>{sub.join(" · ") || VOICE.homeBoard}</span>
          </p>
          {phase === "aboard" && trackLine ? (
            <p className="ew-home-sky-track" key={trackLine}>
              {trackLine}
            </p>
          ) : null}
          <div className="ew-home-cta">
            {playing ? (
              <ButtonLink to="/listen" variant="atlas" className="ew-home-desk-link" prefetch="intent" onClick={openDesk}>
                {VOICE.homeAtDesk} <span aria-hidden="true">→</span>
              </ButtonLink>
            ) : station && cta.kind !== "none" ? (
              <Button
                variant="land"
                onClick={onLand}
              >
                {cta.kind === "continue"
                  ? VOICE.homeResumeListening
                  : firstVisit && !ticketLanding
                    ? VOICE.homeListenLive
                    : cta.label}
              </Button>
            ) : null}
          </div>
          <KeeperMoves
            className="ew-home-guide"
            moves={[...guide.map((chip) => ({ id: chip.id + chip.label, label: chip.label })), ...(asking ? [] : [{ id: "__ask", label: VOICE.guideAskChip }])]}
            onMove={(id) => {
              if (id === "__ask") {
                setAsking(true);
                return;
              }
              const chip = guide.find((c) => c.id + c.label === id);
              if (chip) onGuide(chip);
            }}
          />
          {asking ? (
            <KeeperAskField
              className="ew-home-ask"
              inputId="ew-home-ask-input"
              draft={draft}
              onDraft={setDraft}
              autoFocus
              placeholder={VOICE.guideAskPlaceholder}
              onSubmit={(question) => {
                onAsk(question);
                setDraft("");
                setAsking(false);
              }}
            />
          ) : null}
        </div>
      )}

      <div ref={groundRef} className="ew-sky-ground" data-stroll={stroll?.leg} style={heldHeight ? { minHeight: heldHeight } : undefined}>
        <div className="ew-sky-say" aria-live="polite">
          {seeking || radialOpen || hushed ? null : (
            <div className="ew-sky-bubble ew-home-say" key={say}>
              <span className="ew-sky-bubble-text">{say}</span>
              {hello ? (
                <span className="ew-home-hello">
                  <button
                    type="button"
                    className="ew-roam-act"
                    data-primary
                    onClick={() => {
                      endHello();
                      if (onOpenKeeper) onOpenKeeper();
                      else setAsking(true);
                    }}
                  >
                    {VOICE.roamAskMe}
                  </button>
                  <button type="button" className="ew-roam-act" onClick={() => setHushed(true)}>
                    {VOICE.moveHush}
                  </button>
                </span>
              ) : null}
            </div>
          )}
        </div>
        <div
          ref={keeperHostRef}
          className="ew-sky-keeper-host"
          data-hushed={hushed || undefined}
          data-radial={radialOpen || undefined}
          data-hop={hopping || undefined}
          style={
            stroll
              ? {
                  transform: `translateX(${stroll.leg === "out" ? -stroll.distance : 0}px)`,
                  transitionDuration: `${stroll.ms}ms`,
                }
              : undefined
          }
        >
          <Keeper
            walking={Boolean(stroll)}
            state={hello ? "speaking" : keeperState}
            mood={keeperMood(sky.solar)}
            size="desk"
            className="ew-sky-keeper"
            expanded={radialOpen}
            onOpen={() => setRadialOpen((was) => !was)}
            label={onOpenKeeper ? `Keeper actions for ${place}` : VOICE.radialLabel}
          />
          {hushed ? (
            <span className="ew-keeper-hush-badge" aria-hidden="true">
              <KeeperQuietGlyph hushed size={11} />
            </span>
          ) : null}
          <KeeperRadialMenu
            open={radialOpen}
            direction="sky-left"
            hushed={hushed}
            canAsk={Boolean(onOpenKeeper)}
            canTicket={Boolean(station)}
            canDesk={Boolean(station)}
            canPoke={false}
            onToggleHush={() => {
              setHushed(!hushed);
              setRadialOpen(false);
            }}
            onAsk={() => {
              setRadialOpen(false);
              onOpenKeeper?.();
            }}
            onTicket={() => {
              setRadialOpen(false);
              if (station) void shareStation(station, sky.clock);
            }}
            onDesk={() => {
              setRadialOpen(false);
              const { to, state } = hallReturnToDesk();
              navigate(to, { state, preventScrollReset: true });
            }}
            onPoke={() => setRadialOpen(false)}
            onClose={() => setRadialOpen(false)}
            triggerRef={triggerRef}
          />
        </div>
      </div>
    </section>
  );
}
