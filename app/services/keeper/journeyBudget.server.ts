/**
 * The guard in front of any paid journey call. A shared, atomic counter is
 * required: without one (the default, and whenever it errors) nothing paid is
 * sent and the free rules answer. In-memory counters are per instance on
 * serverless, so they never qualify as that store.
 */
export type BudgetStore = {
  /** Atomically take `units` if at least that many remain; false otherwise. */
  reserve: (units: number) => Promise<boolean>;
};

/**
 * One reservation covers one paid request. It is never handed back here: a
 * timed-out call keeps its reservation until the store's owner reconciles it.
 */
export async function reservePaidCall(store: BudgetStore | null | undefined, units = 1): Promise<boolean> {
  if (!store) return false;
  try {
    return await store.reserve(units);
  } catch {
    return false;
  }
}
