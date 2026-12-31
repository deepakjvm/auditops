package com.adjectus.auditops.audit;

import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse;
import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse.AuditBillingLineItem;
import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse.BrandBillingBreakdown;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
public class ClientBillingWorksheetService {

  private static final DateTimeFormatter AUDIT_DATE_FMT =
      DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

  private static final String[] FIXED_HEADERS = {
      "Description",
      "Bill Amount",
      "GSTIN",
      "PI NUMBER"
  };

  private static final String[] PER_PIECE_HEADERS = {
      "Description",
      "Scan count",
      "Agreed Rate",
      "Bill Amount",
      "GSTIN",
      "PI NUMBER"
  };

  public byte[] generateWorksheet(ClientBillingCalculationResponse data) throws IOException {
    try (XSSFWorkbook workbook = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      WorksheetStyles styles = new WorksheetStyles(workbook);
      buildWorksheet(workbook, data, styles);
      workbook.write(out);
      return out.toByteArray();
    }
  }

  public byte[] generateClientWorksheet(ClientBillingCalculationResponse data) throws IOException {
    try (XSSFWorkbook workbook = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      WorksheetStyles styles = new WorksheetStyles(workbook);
      buildClientWorksheet(workbook, data, styles);
      workbook.write(out);
      return out.toByteArray();
    }
  }

