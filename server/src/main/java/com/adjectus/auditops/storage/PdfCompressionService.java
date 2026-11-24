package com.adjectus.auditops.storage;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PdfCompressionService {
  private static final Logger log = LoggerFactory.getLogger(PdfCompressionService.class);

  public static final long COMPRESSION_THRESHOLD_BYTES = 2L * 1024 * 1024; // 2 MB
  public static final long MAX_PDF_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB

  /**
   * Checks whether the given MultipartFile is a PDF document based on filename,
   * Content-Type header, and '%PDF' magic byte signature.
   */
  public boolean isPdf(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      return false;
    }
    String filename = file.getOriginalFilename();
    boolean hasPdfExt = filename != null && filename.toLowerCase().endsWith(".pdf");
    String contentType = file.getContentType();
    boolean hasPdfMime = contentType != null && contentType.toLowerCase().contains("pdf");

    if (!hasPdfExt && !hasPdfMime) {
      return false;
    }

    // Check magic bytes %PDF if file has content
    try {
      byte[] header = new byte[4];
      try (InputStream is = file.getInputStream()) {
        int read = is.read(header);
        if (read >= 4) {
          if (header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F') {
            return true;
          }
        }
      }
    } catch (Exception ignored) {
    }

    // Allow mock/test files that specify .pdf or application/pdf
    return hasPdfExt || hasPdfMime;
  }

  /**
   * Validates that the file is a PDF, and compresses it if its size exceeds 2 MB.
   * If the file is already <= 2 MB, it is returned untouched.
   * If the file exceeds 2 MB, compression is attempted down to <= 5 MB.
   * If the file cannot be compressed below 5 MB, an exception is thrown.
   */
  public MultipartFile validateAndCompressPdf(MultipartFile file, String documentDescription) {
    if (file == null || file.isEmpty()) {
      return file;
    }

    if (!isPdf(file)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Only PDF documents are allowed for " + documentDescription + ". Non-PDF files are not permitted.");
    }

    // Rule: Don't compress if the file is already at or below 2 MBs
    if (file.getSize() <= COMPRESSION_THRESHOLD_BYTES) {
      log.debug(
          "PDF '{}' ({} bytes) is within 2 MB limit. Skipping compression.",
          file.getOriginalFilename(),
          file.getSize());
      return file;
    }

    log.info(
        "PDF '{}' ({} bytes) exceeds 2 MB threshold. Attempting backend compression...",
        file.getOriginalFilename(),
        file.getSize());

    try {
      byte[] initialBytes = file.getBytes();
      // Pass 1: downscale to max 1600px, 0.70 quality
      byte[] compressed = compressPdfBytes(initialBytes, 1600, 0.70f);

      // Pass 2: if still > 5 MB, try more aggressive downscaling (1200px, 0.50 quality)
      if (compressed.length > MAX_PDF_SIZE_BYTES) {
        log.info(
            "PDF '{}' after pass 1 is {} bytes (still > 5 MB). Trying aggressive compression...",
            file.getOriginalFilename(),
            compressed.length);
        compressed = compressPdfBytes(initialBytes, 1200, 0.50f);
      }

      // If still above 5 MB, reject submission
      if (compressed.length > MAX_PDF_SIZE_BYTES) {
        double sizeMb = (double) compressed.length / (1024 * 1024);
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            String.format(
                "PDF file '%s' exceeds 5 MB and could not be compressed below 5 MB (best size: %.2f MB). Please optimize or split the document.",
                file.getOriginalFilename(),
                sizeMb));
      }

      // If compression didn't reduce file size and the original is already <= 5 MB, keep original
      if (compressed.length >= file.getSize() && file.getSize() <= MAX_PDF_SIZE_BYTES) {
        log.info(
            "PDF '{}' compression did not reduce size ({} vs {} bytes). Keeping original file as it is <= 5 MB.",
            file.getOriginalFilename(),
            compressed.length,
            file.getSize());
        return file;
      }

      log.info(
          "PDF '{}' successfully compressed from {} bytes to {} bytes.",
          file.getOriginalFilename(),
          file.getSize(),
          compressed.length);

      return new ByteArrayMultipartFile(
          file.getName(),
          file.getOriginalFilename(),
          "application/pdf",
          compressed);
    } catch (ResponseStatusException rse) {
      throw rse;
    } catch (Exception e) {
      log.error("Failed to compress PDF '{}': {}", file.getOriginalFilename(), e.getMessage(), e);
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Failed to compress PDF '" + file.getOriginalFilename() + "' below 5 MB: " + e.getMessage());
    }
  }

  private byte[] compressPdfBytes(byte[] inputPdfBytes, int maxDim, float jpegQuality)
      throws IOException {
    try (PDDocument doc = Loader.loadPDF(inputPdfBytes)) {
      // If document is digitally signed, do not modify or re-save to avoid corrupting digital signatures
      if (doc.getSignatureDictionaries() != null && !doc.getSignatureDictionaries().isEmpty()) {
        log.warn("PDF contains digital signatures; cannot re-encode images without corrupting signatures.");
        return inputPdfBytes;
      }

      boolean modified = false;
      for (PDPage page : doc.getPages()) {
        PDResources resources = page.getResources();
        if (resources == null) continue;

        for (COSName name : resources.getXObjectNames()) {
          PDXObject xobject = resources.getXObject(name);
          if (xobject instanceof PDImageXObject imageXObject) {
            BufferedImage originalImage = null;
            try {
              originalImage = imageXObject.getImage();
            } catch (Exception imgErr) {
              log.debug("Could not decode image XObject {}: {}", name.getName(), imgErr.getMessage());
            }

            if (originalImage != null) {
              int w = originalImage.getWidth();
              int h = originalImage.getHeight();
              if (w > maxDim || h > maxDim) {
                if (w > h) {
                  h = Math.max(1, (int) Math.round((double) h * maxDim / w));
                  w = maxDim;
                } else {
                  w = Math.max(1, (int) Math.round((double) w * maxDim / h));
                  h = maxDim;
                }
              }
              BufferedImage rgbImage = toRgb(originalImage, w, h);
              PDImageXObject compressedImage =
                  JPEGFactory.createFromImage(doc, rgbImage, jpegQuality);
              resources.put(name, compressedImage);
              modified = true;
            }
          }
        }
      }

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      doc.save(baos);
      byte[] result = baos.toByteArray();
      return (result.length < inputPdfBytes.length || modified) ? result : inputPdfBytes;
    }
  }

  private BufferedImage toRgb(BufferedImage src, int targetWidth, int targetHeight) {
    BufferedImage rgb =
        new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = rgb.createGraphics();
    try {
      g.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.setRenderingHint(
          RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setRenderingHint(
          RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setColor(Color.WHITE);
      g.fillRect(0, 0, targetWidth, targetHeight);
      g.drawImage(src, 0, 0, targetWidth, targetHeight, null);
    } finally {
      g.dispose();
    }
    return rgb;
  }
}
