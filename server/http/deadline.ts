export class DeadlineExceeded extends Error {
  constructor() {
    super("Request deadline exceeded");
    this.name = "TimeoutError";
  }
}

export function createDeadline(timeoutMs: number) {
  let expired = false;
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<never>((_, reject) => {
    timer = setTimeout(() => {
      expired = true;
      reject(new DeadlineExceeded());
    }, timeoutMs);
  });

  return {
    wait<T>(result: Promise<T>) {
      return Promise.race([result, timeout]);
    },
    response(result: Promise<Response>) {
      // A fetch can return headers after the caller has stopped waiting.
      // Discard its body as soon as it becomes available.
      return Promise.race([result.then((response) => {
        if (expired) void response.body?.cancel().catch(() => {});
        return response;
      }), timeout]);
    },
    close() {
      clearTimeout(timer);
    },
  };
}
