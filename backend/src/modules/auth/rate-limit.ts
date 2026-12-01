/**
 * In-memory sliding-window rate limiter (D2).
 *
 * Limits are per key with a 60 s window: login `login:<ip>:<email>`,
 * register `register:<ip>`, Google sign-in `google:<ip>` — 10 attempts each.
 * This state lives in the process: it does not survive restarts and is NOT
 * shared across replicas. Scale-out deployments must move to Redis (or
 * another shared store) — see backend/README.md ("Authentication (D2)").
 */

export interface RateLimitDecision {
  readonly allowed: boolean;
  /** Seconds until the oldest recorded attempt leaves the window. */
  readonly retryAfterSeconds: number;
}

export interface RateLimiter {
  /**
   * Checks whether one more attempt would be allowed **without recording
   * it**. Use for flows that should only count failures (login).
   */
  check(key: string): RateLimitDecision;
  /** Records an attempt for the key. */
  record(key: string): void;
  /** `check` + `record` combined: counts every call (register, Google). */
  hit(key: string): RateLimitDecision;
  /** Drops every recorded attempt. Intended for tests. */
  reset(): void;
}

export interface RateLimiterOptions {
  /** Maximum attempts per window. Default 10. */
  readonly max?: number;
  /** Window length in milliseconds. Default 60 000. */
  readonly windowMs?: number;
  /** Injectable clock for tests. */
  readonly now?: () => number;
}

export const DEFAULT_RATE_LIMIT_MAX = 10;
export const DEFAULT_RATE_LIMIT_WINDOW_MS = 60_000;

interface KeyState {
  readonly attempts: number[];
}

export function createRateLimiter(options: RateLimiterOptions = {}): RateLimiter {
  const max = options.max ?? DEFAULT_RATE_LIMIT_MAX;
  const windowMs = options.windowMs ?? DEFAULT_RATE_LIMIT_WINDOW_MS;
  const now = options.now ?? (() => Date.now());
  const states = new Map<string, KeyState>();

  /** Removes expired attempts; returns the still-live timestamps for `key`. */
  function prune(key: string, currentTime: number): number[] {
    const cutoff = currentTime - windowMs;
    for (const [existingKey, state] of states) {
      const live = state.attempts.filter((timestamp) => timestamp > cutoff);
      if (live.length === 0) {
        states.delete(existingKey);
      } else {
        states.set(existingKey, { attempts: live });
      }
    }
    return states.get(key)?.attempts ?? [];
  }

  function decision(attempts: readonly number[], currentTime: number): RateLimitDecision {
    if (attempts.length < max) {
      return { allowed: true, retryAfterSeconds: 0 };
    }
    const oldest = Math.min(...attempts);
    const retryAfterSeconds = Math.max(1, Math.ceil((oldest + windowMs - currentTime) / 1000));
    return { allowed: false, retryAfterSeconds };
  }

  return {
    check(key) {
      return decision(prune(key, now()), now());
    },

    record(key) {
      const currentTime = now();
      const attempts = prune(key, currentTime);
      attempts.push(currentTime);
      states.set(key, { attempts });
    },

    hit(key) {
      const currentTime = now();
      const attempts = prune(key, currentTime);
      const result = decision(attempts, currentTime);
      if (result.allowed) {
        attempts.push(currentTime);
        states.set(key, { attempts });
      }
      return result;
    },

    reset() {
      states.clear();
    },
  };
}

let shared: RateLimiter | undefined;

/**
 * Process-wide limiter used by the default (production) auth router.
 * Tests inject their own instance via `createApp` deps instead.
 */
export function sharedRateLimiter(): RateLimiter {
  shared ??= createRateLimiter();
  return shared;
}
