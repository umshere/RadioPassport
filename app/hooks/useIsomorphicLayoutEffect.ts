import { useEffect, useLayoutEffect } from "react";

/** Run before paint in the browser without scheduling a layout effect during SSR. */
export const useIsomorphicLayoutEffect = typeof window === "undefined" ? useEffect : useLayoutEffect;
