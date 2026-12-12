import { forwardRef } from "react";
import type { ButtonHTMLAttributes, ReactNode } from "react";

/**
 * The header's framed square control (Search, Settings). One frame, one size,
 * one set of states, so the buttons cannot drift apart. `aria-label` is
 * required because the icon has no text. `label` is an optional visible word
 * shown on wide screens and hidden on phones, where it is icon-only.
 */
export type IconButtonProps = Omit<ButtonHTMLAttributes<HTMLButtonElement>, "children" | "aria-label"> & {
  "aria-label": string;
  icon: ReactNode;
  label?: string;
};

export const IconButton = forwardRef<HTMLButtonElement, IconButtonProps>(function IconButton(
  { icon, label, className, type = "button", title, ...rest },
  ref,
) {
  return (
    <button
      ref={ref}
      type={type}
      className={["ew-iconbtn", className ?? ""].filter(Boolean).join(" ")}
      title={title ?? rest["aria-label"]}
      {...rest}
    >
      {icon}
      {label ? <span className="ew-iconbtn-label">{label}</span> : null}
    </button>
  );
});
