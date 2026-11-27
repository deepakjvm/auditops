/**
 * Video compression and metadata validation utilities.
 * Handles client-side video duration validation (<= 1 minute / 60 seconds)
 * and compression (target: 720p HD, 30fps, ~2.5 Mbps, strictly <= 100 MB).
 */

export const MAX_VIDEO_DURATION_SECONDS = 60;
export const MAX_VIDEO_SIZE_MB = 100;
export const MAX_VIDEO_SIZE_BYTES = MAX_VIDEO_SIZE_MB * 1024 * 1024;

export interface VideoMetadata {
  duration: number; // in seconds
  width: number;
  height: number;
}

export interface VideoCompressionOptions {
  maxDurationSeconds?: number;
  maxSizeBytes?: number;
  targetWidth?: number;
  targetBitrate?: number; // bits per second
  onProgress?: (progressPercent: number, statusText: string) => void;
}

/**
 * Extracts metadata (duration, width, height) from a video file.
 */
export function getVideoMetadata(file: File): Promise<VideoMetadata> {
  return new Promise((resolve, reject) => {
    const video = document.createElement("video");
    video.preload = "metadata";
    video.muted = true;
    video.playsInline = true;

    const objectUrl = URL.createObjectURL(file);

    const cleanup = () => {
      URL.revokeObjectURL(objectUrl);
      video.removeAttribute("src");
      video.load();
    };

    video.onloadedmetadata = () => {
      let duration = video.duration;

      // Chrome sometimes reports duration as Infinity for WebM recordings
      if (!isFinite(duration)) {
        video.currentTime = 1e10;
        video.ontimeupdate = () => {
          video.ontimeupdate = null;
          const finalDuration = isFinite(video.duration) ? video.duration : 0;
          cleanup();
          resolve({
            duration: finalDuration,
            width: video.videoWidth || 1280,
            height: video.videoHeight || 720,
          });
        };
        return;
      }

      cleanup();
      resolve({
        duration: duration || 0,
        width: video.videoWidth || 1280,
        height: video.videoHeight || 720,
      });
    };

    video.onerror = () => {
      cleanup();
      reject(
        new Error(
          "Unable to read video file. Please check that this is a valid video.",
        ),
      );
    };

    video.src = objectUrl;
  });
}

/**
 * Validates whether the video duration conforms to the maximum 60 seconds (1 minute) constraint.
 */
export function validateVideoDuration(
  durationSeconds: number,
  maxSeconds = MAX_VIDEO_DURATION_SECONDS,
): { valid: boolean; message?: string } {
  // Allow a small 0.9s tolerance for camera recording timestamps (e.g. 60.4s)
  if (durationSeconds > maxSeconds + 0.9) {
    const formatted = durationSeconds.toFixed(1);
    return {
      valid: false,
      message: `Video length cannot exceed ${maxSeconds} seconds (selected video is ${formatted}s). Please trim or record a video of 1 minute (60 seconds) or less.`,
    };
  }
  return { valid: true };
}

/**
 * Validates whether the video file size conforms to the 100 MB hard limit.
 */
export function validateVideoFileSize(
  fileSizeBytes: number,
  maxMb = MAX_VIDEO_SIZE_MB,
): { valid: boolean; message?: string } {
  const maxBytes = maxMb * 1024 * 1024;
  if (fileSizeBytes > maxBytes) {
    const formatted = (fileSizeBytes / (1024 * 1024)).toFixed(1);
    return {
      valid: false,
      message: `Video size (${formatted} MB) exceeds the maximum allowed limit of ${maxMb} MB.`,
    };
  }
  return { valid: true };
}

// Singleton reference to FFmpeg instance
let ffmpegInstance: any = null;
let ffmpegLoadingPromise: Promise<any> | null = null;

async function getOrInitFFmpeg(
  onProgress?: (pct: number, status: string) => void,
): Promise<any> {
  if (ffmpegInstance && ffmpegInstance.loaded) {
    return ffmpegInstance;
  }
  if (ffmpegLoadingPromise) {
    return ffmpegLoadingPromise;
  }

  ffmpegLoadingPromise = (async () => {
    try {
      const { FFmpeg } = await import("@ffmpeg/ffmpeg");
      const { toBlobURL } = await import("@ffmpeg/util");

      const ffmpeg = new FFmpeg();

      onProgress?.(5, "Initializing video compressor engine...");

      // Load FFmpeg core wasm files from unpkg
      const coreVersion = "0.12.10";
      const baseURL = `https://unpkg.com/@ffmpeg/core@${coreVersion}/dist/esm`;

      await ffmpeg.load({
        coreURL: await toBlobURL(
          `${baseURL}/ffmpeg-core.js`,
          "text/javascript",
        ),
        wasmURL: await toBlobURL(
          `${baseURL}/ffmpeg-core.wasm`,
          "application/wasm",
        ),
      });

      ffmpegInstance = ffmpeg;
      return ffmpeg;
    } catch (err) {
      console.warn(
        "FFmpeg WASM failed to initialize, will fallback to Canvas/MediaRecorder transcode:",
        err,
      );
      ffmpegInstance = null;
      throw err;
    } finally {
      ffmpegLoadingPromise = null;
    }
  })();

  return ffmpegLoadingPromise;
}

