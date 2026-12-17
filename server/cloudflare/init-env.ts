export const cfEnv: Record<string, string> = ((
  globalThis as Record<string, unknown>
).__CF_ENV__ ??= {}) as Record<string, string>;