  private void buildClientWorksheet(
      XSSFWorkbook workbook, ClientBillingCalculationResponse data, WorksheetStyles styles) {
    Sheet sheet = workbook.createSheet("Billing for client");
    sheet.setDisplayGridlines(true);

    int maxCols = 19;
    int[] maxChars = new int[maxCols];
    for (int i = 0; i < maxCols; i++) {
      maxChars[i] = 12;
    }

    List<BrandBillingBreakdown> brands = data.brands() != null ? data.brands() : List.of();
    int rowIdx = 0;
    boolean firstTable = true;

    for (BrandBillingBreakdown brand : brands) {
      List<AuditBillingLineItem> audits = brand.audits() != null ? brand.audits() : List.of();
      if (audits.isEmpty()) {
        continue;
      }

      String commType = normalizeCommercialType(brand.commercialType());
      boolean isFixed = "fixed".equals(commType);
      boolean isMinFixed = "min-fixed-per-piece".equals(commType);
      boolean isSlab = "slab".equals(commType);
      boolean isMandays = "mandays".equals(commType);
      boolean isPerPiece =
          "per-piece".equals(commType)
              || "perpiece".equals(commType)
              || "fixed+per-piece".equals(commType);

      if (!isFixed && !isMinFixed && !isSlab && !isMandays && !isPerPiece) {
        throw new IllegalArgumentException(
            "Unsupported commercial type for client billing worksheet: " + brand.commercialType());
      }

      if (!firstTable) {
        rowIdx += 2;
      }
      firstTable = false;

      String[] headers;
      if (isFixed) {
        headers =
            new String[] {
              "Party code",
              "Party name",
              "State",
              "City",
              "Book qty",
              "Book value",
              "Physical qty",
              "Physical value",
              "Diff. in qty",
              "Diff. in value",
              "Audit date",
              "Status",
              "Metro"
            };
      } else if (isMinFixed) {
        headers =
            new String[] {
              "Party code",
              "Party name",
              "State",
              "City",
              "Book qty",
              "Book value",
              "Physical qty",
              "Physical value",
              "Diff. in qty",
              "Diff. in value",
              "Audit date",
              "Status",
              "Metro",
              "Minimum fixed",
              "Per-piece rate",
              "Base amount",
              "GST",
              "Amount after GST"
            };
      } else if (isSlab) {
        headers =
            new String[] {
              "Party code",
              "Party name",
              "State",
              "City",
              "Book qty",
              "Book value",
              "Physical qty",
              "Physical value",
              "Diff. in qty",
              "Diff. in value",
              "Audit date",
              "Status",
              "Metro",
              "Stock qty range",
              "Fixed rate",
              "Per-piece rate",
              "Base amount",
              "GST",
              "Amount after GST"
            };
      } else if (isMandays) {
        headers =
            new String[] {
              "Party code",
              "Party name",
              "State",
              "City",
              "Book qty",
              "Book value",
              "Physical qty",
              "Physical value",
              "Diff. in qty",
              "Diff. in value",
              "Audit date",
              "Status",
              "Fixed rate",
              "Mandays",
              "Base amount",
              "GST",
              "Amount after GST"
            };
      } else {
        headers =
            new String[] {
              "Party code",
              "Party name",
              "State",
              "City",
              "Book qty",
              "Book value",
              "Physical qty",
              "Physical value",
              "Diff. in qty",
              "Diff. in value",
              "Audit date",
              "Status",
              "Metro",
              "Per-piece rate",
              "Base amount",
              "GST",
              "Amount after GST"
            };
      }

      // Header row (bold, no background fill)
      Row headerRow = sheet.createRow(rowIdx++);
      headerRow.setHeightInPoints(22);
      for (int col = 0; col < headers.length; col++) {
        Cell cell = headerRow.createCell(col);
        cell.setCellValue(headers[col]);
        cell.setCellStyle(styles.boldTextCell);
        updateMaxChars(maxChars, col, headers[col]);
      }

      int firstDataRowNum = rowIdx + 1; // 1-based for Excel formula
      int baseAmountCol = -1;
      int afterGstCol = -1;

      for (AuditBillingLineItem audit : audits) {
        Row row = sheet.createRow(rowIdx++);
        int excelRowNum = rowIdx;
        int col = 0;

        setText(row, col++, audit.storeCode(), styles.textCell, maxChars);
        setText(row, col++, audit.storeName(), styles.textCell, maxChars);
        setText(row, col++, audit.state(), styles.textCell, maxChars);
        setText(row, col++, audit.cityName(), styles.textCell, maxChars);

        Integer bookQty = audit.stockQty();
        Double bookValue = audit.stockValue() != null ? audit.stockValue().doubleValue() : null;
        Integer physicalQty =
            isMandays || isFixed
                ? audit.physicalStockQty()
                : (audit.physicalStockQty() != null ? audit.physicalStockQty() : audit.quantityUsed());
        Double physicalValue = audit.physicalStockValue();

        int bookQtyCol = col;
        setInt(row, col++, bookQty, styles.intCell, maxChars);
        int bookValCol = col;
        setAmount(row, col++, bookValue, styles.amountCell, maxChars);
        int physQtyCol = col;
        setInt(row, col++, physicalQty, styles.intCell, maxChars);
        int physValCol = col;
        setAmount(row, col++, physicalValue, styles.amountCell, maxChars);

        int diffQtyCol = col;
        Cell diffQtyCell = row.createCell(col++);
        if (physicalQty != null && bookQty != null) {
          String pCol = CellReference.convertNumToColString(physQtyCol);
          String bCol = CellReference.convertNumToColString(bookQtyCol);
          diffQtyCell.setCellFormula(pCol + excelRowNum + "-" + bCol + excelRowNum);
          diffQtyCell.setCellStyle(styles.intCell);
          updateMaxChars(maxChars, diffQtyCol, String.valueOf(physicalQty - bookQty));
        } else {
          diffQtyCell.setCellValue("");
          diffQtyCell.setCellStyle(styles.textCell);
        }

        int diffValCol = col;
        Cell diffValCell = row.createCell(col++);
        if (physicalValue != null && bookValue != null) {
          String pCol = CellReference.convertNumToColString(physValCol);
          String bCol = CellReference.convertNumToColString(bookValCol);
          diffValCell.setCellFormula(pCol + excelRowNum + "-" + bCol + excelRowNum);
          diffValCell.setCellStyle(styles.amountCell);
          double diffVal = Math.round((physicalValue - bookValue) * 100.0) / 100.0;
          updateMaxChars(maxChars, diffValCol, String.format(Locale.ROOT, "%.2f", diffVal));
        } else {
          diffValCell.setCellValue("");
          diffValCell.setCellStyle(styles.textCell);
        }

        String dateStr = audit.auditDate() != null ? audit.auditDate().format(AUDIT_DATE_FMT) : "";
        setText(row, col++, dateStr, styles.textCell, maxChars);
        setText(row, col++, "Complete", styles.textCell, maxChars);

        if (isMandays) {
          Double fixedRate = audit.fixedRate() != null ? audit.fixedRate() : audit.appliedRate();
          setAmount(row, col++, fixedRate, styles.rateCell, maxChars);
          setInt(row, col++, audit.mandays(), styles.intCell, maxChars);
        } else {
          setText(row, col++, audit.isMetro() ? "Metro" : "Non-Metro", styles.textCell, maxChars);
          if (isMinFixed) {
            setAmount(row, col++, audit.minimumFixed(), styles.rateCell, maxChars);
            setAmount(row, col++, audit.perPieceRate(), styles.rateCell, maxChars);
          } else if (isSlab) {
            setText(row, col++, audit.slabRange(), styles.textCell, maxChars);
            setAmount(row, col++, audit.fixedRate(), styles.rateCell, maxChars);
            setAmount(row, col++, audit.perPieceRate(), styles.rateCell, maxChars);
          } else if (isPerPiece) {
            Double rate = audit.perPieceRate() != null ? audit.perPieceRate() : audit.appliedRate();
            setAmount(row, col++, rate, styles.rateCell, maxChars);
          }
        }

        if (!isFixed) {
          baseAmountCol = col;
          setAmount(row, col++, audit.amount(), styles.amountCell, maxChars);
          setText(row, col++, "18%", styles.textCell, maxChars);
          afterGstCol = col;
          Cell afterGstCell = row.createCell(col++);
          if (audit.amount() != null) {
            String baseColLetter = CellReference.convertNumToColString(baseAmountCol);
            afterGstCell.setCellFormula("ROUND(" + baseColLetter + excelRowNum + "*1.18,2)");
            afterGstCell.setCellStyle(styles.amountCell);
            double withGst = Math.round(audit.amount() * 1.18 * 100.0) / 100.0;
            updateMaxChars(maxChars, afterGstCol, String.format(Locale.ROOT, "%.2f", withGst));
          } else {
            afterGstCell.setCellValue("");
            afterGstCell.setCellStyle(styles.textCell);
          }
        }
      }

      if (!isFixed && baseAmountCol >= 0 && afterGstCol >= 0) {
        int lastDataRowNum = rowIdx;
        int totalRowIdx = rowIdx++;
        Row totalRow = sheet.createRow(totalRowIdx);
        totalRow.setHeightInPoints(22);

        int labelStartCol = Math.max(0, baseAmountCol - 3);
        int labelEndCol = baseAmountCol - 1;
        for (int col = 0; col < headers.length; col++) {
          Cell cell = totalRow.createCell(col);
          if (col == labelStartCol) {
            cell.setCellValue("Total");
            cell.setCellStyle(styles.boldRightTextCell);
          } else if (col > labelStartCol && col <= labelEndCol) {
            cell.setCellValue("");
            cell.setCellStyle(styles.boldRightTextCell);
          } else if (col == baseAmountCol) {
            String baseColLetter = CellReference.convertNumToColString(baseAmountCol);
            cell.setCellFormula(
                "SUM(" + baseColLetter + firstDataRowNum + ":" + baseColLetter + lastDataRowNum + ")");
            cell.setCellStyle(styles.boldAmountCell);
          } else if (col == afterGstCol) {
            String gstColLetter = CellReference.convertNumToColString(afterGstCol);
            cell.setCellFormula(
                "SUM(" + gstColLetter + firstDataRowNum + ":" + gstColLetter + lastDataRowNum + ")");
            cell.setCellStyle(styles.boldAmountCell);
          } else {
            cell.setCellValue("");
            cell.setCellStyle(styles.textCell);
          }
        }
        if (labelEndCol > labelStartCol) {
          sheet.addMergedRegion(
              new CellRangeAddress(totalRowIdx, totalRowIdx, labelStartCol, labelEndCol));
        }
      }
    }

    for (int col = 0; col < maxCols; col++) {
      int widthChars = Math.min(Math.max(maxChars[col] + 4, 12), 56);
      sheet.setColumnWidth(col, widthChars * 256);
    }
  }

