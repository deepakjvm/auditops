import imageCompression, { type Options as CompressionOptions } from "browser-image-compression";

/**
 * Maximum file upload limit in megabytes supported by the back-end (5 MB).
 */
export const MAX_FILE_UPLOAD_SIZE_MB = 5;
export const MAX_FILE_UPLOAD_SIZE_BYTES = MAX_FILE_UPLOAD_SIZE_MB * 1024 * 1024;

/**
 * Maximum raw PDF upload limit in megabytes allowed for backend compression (50 MB).
 */
export const MAX_RAW_PDF_UPLOAD_SIZE_MB = 50;
export const MAX_RAW_PDF_UPLOAD_SIZE_BYTES =
  MAX_RAW_PDF_UPLOAD_SIZE_MB * 1024 * 1024;

/**
 * Maximum compressed image target size in megabytes for the front-end (2 MB).
 * Images exceeding this limit will be compressed down to 2MB before upload.
 */
const parsedEnvLimit =
  typeof import.meta !== "undefined" && import.meta.env?.VITE_MAX_IMAGE_SIZE_MB
    ? Number(import.meta.env.VITE_MAX_IMAGE_SIZE_MB)
    : undefined;

export const COMPRESSED_IMAGE_MAX_SIZE_MB =
  parsedEnvLimit && !isNaN(parsedEnvLimit) && parsedEnvLimit > 0
    ? parsedEnvLimit
    : 2;

export const COMPRESSED_IMAGE_MAX_SIZE_BYTES =
  COMPRESSED_IMAGE_MAX_SIZE_MB * 1024 * 1024;

// Backward-compatible exports
export const DEFAULT_MAX_FILE_SIZE_MB = COMPRESSED_IMAGE_MAX_SIZE_MB;
export const DEFAULT_MAX_FILE_SIZE_BYTES = COMPRESSED_IMAGE_MAX_SIZE_BYTES;

export interface CompressImageOptions {
  /** Maximum file size in megabytes. Defaults to COMPRESSED_IMAGE_MAX_SIZE_MB (2MB). */
  maxSizeMB?: number;
  /** Maximum width or height of the compressed image. Defaults to 1920. */
  maxWidthOrHeight?: number;
  /** Whether to use web worker. Defaults to true. */
  useWebWorker?: boolean;
  /** Initial quality between 0 and 1. Defaults to 0.85. */
  initialQuality?: number;
  /** Progress callback function receiving percentage (0-100). */
  onProgress?: (progress: number) => void;
}

/**
 * Checks whether the given file is an image eligible for raster compression.
 * Vector formats (SVG) and animations (GIF) are excluded to preserve fidelity.
 */
export function isCompressibleImage(file: unknown): boolean {
  if (!file || !(file instanceof File)) {
    return false;
  }

  const type = file.type ? file.type.toLowerCase() : "";
  const name = file.name ? file.name.toLowerCase() : "";

  // Skip SVG vectors and animated GIFs
  if (type === "image/svg+xml" || name.endsWith(".svg")) {
    return false;
  }
  if (type === "image/gif" || name.endsWith(".gif")) {
    return false;
  }

  // Check MIME type
  if (type.startsWith("image/")) {
    return true;
  }

  // Check standard image file extensions
  return /\.(jpe?g|png|webp|bmp|heic|heif)$/i.test(name);
}

/**
 * Checks whether the given file is a PDF document.
 */
export function isPdfFile(file: unknown): boolean {
  if (!file || !(file instanceof File)) {
    return false;
  }
  const type = file.type ? file.type.toLowerCase() : "";
  const name = file.name ? file.name.toLowerCase() : "";
  return type === "application/pdf" || name.endsWith(".pdf");
}

/**
 * Validates whether a PDF file exceeds the maximum allowed file size (5MB).
 * Returns validity status and a user-facing warning message if exceeded.
 */
export function validatePdfFileSize(
  file: File,
  maxMb = MAX_FILE_UPLOAD_SIZE_MB
): { valid: boolean; message?: string } {
  if (isPdfFile(file) && file.size > maxMb * 1024 * 1024) {
    const sizeMb = (file.size / (1024 * 1024)).toFixed(1);
    return {
      valid: false,
      message: `PDF file "${file.name}" is ${sizeMb} MB, which exceeds the ${maxMb} MB maximum limit. Please upload a PDF file smaller than ${maxMb} MB.`,
    };
  }
  return { valid: true };
}

/**
 * Compresses an image using browser-image-compression ONLY if it exceeds the maximum size limit (2MB).
 * If the file is not an image or is already within the size limit, it returns the original file untouched.
 */
export async function compressImageIfNeeded(
  file: File,
  options?: CompressImageOptions
): Promise<File> {
  if (!isCompressibleImage(file)) {
    return file;
  }

  const maxSizeMB = options?.maxSizeMB ?? COMPRESSED_IMAGE_MAX_SIZE_MB;
  const maxSizeBytes = maxSizeMB * 1024 * 1024;

  // File is already within the allowed size limit (2MB)
  if (file.size <= maxSizeBytes) {
    return file;
  }

  const compressionOptions: CompressionOptions = {
    maxSizeMB,
    maxWidthOrHeight: options?.maxWidthOrHeight ?? 1920,
    useWebWorker: options?.useWebWorker ?? true,
    fileType: file.type || undefined,
    initialQuality: options?.initialQuality ?? 0.85,
    onProgress: options?.onProgress,
  };

  try {
    const compressedBlob = await imageCompression(file, compressionOptions);

    const compressedFile = new File([compressedBlob], file.name, {
      type: compressedBlob.type || file.type,
      lastModified: Date.now(),
    });

    // Safeguard: ensure compressed file is actually smaller than original
    return compressedFile.size < file.size ? compressedFile : file;
  } catch (error) {
    // If Web Worker failed (e.g. CSP restrictions), retry on the main thread
    if (compressionOptions.useWebWorker) {
      try {
        const compressedBlob = await imageCompression(file, {
          ...compressionOptions,
          useWebWorker: false,
        });

        const compressedFile = new File([compressedBlob], file.name, {
          type: compressedBlob.type || file.type,
          lastModified: Date.now(),
        });

        return compressedFile.size < file.size ? compressedFile : file;
      } catch (fallbackError) {
        console.warn(
          `[browser-image-compression] Main thread fallback failed for "${file.name}":`,
          fallbackError
        );
      }
    }

    console.warn(
      `[browser-image-compression] Could not compress image "${file.name}":`,
      error
    );
    return file;
  }
}

/**
 * Compresses multiple files in parallel if any exceed the application size limit.
 */
export async function compressFilesIfNeeded(
  files: File[],
  options?: CompressImageOptions
): Promise<File[]> {
  return Promise.all(files.map((file) => compressImageIfNeeded(file, options)));
}
