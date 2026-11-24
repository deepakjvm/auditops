package com.adjectus.auditops.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Random;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

class PdfCompressionServiceTest {

  private PdfCompressionService pdfCompressionService;

  @BeforeEach
  void setUp() {
    pdfCompressionService = new PdfCompressionService();
  }

  @Test
  void testIsPdf_validPdf() {
    byte[] pdfHeader = "%PDF-1.4\n%test\n".getBytes();
    MockMultipartFile pdfFile =
        new MockMultipartFile("file", "document.pdf", "application/pdf", pdfHeader);
    assertThat(pdfCompressionService.isPdf(pdfFile)).isTrue();
  }

  @Test
  void testIsPdf_nonPdf() {
    byte[] textContent = "Hello World, this is a plain text file.".getBytes();
    MockMultipartFile textFile =
        new MockMultipartFile("file", "notes.txt", "text/plain", textContent);
    assertThat(pdfCompressionService.isPdf(textFile)).isFalse();
  }

  @Test
  void testValidateAndCompressPdf_rejectsNonPdf() {
    byte[] textContent = "not a pdf file content".getBytes();
    MockMultipartFile textFile =
        new MockMultipartFile("file", "image.png", "image/png", textContent);

    assertThatThrownBy(
            () ->
                pdfCompressionService.validateAndCompressPdf(
                    textFile, "brand commercial agreements"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Only PDF documents are allowed");
  }

  @Test
  void testValidateAndCompressPdf_under2MbNotCompressed() throws Exception {
    // A small valid PDF document under 2 MB
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (PDDocument doc = new PDDocument()) {
      doc.addPage(new PDPage());
      doc.save(baos);
    }
    byte[] pdfBytes = baos.toByteArray();
    assertThat(pdfBytes.length).isLessThan(2 * 1024 * 1024);

    MockMultipartFile file =
        new MockMultipartFile("file", "small.pdf", "application/pdf", pdfBytes);

    MultipartFile result =
        pdfCompressionService.validateAndCompressPdf(file, "vendor agreements");

    // Must be returned untouched (same instance and size)
    assertThat(result).isSameAs(file);
    assertThat(result.getSize()).isEqualTo(pdfBytes.length);
  }

  @Test
  void testValidateAndCompressPdf_between2MbAnd5MbCompresses() throws Exception {
    // Generate a PDF between 2 MB and 5 MB
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (PDDocument doc = new PDDocument()) {
      PDPage page = new PDPage();
      doc.addPage(page);

      int width = 1100;
      int height = 1100;
      BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
      Random rand = new Random(42);
      for (int x = 0; x < width; x++) {
        for (int y = 0; y < height; y++) {
          image.setRGB(x, y, rand.nextInt(0x01000000));
        }
      }
      PDImageXObject pdImage = LosslessFactory.createFromImage(doc, image);
      try (PDPageContentStream contentStream =
          new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.OVERWRITE, true)) {
        contentStream.drawImage(pdImage, 0, 0, 500, 500);
      }
      doc.save(baos);
    }

    byte[] pdfBytes = baos.toByteArray();
    assertThat(pdfBytes.length)
        .as("Test PDF should be > 2 MB")
        .isGreaterThan(2 * 1024 * 1024);

    MockMultipartFile mediumFile =
        new MockMultipartFile("file", "medium-doc.pdf", "application/pdf", pdfBytes);

    MultipartFile compressed =
        pdfCompressionService.validateAndCompressPdf(mediumFile, "store sign-off copies");

    assertThat(compressed).isNotNull();
    assertThat(compressed.getSize()).isLessThanOrEqualTo(5 * 1024 * 1024);
  }

  @Test
  void testValidateAndCompressPdf_compressesLargePdfWithImages() throws Exception {
    // Generate a PDF > 5 MB by embedding a large uncompressed bitmap with varied pixel data
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (PDDocument doc = new PDDocument()) {
      PDPage page = new PDPage();
      doc.addPage(page);

      int width = 1800;
      int height = 1800;
      BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
      Random rand = new Random(42);
      for (int x = 0; x < width; x++) {
        for (int y = 0; y < height; y++) {
          image.setRGB(x, y, rand.nextInt(0x01000000));
        }
      }

      PDImageXObject pdImage = LosslessFactory.createFromImage(doc, image);
      try (PDPageContentStream contentStream =
          new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.OVERWRITE, true)) {
        contentStream.drawImage(pdImage, 0, 0, 500, 500);
      }
      doc.save(baos);
    }

    byte[] largePdfBytes = baos.toByteArray();
    assertThat(largePdfBytes.length)
        .as("Generated test PDF must exceed 5 MB")
        .isGreaterThan(5 * 1024 * 1024);

    MockMultipartFile largeFile =
        new MockMultipartFile("file", "large-scanned-doc.pdf", "application/pdf", largePdfBytes);

    MultipartFile compressed =
        pdfCompressionService.validateAndCompressPdf(largeFile, "store sign-off copies");

    assertThat(compressed).isNotNull();
    assertThat(compressed.getSize()).isLessThanOrEqualTo(5 * 1024 * 1024);
    assertThat(compressed.getSize()).isLessThan(largePdfBytes.length);
  }
}