/**
 * Canvas + MediaRecorder fallback video compression.
 * Works natively in all modern browsers without WebAssembly or external network requests.
 */
async function compressVideoWithMediaRecorder(
  file: File,
  metadata: VideoMetadata,
  onProgress?: (pct: number, status: string) => void,
): Promise<File> {
  return new Promise((resolve, reject) => {
    onProgress?.(10, "Preparing video transcoder...");

    const video = document.createElement("video");
    video.src = URL.createObjectURL(file);
    video.muted = true;
    video.playsInline = true;

    // Calculate dimensions scaled down to max 1280 on longer edge
    let width = metadata.width;
    let height = metadata.height;
    const maxDimension = 1280;

    if (width > maxDimension || height > maxDimension) {
      if (width >= height) {
        height = Math.round((height * maxDimension) / width);
        width = maxDimension;
      } else {
        width = Math.round((width * maxDimension) / height);
        height = maxDimension;
      }
    }
    // Canvas dimensions must be even
    width = width % 2 === 0 ? width : width - 1;
    height = height % 2 === 0 ? height : height - 1;

    const canvas = document.createElement("canvas");
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext("2d");

    if (!ctx) {
      URL.revokeObjectURL(video.src);
      reject(new Error("Unable to create canvas rendering context"));
      return;
    }

    video.onloadeddata = () => {
      try {
        const stream = canvas.captureStream(30);

        // Determine supported mime type
        const mimeType = MediaRecorder.isTypeSupported("video/webm;codecs=vp8")
          ? "video/webm;codecs=vp8"
          : MediaRecorder.isTypeSupported("video/webm")
            ? "video/webm"
            : MediaRecorder.isTypeSupported("video/mp4")
              ? "video/mp4"
              : "";

        const recorderOptions: MediaRecorderOptions = {
          videoBitsPerSecond: 2500000, // 2.5 Mbps
        };
        if (mimeType) {
          recorderOptions.mimeType = mimeType;
        }

        const recorder = new MediaRecorder(stream, recorderOptions);
        const chunks: Blob[] = [];

        recorder.ondataavailable = (e) => {
          if (e.data && e.data.size > 0) {
            chunks.push(e.data);
          }
        };

        recorder.onstop = () => {
          URL.revokeObjectURL(video.src);
          const finalMime = mimeType || "video/webm";
          const blob = new Blob(chunks, { type: finalMime });
          const baseName =
            file.name.substring(0, file.name.lastIndexOf(".")) || "qc_video";
          const ext = finalMime.includes("mp4") ? ".mp4" : ".webm";
          const compressedFile = new File(
            [blob],
            `${baseName}_compressed${ext}`,
            {
              type: finalMime,
            },
          );

          onProgress?.(100, "Compression complete!");
          resolve(compressedFile);
        };

        recorder.onerror = (e) => {
          URL.revokeObjectURL(video.src);
          reject(
            new Error(
              "MediaRecorder error during video compression: " + String(e),
            ),
          );
        };

        let animationFrameId: number;
        const drawFrame = () => {
          if (video.paused || video.ended) return;
          ctx.drawImage(video, 0, 0, width, height);

          if (metadata.duration > 0) {
            const pct = Math.min(
              95,
              Math.max(
                15,
                Math.round((video.currentTime / metadata.duration) * 85) + 10,
              ),
            );
            onProgress?.(pct, `Compressing video frames (${pct}%)...`);
          }

          animationFrameId = requestAnimationFrame(drawFrame);
        };

        video.onended = () => {
          cancelAnimationFrame(animationFrameId);
          setTimeout(() => {
            if (recorder.state === "recording") {
              recorder.stop();
            }
          }, 300);
        };

        recorder.start(100);
        video
          .play()
          .then(() => {
            drawFrame();
          })
          .catch((err) => {
            URL.revokeObjectURL(video.src);
            reject(err);
          });
      } catch (err) {
        URL.revokeObjectURL(video.src);
        reject(err);
      }
    };

    video.onerror = () => {
      URL.revokeObjectURL(video.src);
      reject(new Error("Failed to load video element for transcoding"));
    };
  });
}

/**
 * Compresses an uploaded video file to 720p HD, 30fps, target ~2.5 Mbps.
 * Results in ~9.5 MB for a 30s video. Strictly guarantees file <= 100 MB.
 */
