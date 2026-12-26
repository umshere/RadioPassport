import { useEffect, useRef, useState, type CSSProperties, type ReactNode, type RefObject } from "react";
import { KeeperQuietGlyph } from "~/components/settings/SettingsIcons";
import { handoffDelayMs, PaperPlaneGlyph, useSendPulse } from "~/components/ui/PaperPlaneGlyph";
import { isReducedMotion } from "~/state/motionStore";
import { VOICE } from "./keeperVoice";

export type RadialDirection =
  | "right"
  | "left"
  | "right-down"
  | "left-down"
  | "float-left"
  | "float-right"
  | "sky-left";

type RadialItem = {
  id: string;
  label: string;
  icon: ReactNode;
  active?: boolean;
  onSelect: () => void;
};

const DESKTOP_ARC: Record<"right" | "right-down" | "left" | "left-down", { radius: number; startDeg: number; endDeg: number }> = {
  right: { radius: 102, startDeg: -76, endDeg: 76 },
  "right-down": { radius: 102, startDeg: -48, endDeg: 102 },
  left: { radius: 102, startDeg: -104, endDeg: -256 },
  "left-down": { radius: 102, startDeg: 228, endDeg: 78 },
};

// Phone edge-float: slightly tighter vertical sweep so all 4 petals stay
// completely clear of each other, the screen edge, and the bottom dock.
const FLOAT_RIGHT_ANGLES = [-76, -124, -172, -212];
const FLOAT_RADIUS = 92;

function AskGlyph() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="square" strokeLinejoin="miter" aria-hidden="true">
      <path d="M4 5h16v11H9l-5 4V5Z" />
      <path d="M8.5 9.5h7M8.5 12.5h4" />
    </svg>
  );
}

function DeskGlyph() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="square" strokeLinejoin="miter" aria-hidden="true">
      <rect x="3.5" y="5.5" width="17" height="13" />
      <path d="M3.5 10.5h17M8.5 14.5h3M15.5 14.5h2" />
    </svg>
  );
}

function NudgeGlyph() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="square" strokeLinejoin="miter" aria-hidden="true">
      <path d="M12 3.5v4M12 16.5v4M3.5 12h4M16.5 12h4M6 6l2.5 2.5M15.5 15.5 18 18" />
    </svg>
  );
}

// HomeSky's bottom-right Keeper is larger (104–160px), so fan wider up-and-left
// into the open arrival sky while clearing the right edge and bottom Search bar.
const SKY_LEFT_ANGLES = [-90, -126, -162, -194];
const SKY_LEFT_RADIUS = 136;

function radialOffset(index: number, count: number, direction: RadialDirection): { dx: number; dy: number } {
  if (direction === "sky-left") {
    const deg =
      count <= 1
        ? -135
        : count === 2
          ? [-108, -168][index] ?? -135
          : count === 3
            ? [-96, -142, -188][index] ?? -142
            : SKY_LEFT_ANGLES[index] ?? -142;
    const rad = (deg * Math.PI) / 180;
    return {
      dx: Math.round(Math.cos(rad) * SKY_LEFT_RADIUS),
      dy: Math.round(Math.sin(rad) * SKY_LEFT_RADIUS),
    };
  }
  if (direction === "float-right" || direction === "float-left") {
    const deg =
      count <= 1
        ? -135
        : count === 2
          ? [-96, -168][index] ?? -135
          : count === 3
            ? [-84, -142, -198][index] ?? -142
            : FLOAT_RIGHT_ANGLES[index] ?? -142;
    const rad = (deg * Math.PI) / 180;
    const dx = Math.round(Math.cos(rad) * FLOAT_RADIUS);
    const dy = Math.round(Math.sin(rad) * FLOAT_RADIUS);
    return { dx: direction === "float-left" ? -dx : dx, dy };
  }
  const { radius, startDeg, endDeg } = DESKTOP_ARC[direction];
  const t = count <= 1 ? 0.5 : index / (count - 1);
  const rad = ((startDeg + (endDeg - startDeg) * t) * Math.PI) / 180;
  return {
    dx: Math.round(Math.cos(rad) * radius),
    dy: Math.round(Math.sin(rad) * radius),
  };
}

