/** Durations of a `Server-Timing` header, such as `queue;dur=12.6, engine;dur=3`, by name; empty without a header. */
export const serverTimings = (header) => Object.fromEntries((header ?? '').split(',')
  .map((entry) => entry.trim().split(';dur='))
  .filter(([name, duration]) => name && duration)
  .map(([name, duration]) => [name, Number.parseFloat(duration)]));