  private static void setText(
      Row row, int col, String value, CellStyle style, int[] maxChars) {
    String text = value != null ? value : "";
    Cell cell = row.createCell(col);
    cell.setCellValue(text);
    cell.setCellStyle(style);
    updateMaxChars(maxChars, col, text);
  }

  private static void setInt(
      Row row, int col, Integer value, CellStyle style, int[] maxChars) {
    Cell cell = row.createCell(col);
    if (value != null) {
      cell.setCellValue(value);
      cell.setCellStyle(style);
      updateMaxChars(maxChars, col, String.valueOf(value));
    } else {
      cell.setCellValue("");
      cell.setCellStyle(style);
    }
  }

  private static void setAmount(
      Row row, int col, Double value, CellStyle style, int[] maxChars) {
    Cell cell = row.createCell(col);
    if (value != null) {
      cell.setCellValue(value);
      cell.setCellStyle(style);
      updateMaxChars(maxChars, col, String.format(Locale.ROOT, "%.2f", value));
    } else {
      cell.setCellValue("");
      cell.setCellStyle(style);
    }
  }

  private void buildWorksheet(
      XSSFWorkbook workbook, ClientBillingCalculationResponse data, WorksheetStyles styles) {
    Sheet sheet = workbook.createSheet("Billing Worksheet");
    sheet.setDisplayGridlines(true);

    int maxCols = PER_PIECE_HEADERS.length;
    int[] maxChars = new int[maxCols];
    for (int i = 0; i < maxCols; i++) {
      maxChars[i] = 12;
    }

    List<BrandBillingBreakdown> brands = data.brands() != null ? data.brands() : List.of();
    int rowIdx = 0;
    boolean firstTable = true;

    for (BrandBillingBreakdown brand : brands) {
      String commType = normalizeCommercialType(brand.commercialType());
      boolean isPerPiece = "per-piece".equals(commType) || "perpiece".equals(commType);
      boolean isFixed = "fixed".equals(commType);
      if (!isFixed && !isPerPiece) {
        throw new IllegalArgumentException(
            "Unsupported commercial type for billing worksheet: " + brand.commercialType());
      }

      List<AuditBillingLineItem> audits = brand.audits() != null ? brand.audits() : List.of();
      if (audits.isEmpty()) {
        continue;
      }

      if (!firstTable) {
        // Two blank rows between each brand table
        rowIdx += 2;
      }
      firstTable = false;

      String[] headers = isPerPiece ? PER_PIECE_HEADERS : FIXED_HEADERS;
      int amountCol = isPerPiece ? 3 : 1;
      int gstinCol = isPerPiece ? 4 : 2;
      int piCol = isPerPiece ? 5 : 3;

      // Header row (bold + yellow background)
      Row headerRow = sheet.createRow(rowIdx++);
      headerRow.setHeightInPoints(22);
      for (int col = 0; col < headers.length; col++) {
        Cell cell = headerRow.createCell(col);
        cell.setCellValue(headers[col]);
        cell.setCellStyle(styles.yellowHeader);
        updateMaxChars(maxChars, col, headers[col]);
      }

      // First row inside table: "[client-name] ([brand-name]) Audit"
      String clientName = data.clientName() != null ? data.clientName() : "";
      String brandName = brand.brandName() != null ? brand.brandName() : "";
      String introText = clientName + " (" + brandName + ") Audit";

      Row introRow = sheet.createRow(rowIdx++);
      for (int col = 0; col < headers.length; col++) {
        Cell cell = introRow.createCell(col);
        if (col == 0) {
          cell.setCellValue(introText);
          cell.setCellStyle(styles.textCell);
          updateMaxChars(maxChars, col, introText);
        } else {
          cell.setCellValue("");
          cell.setCellStyle(styles.textCell);
        }
      }

      // Audit data rows
      int firstDataRowNum = rowIdx + 1; // 1-based for Excel formula
      for (AuditBillingLineItem audit : audits) {
        Row row = sheet.createRow(rowIdx++);
        int excelRowNum = rowIdx; // already incremented, so 1-based

        String partyName = audit.storeName() != null ? audit.storeName() : "";
        Cell descCell = row.createCell(0);
        descCell.setCellValue(partyName);
        descCell.setCellStyle(styles.textCell);
        updateMaxChars(maxChars, 0, partyName);

        if (isPerPiece) {
          Integer scanCount =
              audit.physicalStockQty() != null ? audit.physicalStockQty() : audit.quantityUsed();
          Double rate = audit.appliedRate();

          Cell scanCell = row.createCell(1);
          if (scanCount != null) {
            scanCell.setCellValue(scanCount);
            scanCell.setCellStyle(styles.intCell);
            updateMaxChars(maxChars, 1, String.valueOf(scanCount));
          } else {
            scanCell.setCellValue("");
            scanCell.setCellStyle(styles.textCell);
          }

          Cell rateCell = row.createCell(2);
          if (rate != null) {
            rateCell.setCellValue(rate);
            rateCell.setCellStyle(styles.rateCell);
            updateMaxChars(maxChars, 2, String.format(Locale.ROOT, "%.2f", rate));
          } else {
            rateCell.setCellValue("");
            rateCell.setCellStyle(styles.textCell);
          }

          Cell amtCell = row.createCell(amountCol);
          if (scanCount != null && rate != null) {
            amtCell.setCellFormula("B" + excelRowNum + "*C" + excelRowNum);
            amtCell.setCellStyle(styles.amountCell);
            double computed = scanCount * rate;
            updateMaxChars(maxChars, amountCol, String.format(Locale.ROOT, "%.2f", computed));
          } else if (audit.amount() != null) {
            amtCell.setCellValue(audit.amount());
            amtCell.setCellStyle(styles.amountCell);
            updateMaxChars(maxChars, amountCol, String.format(Locale.ROOT, "%.2f", audit.amount()));
          } else {
            amtCell.setCellValue("");
            amtCell.setCellStyle(styles.textCell);
          }
        } else {
          Cell amtCell = row.createCell(amountCol);
          if (audit.amount() != null) {
            amtCell.setCellValue(audit.amount());
            amtCell.setCellStyle(styles.amountCell);
            updateMaxChars(maxChars, amountCol, String.format(Locale.ROOT, "%.2f", audit.amount()));
          } else {
            amtCell.setCellValue("");
            amtCell.setCellStyle(styles.textCell);
          }
        }

        String gstin = audit.gstin() != null ? audit.gstin() : "";
        Cell gstinCell = row.createCell(gstinCol);
        gstinCell.setCellValue(gstin);
        gstinCell.setCellStyle(styles.textCell);
        updateMaxChars(maxChars, gstinCol, gstin);

        String piNumber = audit.proformaNumber() != null ? audit.proformaNumber() : "";
        Cell piCell = row.createCell(piCol);
        piCell.setCellValue(piNumber);
        piCell.setCellStyle(styles.textCell);
        updateMaxChars(maxChars, piCol, piNumber);
      }

      int lastDataRowNum = rowIdx; // 1-based inclusive
      String amtColLetter = CellReference.convertNumToColString(amountCol);

      // Summary Row 1: Total
      Row totalRow = sheet.createRow(rowIdx++);
      int totalExcelRowNum = rowIdx;
      for (int col = 0; col < headers.length; col++) {
        Cell cell = totalRow.createCell(col);
        if (col == 0) {
          cell.setCellValue("Total");
          cell.setCellStyle(styles.boldTextCell);
        } else if (col == amountCol) {
          if (!audits.isEmpty()) {
            cell.setCellFormula(
                "SUM(" + amtColLetter + firstDataRowNum + ":" + amtColLetter + lastDataRowNum + ")");
          } else {
            cell.setCellValue(0.0);
          }
          cell.setCellStyle(styles.boldAmountCell);
        } else {
          cell.setCellValue("");
          cell.setCellStyle(styles.textCell);
        }
      }

      // Summary Row 2: GST 18%
      Row gstRow = sheet.createRow(rowIdx++);
      int gstExcelRowNum = rowIdx;
      for (int col = 0; col < headers.length; col++) {
        Cell cell = gstRow.createCell(col);
        if (col == 0) {
          cell.setCellValue("GST 18%");
          cell.setCellStyle(styles.boldTextCell);
        } else if (col == amountCol) {
          cell.setCellFormula("ROUND(" + amtColLetter + totalExcelRowNum + "*0.18,2)");
          cell.setCellStyle(styles.boldAmountCell);
        } else {
          cell.setCellValue("");
          cell.setCellStyle(styles.textCell);
        }
      }

      // Summary Row 3: Grand Total (Total + GST 18%), bold + yellow background
      Row grandTotalRow = sheet.createRow(rowIdx++);
      grandTotalRow.setHeightInPoints(22);
      for (int col = 0; col < headers.length; col++) {
        Cell cell = grandTotalRow.createCell(col);
        if (col == 0) {
          cell.setCellValue("Grand Total");
          cell.setCellStyle(styles.yellowTotalLabel);
        } else if (col == amountCol) {
          cell.setCellFormula(amtColLetter + totalExcelRowNum + "+" + amtColLetter + gstExcelRowNum);
          cell.setCellStyle(styles.yellowTotalAmount);
        } else {
          cell.setCellValue("");
          cell.setCellStyle(styles.yellowBlank);
        }
      }
    }

    for (int col = 0; col < maxCols; col++) {
      int widthChars = Math.min(Math.max(maxChars[col] + 4, 14), 56);
      sheet.setColumnWidth(col, widthChars * 256);
    }
  }