export function KeeperRadialMenu({
  open,
  direction,
  hushed,
  canAsk,
  canTicket,
  canDesk,
  canPoke,
  onToggleHush,
  onAsk,
  onTicket,
  onDesk,
  onPoke,
  onClose,
  triggerRef,
}: {
  open: boolean;
  direction: RadialDirection;
  hushed: boolean;
  canAsk: boolean;
  canTicket: boolean;
  canDesk: boolean;
  canPoke: boolean;
  onToggleHush: () => void;
  onAsk: () => void;
  onTicket: () => void;
  onDesk: () => void;
  onPoke: () => void;
  onClose: () => void;
  triggerRef: RefObject<HTMLElement | null>;
}) {
  const menuRef = useRef<HTMLDivElement>(null);
  const [firingId, setFiringId] = useState<string | null>(null);
  const fireTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const { launched: ticketSent, launchThen: launchTicketThen } = useSendPulse();

  useEffect(() => {
    if (!open) {
      if (fireTimerRef.current !== null) {
        clearTimeout(fireTimerRef.current);
        fireTimerRef.current = null;
      }
      setFiringId(null);
    }
  }, [open]);

  useEffect(() => {
    return () => {
      if (fireTimerRef.current !== null) clearTimeout(fireTimerRef.current);
    };
  }, []);

  const triggerItem = (item: RadialItem) => {
    if (item.id === "ticket") {
      launchTicketThen(item.onSelect);
      return;
    }
    if (fireTimerRef.current !== null) {
      clearTimeout(fireTimerRef.current);
      fireTimerRef.current = null;
    }
    let reduced = false;
    try {
      reduced = isReducedMotion();
    } catch {
      reduced = false;
    }
    const wait = handoffDelayMs(160, reduced);
    if (wait === 0) {
      item.onSelect();
      return;
    }
    setFiringId(item.id);
    fireTimerRef.current = setTimeout(() => {
      fireTimerRef.current = null;
      setFiringId(null);
      item.onSelect();
    }, wait);
  };

  const items: RadialItem[] = [
    {
      id: "hush",
      label: hushed ? VOICE.radialSpeak : VOICE.radialQuiet,
      icon: <KeeperQuietGlyph hushed={hushed} size={16} />,
      active: hushed,
      onSelect: onToggleHush,
    },
  ];
  if (canAsk) {
    items.push({ id: "ask", label: VOICE.radialAsk, icon: <AskGlyph />, onSelect: onAsk });
  }
  if (canTicket) {
    items.push({
      id: "ticket",
      label: VOICE.radialTicket,
      icon: <PaperPlaneGlyph size={15} />,
      onSelect: onTicket,
    });
  }
  if (canDesk) {
    items.push({ id: "desk", label: VOICE.radialDesk, icon: <DeskGlyph />, onSelect: onDesk });
  } else if (canPoke && !hushed) {
    items.push({ id: "poke", label: VOICE.radialPoke, icon: <NudgeGlyph />, onSelect: onPoke });
  }

  useEffect(() => {
    if (!open) return;
    const onPointerDown = (event: PointerEvent) => {
      const target = event.target as Node | null;
      if (!target) return;
      if (menuRef.current?.contains(target)) return;
      if (triggerRef.current?.contains(target)) return;
      onClose();
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.preventDefault();
        onClose();
        triggerRef.current?.focus();
        return;
      }
      if (!menuRef.current) return;
      const buttons = [...menuRef.current.querySelectorAll<HTMLButtonElement>('[role="menuitem"]')];
      if (!buttons.length) return;
      const active = document.activeElement as HTMLButtonElement | null;
      const current = active ? buttons.indexOf(active) : -1;
      if (event.key === "ArrowDown" || event.key === "ArrowRight") {
        event.preventDefault();
        const next = current < 0 ? 0 : (current + 1) % buttons.length;
        buttons[next]?.focus();
      } else if (event.key === "ArrowUp" || event.key === "ArrowLeft") {
        event.preventDefault();
        const prev = current < 0 ? buttons.length - 1 : (current - 1 + buttons.length) % buttons.length;
        buttons[prev]?.focus();
      } else if (event.key === "Home") {
        event.preventDefault();
        buttons[0]?.focus();
      } else if (event.key === "End") {
        event.preventDefault();
        buttons[buttons.length - 1]?.focus();
      } else if (event.key === "Tab") {
        onClose();
      }
    };
    document.addEventListener("pointerdown", onPointerDown);
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("pointerdown", onPointerDown);
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [onClose, open, triggerRef]);

  return (
    <div
      ref={menuRef}
      className="ew-radial"
      role="menu"
      aria-label={VOICE.radialLabel}
      aria-hidden={!open || undefined}
      data-open={open || undefined}
      data-direction={direction}
      onPointerDown={(event) => event.stopPropagation()}
    >
      <span className="ew-radial-ring" aria-hidden="true" />
      {items.map((item, index) => {
        const { dx, dy } = radialOffset(index, items.length, direction);
        return (
          <button
            key={item.id}
            type="button"
            role="menuitem"
            className={item.id === "ticket" ? "ew-radial-item ew-send-moment" : "ew-radial-item"}
            data-item={item.id}
            data-active={item.active || undefined}
            data-firing={firingId === item.id ? "true" : undefined}
            data-sent={item.id === "ticket" && ticketSent ? "true" : undefined}
            tabIndex={open ? 0 : -1}
            style={
              {
                "--rx": `${dx}px`,
                "--ry": `${dy}px`,
                "--ri": index,
              } as CSSProperties
            }
            onClick={(event) => {
              event.stopPropagation();
              triggerItem(item);
            }}
          >
            <span className="ew-radial-btn" aria-hidden="true">
              {item.icon}
            </span>
            <span className="ew-radial-label">{item.label}</span>
          </button>
        );
      })}
    </div>
  );
}
