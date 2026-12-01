/** Result of a dependency health probe used by `/readyz`. */
export interface ComponentCheck {
  readonly ok: boolean;
  readonly latencyMs: number;
  readonly error?: string;
}

export function toComponentHealth(check: ComponentCheck): {
  status: 'up' | 'down';
  latencyMs: number;
  error?: string;
} {
  return {
    status: check.ok ? 'up' : 'down',
    latencyMs: check.latencyMs,
    ...(check.error !== undefined ? { error: check.error } : {}),
  };
}

export function errorMessage(error: unknown): string {
  if (error instanceof Error) {
    return error.message;
  }
  return String(error);
}

/** Runs a probe and converts an unexpected rejection into a failed check. */
export async function safeCheck(probe: () => Promise<ComponentCheck>): Promise<ComponentCheck> {
  const startedAt = Date.now();
  try {
    return await probe();
  } catch (error) {
    return {
      ok: false,
      latencyMs: Date.now() - startedAt,
      error: errorMessage(error),
    };
  }
}