  private static String normalizeCommercialType(String raw) {
    return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
  }

  private static void updateMaxChars(int[] maxChars, int col, String value) {
    if (value != null && col >= 0 && col < maxChars.length) {
      maxChars[col] = Math.max(maxChars[col], value.length());
    }
  }

  private static final class WorksheetStyles {
    final CellStyle yellowHeader;
    final CellStyle textCell;
    final CellStyle boldTextCell;
    final CellStyle boldRightTextCell;
    final CellStyle intCell;
    final CellStyle rateCell;
    final CellStyle amountCell;
    final CellStyle boldAmountCell;
    final CellStyle yellowTotalLabel;
    final CellStyle yellowTotalAmount;
    final CellStyle yellowBlank;

    WorksheetStyles(XSSFWorkbook wb) {
      DataFormat df = wb.createDataFormat();
      short intFmt = df.getFormat("#,##0");
      short amountFmt = df.getFormat("#,##0.00");

      XSSFColor yellow = new XSSFColor(new byte[] {(byte) 255, (byte) 255, (byte) 0}, null);

      Font regularFont = wb.createFont();
      regularFont.setFontName("Calibri");
      regularFont.setFontHeightInPoints((short) 10);
      regularFont.setColor(IndexedColors.BLACK.getIndex());

      Font boldFont = wb.createFont();
      boldFont.setFontName("Calibri");
      boldFont.setFontHeightInPoints((short) 10);
      boldFont.setBold(true);
      boldFont.setColor(IndexedColors.BLACK.getIndex());

      XSSFCellStyle yHeader = wb.createCellStyle();
      yHeader.setFont(boldFont);
      yHeader.setFillForegroundColor(yellow);
      yHeader.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      yHeader.setAlignment(HorizontalAlignment.LEFT);
      yHeader.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(yHeader);
      this.yellowHeader = yHeader;

      this.textCell = wb.createCellStyle();
      this.textCell.setFont(regularFont);
      this.textCell.setAlignment(HorizontalAlignment.LEFT);
      this.textCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(this.textCell);

      this.boldTextCell = wb.createCellStyle();
      this.boldTextCell.setFont(boldFont);
      this.boldTextCell.setAlignment(HorizontalAlignment.LEFT);
      this.boldTextCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(this.boldTextCell);

      this.boldRightTextCell = wb.createCellStyle();
      this.boldRightTextCell.setFont(boldFont);
      this.boldRightTextCell.setAlignment(HorizontalAlignment.RIGHT);
      this.boldRightTextCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(this.boldRightTextCell);

      this.intCell = wb.createCellStyle();
      this.intCell.setFont(regularFont);
      this.intCell.setDataFormat(intFmt);
      this.intCell.setAlignment(HorizontalAlignment.RIGHT);
      this.intCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(this.intCell);

      this.rateCell = wb.createCellStyle();
      this.rateCell.setFont(regularFont);
      this.rateCell.setDataFormat(amountFmt);
      this.rateCell.setAlignment(HorizontalAlignment.RIGHT);
      this.rateCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(this.rateCell);

      this.amountCell = wb.createCellStyle();
      this.amountCell.setFont(regularFont);
      this.amountCell.setDataFormat(amountFmt);
      this.amountCell.setAlignment(HorizontalAlignment.RIGHT);
      this.amountCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(this.amountCell);

      this.boldAmountCell = wb.createCellStyle();
      this.boldAmountCell.setFont(boldFont);
      this.boldAmountCell.setDataFormat(amountFmt);
      this.boldAmountCell.setAlignment(HorizontalAlignment.RIGHT);
      this.boldAmountCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(this.boldAmountCell);

      XSSFCellStyle yTotalLbl = wb.createCellStyle();
      yTotalLbl.setFont(boldFont);
      yTotalLbl.setFillForegroundColor(yellow);
      yTotalLbl.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      yTotalLbl.setAlignment(HorizontalAlignment.LEFT);
      yTotalLbl.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(yTotalLbl);
      this.yellowTotalLabel = yTotalLbl;

      XSSFCellStyle yTotalAmt = wb.createCellStyle();
      yTotalAmt.setFont(boldFont);
      yTotalAmt.setFillForegroundColor(yellow);
      yTotalAmt.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      yTotalAmt.setDataFormat(amountFmt);
      yTotalAmt.setAlignment(HorizontalAlignment.RIGHT);
      yTotalAmt.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(yTotalAmt);
      this.yellowTotalAmount = yTotalAmt;

      XSSFCellStyle yBlank = wb.createCellStyle();
      yBlank.setFont(boldFont);
      yBlank.setFillForegroundColor(yellow);
      yBlank.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      yBlank.setAlignment(HorizontalAlignment.LEFT);
      yBlank.setVerticalAlignment(VerticalAlignment.CENTER);
      applyThinBorders(yBlank);
      this.yellowBlank = yBlank;
    }

    private static void applyThinBorders(CellStyle style) {
      style.setBorderTop(BorderStyle.THIN);
      style.setBorderBottom(BorderStyle.THIN);
      style.setBorderLeft(BorderStyle.THIN);
      style.setBorderRight(BorderStyle.THIN);
      style.setTopBorderColor(IndexedColors.BLACK.getIndex());
      style.setBottomBorderColor(IndexedColors.BLACK.getIndex());
      style.setLeftBorderColor(IndexedColors.BLACK.getIndex());
      style.setRightBorderColor(IndexedColors.BLACK.getIndex());
    }
  }
}
