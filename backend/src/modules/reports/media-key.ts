import { AppError } from '../../lib/http-error.js';

/**
 * Report media keys are always `reports/{userId}/{uuid}.{ext}`. The same
 * validator guards uploads, report creation and the authenticated media proxy,
 * so a key can never escape the `reports/` namespace.
 */
export const REPORT_KEY_PREFIX = 'reports/';

const REPORT_KEY_PATTERN =
  /^reports\/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\/[A-Za-z0-9_-]+\.(?:jpe?g|png|webp)$/i;

export const ALLOWED_UPLOAD_TYPES = {
  'image/jpeg': 'jpg',
  'image/png': 'png',
  'image/webp': 'webp',
} as const;

export type UploadContentType = keyof typeof ALLOWED_UPLOAD_TYPES;

export function isUploadContentType(value: string): value is UploadContentType {
  return Object.prototype.hasOwnProperty.call(ALLOWED_UPLOAD_TYPES, value);
}

export function extensionForContentType(contentType: UploadContentType): string {
  return ALLOWED_UPLOAD_TYPES[contentType];
}

export function isValidReportKey(key: string): boolean {
  return REPORT_KEY_PATTERN.test(key);
}

/** Builds the deterministic 480 px thumbnail key: `foto.jpg` → `foto_thumb.jpg`. */
export function thumbKeyFor(imageKey: string): string {
  return imageKey.replace(/\.(?:jpe?g|png|webp)$/i, '_thumb.jpg');
}

/** Rejects malformed keys (400) and keys owned by another citizen (403). */
export function assertOwnedImageKey(key: string, userId: string): void {
  if (!isValidReportKey(key)) {
    throw new AppError(
      'INVALID_IMAGE_KEY',
      'imageKey must be a reports/{userId}/{uuid}.{jpg|png|webp} key.',
    );
  }
  if (!key.startsWith(`${REPORT_KEY_PREFIX}${userId}/`)) {
    throw new AppError('FORBIDDEN', 'The image key does not belong to the authenticated user.');
  }
}

/**
 * Decodes and validates the `{key}` wildcard of GET /v1/media/{key}.
 * Rejects traversal, absolute URLs, double-encoding and any prefix outside
 * `reports/`.
 */
export function decodeMediaKey(rawPath: string): string {
  let decoded: string;
  try {
    decoded = decodeURIComponent(rawPath);
  } catch {
    throw new AppError('INVALID_IMAGE_KEY', 'The media key is not valid.');
  }

  if (
    decoded.includes('%') ||
    decoded.includes('\\') ||
    decoded.includes('\u0000') ||
    decoded.startsWith('/') ||
    /^[a-z][a-z0-9+.-]*:\/\//i.test(decoded) ||
    decoded.split('/').some((segment) => segment === '.' || segment === '..')
  ) {
    throw new AppError('INVALID_IMAGE_KEY', 'The media key is not valid.');
  }

  if (!decoded.startsWith(REPORT_KEY_PREFIX) || !isValidReportKey(decoded)) {
    throw new AppError('INVALID_IMAGE_KEY', 'Media keys must start with reports/.');
  }

  return decoded;
}

/** Content type served for sanitized report objects. */
export function contentTypeForKey(key: string): string {
  if (/\.png$/i.test(key)) return 'image/png';
  if (/\.webp$/i.test(key)) return 'image/webp';
  return 'image/jpeg';
}
