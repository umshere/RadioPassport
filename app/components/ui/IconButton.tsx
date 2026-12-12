import { forwardRef } from "react";
import type { ButtonHTMLAttributes, ReactNode } from "react";

/**
 * The header's framed square control (Search, Settings). One frame, one size,
 * one set of states, so the buttons cannot drift apart. `aria-label` is
 * required because the icon has no text. `label` is an optional visible word
 * shown on wide screens and hidden on phones, where it is icon-only. `badge`
 * is a small count: inline after the label on wide screens, tucked in the
 * corner of the square on phones. `strong` gives the primary button (Passport)
 * its brighter frame on wide screens.
 */
export type IconButtonProps = Omit<ButtonHTMLAttributes<HTMLButtonElement>, "children" | "aria-label"> & {
  "aria-label": string;
  icon: ReactNode;
  label?: string;
  badge?: string;
  strong?: boolean;
};

export const IconButton = forwardRef<HTMLButtonElement, IconButtonProps>(function IconButton(
  { icon, label, badge, strong, className, type = "button", title, ...rest },
  ref,
) {
  return (
    <button
      ref={ref}
      type={type}
      className={["ew-iconbtn", strong ? "ew-iconbtn--strong" : "", className ?? ""].filter(Boolean).join(" ")}
      title={title ?? rest["aria-label"]}
      {...rest}
    >
      {icon}
      {label ? <span className="ew-iconbtn-label">{label}</span> : null}
      {badge ? <b className="ew-iconbtn-badge">{badge}</b> : null}
    </button>
  );
});
