import { useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import type { ReactNode } from "react";

const FOCUSABLE =
  'button:not([disabled]), input:not([disabled]), [href], [tabindex]:not([tabindex="-1"])';

/**
 * A modal layer above the home: Atlas, a country, the Passport. Owns the
 * dialog contract — role and label, focus moves in, Tab stays inside, Esc
 * closes, focus returns to whatever opened it. Callers only supply content.
 */
export function Sheet({
  children,
  close,
  label,
  hideClose,
  focusContainerOnOpen = false,
  className = "",
  dataHallCountry,
  dataHallLanguage,
}: {
  className?: string;
  dataHallCountry?: string;
  dataHallLanguage?: string | null;
  children: ReactNode;
  close: () => void;
  label: string;
  /** Atlas is a tab destination now — the tabs dismiss it, so it needs no ×. */
  hideClose?: boolean;
  /** Keep the keyboard closed when the first control is a search field. */
  focusContainerOnOpen?: boolean;
}) {
  const dialogRef = useRef<HTMLDivElement>(null);
  // The sheet lives on <body>, beside the dock and the band. Inside the page
  // it took the page's (animated, so transformed) wrapper as its containing
  // block: it opened one header too low, scrolled with the Hall, and the
  // room's light layer drew over it. The first render stays in place for the
  // server; the portal takes over on the client.
  const [host, setHost] = useState<HTMLElement | null>(null);
  useEffect(() => setHost(document.body), []);
  const triggerRef = useRef<HTMLElement | null>(null);
  const closeRef = useRef(close);
  closeRef.current = close;
  if (!triggerRef.current && typeof document !== "undefined") {
    triggerRef.current =
      document.activeElement instanceof HTMLElement
        ? document.activeElement
        : null;
  }
  useEffect(() => {
    if (!triggerRef.current && document.activeElement instanceof HTMLElement) {
      triggerRef.current = document.activeElement;
    }
    const focusTimer = window.setTimeout(() => {
      const dialog = dialogRef.current;
      if (!dialog || dialog.contains(document.activeElement)) return;
      if (focusContainerOnOpen) {
        dialog.focus({ preventScroll: true });
      } else {
        (dialog.querySelector<HTMLElement>(FOCUSABLE) ?? dialog).focus();
      }
    }, 0);
    const key = (event: KeyboardEvent) => {
      if (event.key === "Escape") closeRef.current();
    };
    window.addEventListener("keydown", key);
    return () => {
      window.clearTimeout(focusTimer);
      window.removeEventListener("keydown", key);
      triggerRef.current?.focus();
    };
  }, [focusContainerOnOpen]);
  const trapFocus = (event: React.KeyboardEvent<HTMLDivElement>) => {
    if (event.key !== "Tab") return;
    const focusable = Array.from(
      event.currentTarget.querySelectorAll<HTMLElement>(
        FOCUSABLE
      )
    ).filter((element) => !element.hasAttribute("hidden"));
    if (!focusable.length) {
      event.preventDefault();
      event.currentTarget.focus();
      return;
    }
    const first = focusable[0]!;
    const last = focusable[focusable.length - 1]!;
    if (document.activeElement === event.currentTarget) {
      event.preventDefault();
      (event.shiftKey ? last : first).focus();
    } else if (event.shiftKey && document.activeElement === first) {
      event.preventDefault();
      last.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first.focus();
    }
  };
  const sheet = (
    <div
      className={`rp-overlay ${className}`}
      data-hall-country={dataHallCountry}
      data-hall-language={dataHallLanguage ?? undefined}
      role="dialog"
      aria-modal="true"
      aria-label={label}
    >
      <div
        ref={dialogRef}
        className="rp-overlay-inner"
        tabIndex={-1}
        onKeyDown={trapFocus}
      >
        {children}
        {!hideClose ? (
          <button
            type="button"
            className="rp-close"
            onClick={close}
            aria-label={`Close ${label}`}
          >
            ×
          </button>
        ) : null}
      </div>
    </div>
  );
  return host ? createPortal(sheet, host) : sheet;
}
