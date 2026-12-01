import sharp, { type Metadata, type OutputInfo } from 'sharp';
import { AppError } from '../../lib/http-error.js';

/** Long side of the sanitized original (px). */
export const MAX_IMAGE_DIMENSION = 1600;
/** Long side of the thumbnail (px). */
export const THUMB_DIMENSION = 480;
export const JPEG_QUALITY = 85;
export const THUMB_JPEG_QUALITY = 80;

export type DetectedImageType = 'jpeg' | 'png' | 'webp';

export interface SanitizedImage {
  readonly buffer: Buffer;
  readonly width: number;
  readonly height: number;
  readonly bytes: number;
  readonly thumbBuffer: Buffer;
  readonly thumbWidth: number;
  readonly thumbHeight: number;
}

/**
 * Detects the REAL image type from magic bytes. `Content-Type` headers and the
 * file extension are never trusted (uploads are presigned but not validated by
 * the storage server).
 */
export function detectImageType(buffer: Buffer): DetectedImageType | null {
  if (buffer.length >= 3 && buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff) {
    return 'jpeg';
  }
  if (
    buffer.length >= 8 &&
    buffer[0] === 0x89 &&
    buffer[1] === 0x50 &&
    buffer[2] === 0x4e &&
    buffer[3] === 0x47 &&
    buffer[4] === 0x0d &&
    buffer[5] === 0x0a &&
    buffer[6] === 0x1a &&
    buffer[7] === 0x0a
  ) {
    return 'png';
  }
  if (
    buffer.length >= 12 &&
    buffer.toString('ascii', 0, 4) === 'RIFF' &&
    buffer.toString('ascii', 8, 12) === 'WEBP'
  ) {
    return 'webp';
  }
  return null;
}

export function assertRealImage(buffer: Buffer): DetectedImageType {
  const type = detectImageType(buffer);
  if (type === null) {
    throw new AppError(
      'INVALID_IMAGE',
      'The uploaded file is not a valid JPEG, PNG or WebP image.',
    );
  }
  return type;
}

/**
 * EXIF-orient, resize to at most 1600 px on the long side, re-encode to JPEG 85
 * WITHOUT metadata (sharp drops metadata unless `withMetadata()` is used) and
 * build the 480 px thumbnail. Animated/multi-page inputs are flattened.
 */
export async function sanitizeImage(input: Buffer): Promise<SanitizedImage> {
  assertRealImage(input);

  let original: { data: Buffer; info: OutputInfo };
  try {
    original = await sharp(input, { failOn: 'error', animated: false })
      .rotate()
      .resize({
        width: MAX_IMAGE_DIMENSION,
        height: MAX_IMAGE_DIMENSION,
        fit: 'inside',
        withoutEnlargement: true,
      })
      .jpeg({ quality: JPEG_QUALITY, mozjpeg: true })
      .toBuffer({ resolveWithObject: true });
  } catch (error) {
    throw new AppError('INVALID_IMAGE', 'The uploaded image could not be decoded.', {
      cause: error,
    });
  }

  let thumb: { data: Buffer; info: OutputInfo };
  try {
    thumb = await sharp(original.data, { failOn: 'error' })
      .resize({ width: THUMB_DIMENSION, height: THUMB_DIMENSION, fit: 'inside' })
      .jpeg({ quality: THUMB_JPEG_QUALITY, mozjpeg: true })
      .toBuffer({ resolveWithObject: true });
  } catch (error) {
    throw new AppError('INVALID_IMAGE', 'The thumbnail could not be generated.', {
      cause: error,
    });
  }

  return {
    buffer: original.data,
    width: original.info.width,
    height: original.info.height,
    bytes: original.data.byteLength,
    thumbBuffer: thumb.data,
    thumbWidth: thumb.info.width,
    thumbHeight: thumb.info.height,
  };
}

/** Reads metadata without keeping it (used by tests/runbooks). */
export async function readImageMetadata(buffer: Buffer): Promise<Metadata> {
  return sharp(buffer).metadata();
}
