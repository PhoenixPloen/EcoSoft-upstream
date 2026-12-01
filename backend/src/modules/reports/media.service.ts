import type { Readable } from 'node:stream';
import { AppError } from '../../lib/http-error.js';
import type { UploadContentType } from './media-key.js';
import type { StorageService, UploadTarget } from './storage.service.js';

export interface UploadsService {
  create(userId: string, input: { contentType: UploadContentType }): Promise<UploadTarget>;
}

export function createUploadsService(storage: StorageService): UploadsService {
  return {
    async create(userId, input) {
      return storage.createPresignedUpload({ userId, contentType: input.contentType });
    },
  };
}

export interface MediaObject {
  readonly stream: Readable;
  readonly contentLength: number;
  readonly contentType: string;
  readonly etag: string;
}

export interface MediaService {
  open(key: string): Promise<MediaObject | null>;
}

export function createMediaService(storage: StorageService): MediaService {
  return {
    async open(key) {
      const object = await storage.getStream(key);
      if (object === null) return null;
      if (!object.contentType.startsWith('image/')) {
        throw new AppError('INVALID_IMAGE', 'The stored object is not an image.');
      }
      return {
        stream: object.body,
        contentLength: object.contentLength,
        contentType: object.contentType,
        etag: object.etag,
      };
    },
  };
}
