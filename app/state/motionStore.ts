import { create } from "~/utils/zustand-lite";

export const MOTION_STORAGE_KEY = "elsewhere-motion-reduced";

export function readReducedMotion(value: string | null): boolean {
  return value === "1";
}

function readStored(): boolean {
  try {
    if (typeof window === "undefined") return false;
    const stored = window.localStorage.getItem(MOTION_STORAGE_KEY);
    return readReducedMotion(stored) || window.matchMedia?.("(prefers-reduced-motion: reduce)").matches === true;
  } catch {
    return false;
  }
}

function apply(reduced: boolean) {
  if (typeof document === "undefined") return;
  if (reduced) document.documentElement.setAttribute("data-motion", "reduced");
  else document.documentElement.removeAttribute("data-motion");
}

type MotionState = { reduced: boolean; setReduced: (reduced: boolean) => void };

export const useMotionStore = create<MotionState>((set) => ({
  reduced: readStored(),
  setReduced: (reduced) => {
    try {
      window.localStorage.setItem(MOTION_STORAGE_KEY, reduced ? "1" : "0");
    } catch { /* Keep the choice for this visit. */ }
    apply(reduced);
    set({ reduced: reduced || (typeof window !== "undefined" && window.matchMedia?.("(prefers-reduced-motion: reduce)").matches === true) });
  },
}));

export function isReducedMotion(): boolean {
  if (typeof window === "undefined") return false;
  return (typeof document !== "undefined" && document.documentElement.getAttribute("data-motion") === "reduced") ||
    window.matchMedia?.("(prefers-reduced-motion: reduce)").matches === true;
}

export const MOTION_BOOT_SCRIPT = `(function(){try{if(localStorage.getItem(${JSON.stringify(MOTION_STORAGE_KEY)})==="1")document.documentElement.setAttribute("data-motion","reduced")}catch(e){}})();`;
