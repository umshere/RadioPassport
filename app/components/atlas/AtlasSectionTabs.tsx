import { Link } from "@remix-run/react";

export type AtlasSection = "places" | "sounds" | "artists";

const SECTIONS: Array<{ id: AtlasSection; label: string; to: string }> = [
  { id: "places", label: "Places", to: "/atlas" },
  { id: "sounds", label: "Sounds", to: "/genres" },
  { id: "artists", label: "Artists", to: "/artists" },
];

/**
 * Unified Atlas section bar matching Android's Places / Sounds / Artists tabs.
 * Links directly to the existing standalone routes so back/refresh keep working.
 */
export function AtlasSectionTabs({ active }: { active: AtlasSection }) {
  return (
    <nav className="ew-atlas-sections" aria-label="Atlas sections">
      {SECTIONS.map((section) => {
        const isCurrent = section.id === active;
        return (
          <Link
            key={section.id}
            to={section.to}
            prefetch="intent"
            className={`ew-atlas-section-tab${isCurrent ? " is-active" : ""}`}
            aria-current={isCurrent ? "page" : undefined}
          >
            {section.label}
          </Link>
        );
      })}
    </nav>
  );
}
