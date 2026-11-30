package com.adjectus.auditops.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
  void testPdfValidation() {
    byte[] pdfHeader = "%PDF-1.4\n%test\n".getBytes();
    MockMultipartFile pdfFile =
        new MockMultipartFile("file", "document.pdf", "application/pdf", pdfHeader);
    assertThat(pdfCompressionService.isPdf(pdfFile)).isTrue();

    MockMultipartFile textFile =
        new MockMultipartFile("file", "notes.txt", "text/plain", "plain text".getBytes());
    assertThat(pdfCompressionService.isPdf(textFile)).isFalse();

    assertThatThrownBy(
            () ->
                pdfCompressionService.validateAndCompressPdf(
                    textFile, "brand commercial agreements"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Only PDF documents are allowed");
  }

  @Test
  void testPdfCompressionRanges() throws Exception {
    // 1. Under 2 MB - not compressed, returned untouched
    ByteArrayOutputStream baosSmall = new ByteArrayOutputStream();
    try (PDDocument doc = new PDDocument()) {
      doc.addPage(new PDPage());
      doc.save(baosSmall);
    }
    byte[] smallBytes = baosSmall.toByteArray();
    MockMultipartFile smallFile =
        new MockMultipartFile("file", "small.pdf", "application/pdf", smallBytes);
    MultipartFile smallResult =
        pdfCompressionService.validateAndCompressPdf(smallFile, "vendor agreements");
    assertThat(smallResult).isSameAs(smallFile);

    // 2. Over 2 MB - compressed
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (PDDocument doc = new PDDocument()) {
      PDPage page = new PDPage();
      doc.addPage(page);

      int width = 1400;
      int height = 1400;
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
    assertThat(pdfBytes.length).isGreaterThan(2 * 1024 * 1024);

    MockMultipartFile mediumFile =
        new MockMultipartFile("file", "medium-doc.pdf", "application/pdf", pdfBytes);
    MultipartFile compressed =
        pdfCompressionService.validateAndCompressPdf(mediumFile, "store sign-off copies");

    assertThat(compressed).isNotNull();
    assertThat(compressed.getSize()).isLessThanOrEqualTo(5 * 1024 * 1024);
  }
}
