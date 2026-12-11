/** Debounce a callback; caller should cancel during component teardown. */
export function debounce<T extends (...args: never[]) => void>(fn: T, delayMs: number) {
  let timer: ReturnType<typeof setTimeout> | undefined;
  const run = (...args: Parameters<T>) => {
    if (timer) clearTimeout(timer);
    timer = setTimeout(() => fn(...args), delayMs);
  };
  run.cancel = () => { if (timer) clearTimeout(timer); timer = undefined; };
  return run;
}