export async function compressVideo(
  file: File,
  options?: VideoCompressionOptions,
): Promise<File> {
  const onProgress = options?.onProgress;

  // 1. Verify duration
  onProgress?.(5, "Inspecting video duration & resolution...");
  const metadata = await getVideoMetadata(file);

  const durationCheck = validateVideoDuration(metadata.duration);
  if (!durationCheck.valid) {
    throw new Error(durationCheck.message);
  }

  // 2. If the file is already small (e.g. <= 10MB) and <= 720p, we can keep it as is if under 100MB
  if (
    file.size <= 10 * 1024 * 1024 &&
    Math.max(metadata.width, metadata.height) <= 1280
  ) {
    onProgress?.(100, "Video is already optimized!");
    return file;
  }

  // 3. Attempt FFmpeg WebAssembly compression
  try {
    onProgress?.(10, "Loading compression engine...");
    const ffmpeg = await getOrInitFFmpeg(onProgress);
    const { fetchFile } = await import("@ffmpeg/util");

    onProgress?.(20, "Preparing video for encoding...");
    const inputExt = file.name.substring(file.name.lastIndexOf(".")) || ".mp4";
    const inputName = `input_${Date.now()}${inputExt}`;
    const outputName = `output_${Date.now()}.mp4`;

    const fileData = await fetchFile(file);
    await ffmpeg.writeFile(inputName, fileData);

    ffmpeg.on("progress", ({ progress }: { progress: number }) => {
      const pct = Math.min(95, Math.max(25, Math.round(progress * 70) + 25));
      onProgress?.(pct, `Compressing video (${pct}%)...`);
    });

    onProgress?.(25, "Compressing video (720p, 30fps)...");

    // Scale to max 1280 while preserving aspect ratio, H.264 ultrafast, 30fps, 2.5M bitrate
    await ffmpeg.exec([
      "-i",
      inputName,
      "-vf",
      "scale='if(gt(iw,ih),min(1280,iw),-2)':'if(gt(iw,ih),-2,min(1280,ih))'",
      "-r",
      "30",
      "-c:v",
      "libx264",
      "-preset",
      "ultrafast",
      "-crf",
      "28",
      "-b:v",
      "2500k",
      "-maxrate",
      "3000k",
      "-bufsize",
      "5000k",
      "-c:a",
      "aac",
      "-b:a",
      "128k",
      "-movflags",
      "+faststart",
      outputName,
    ]);

    const data = await ffmpeg.readFile(outputName);

    // Cleanup FFmpeg virtual FS
    try {
      await ffmpeg.deleteFile(inputName);
      await ffmpeg.deleteFile(outputName);
    } catch {
      // Ignore FS cleanup errors
    }

    const uint8 =
      data instanceof Uint8Array
        ? data
        : new TextEncoder().encode(String(data));
    const baseName =
      file.name.substring(0, file.name.lastIndexOf(".")) || "qc_video";
    const compressedFile = new File([uint8], `${baseName}_720p.mp4`, {
      type: "video/mp4",
    });

    // Hard ceiling check: <= 100 MB
    if (compressedFile.size > MAX_VIDEO_SIZE_BYTES) {
      throw new Error(
        `Compressed video is ${(compressedFile.size / (1024 * 1024)).toFixed(
          1,
        )} MB, which exceeds the 100 MB maximum limit.`,
      );
    }

    onProgress?.(100, "Video compressed successfully!");
    return compressedFile;
  } catch (ffmpegErr: any) {
    console.warn(
      "FFmpeg compression failed or unavailable. Falling back to native browser transcoder.",
      ffmpegErr,
    );

    // Fallback: Canvas + MediaRecorder
    try {
      onProgress?.(20, "Using native browser transcoder...");
      const fallbackFile = await compressVideoWithMediaRecorder(
        file,
        metadata,
        onProgress,
      );

      if (fallbackFile.size > MAX_VIDEO_SIZE_BYTES) {
        throw new Error(
          `Compressed video is ${(fallbackFile.size / (1024 * 1024)).toFixed(
            1,
          )} MB, which exceeds the 100 MB maximum limit.`,
        );
      }

      return fallbackFile;
    } catch (fallbackErr: any) {
      console.error("All video compression methods failed:", fallbackErr);

      // If original file is already <= 100 MB, we can use it with a notification
      if (file.size <= MAX_VIDEO_SIZE_BYTES) {
        onProgress?.(100, "Using original video (within 100 MB limit)");
        return file;
      }

      throw new Error(
        `Video compression failed and original video (${(
          file.size /
          (1024 * 1024)
        ).toFixed(
          1,
        )} MB) exceeds the 100 MB limit. Please select a smaller or shorter video.`,
      );
    }
  }
}
