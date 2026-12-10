package com.adjectus.auditops.audit;

import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse;
import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse.AuditBillingLineItem;
import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse.BrandBillingBreakdown;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
public class ClientBillingWorksheetService {

  private static final DateTimeFormatter DATE_FMT =
      DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH);
  private static final DateTimeFormatter GENERATED_AT_FMT =
      DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH);

  private static final String[] SUMMARY_HEADERS = {
      "Sr. No.",
      "Client",
      "Brand",
      "Commercial No.",
      "Commercial Type",
      "Commercial Terms",
      "Completed Audits",
      "Metro Audits",
      "Non-Metro Audits",
      "Total Physical Qty",
      "Total Mandays",
      "Billable Amount (INR)"
  };

  private static final String[] DETAIL_HEADERS = {
      "Sr. No.",
      "Audit ID",
      "PI No.",
      "Client",
      "Brand",
      "Commercial No.",
      "Commercial Type",
      "Store / Party Code",
      "Store / Party Name",
      "Store Type",
      "City",
      "State",
      "Zone",
      "City Tier",
      "Audit Date",
      "Completed Date",
      "Audit Status",
      "Project Manager",
      "System SOH Qty",
      "System Stock Value (INR)",
      "Physical Stock Qty",
      "Physical Stock Value (INR)",
      "Physical Qty Used",
      "Mandays",
      "Applied Rate (INR)",
      "Slab / Threshold Applied",
      "Billable Amount (INR)",
      "Calculation Formula / Explanation"
  };

  public byte[] generateWorksheet(ClientBillingCalculationResponse data) throws IOException {
    try (XSSFWorkbook workbook = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      WorksheetStyles styles = new WorksheetStyles(workbook);
      buildSummarySheet(workbook, data, styles);
      buildAuditDetailsSheet(workbook, data, styles);
      workbook.write(out);
      return out.toByteArray();
    }
  }

  private void buildSummarySheet(
      XSSFWorkbook workbook, ClientBillingCalculationResponse data, WorksheetStyles styles) {
    Sheet sheet = workbook.createSheet("Billing Summary");
    sheet.setDisplayGridlines(true);

    int[] maxChars = new int[SUMMARY_HEADERS.length];
    for (int i = 0; i < SUMMARY_HEADERS.length; i++) {
      maxChars[i] = SUMMARY_HEADERS[i].length();
    }

    // Title Row
    Row titleRow = sheet.createRow(0);
    titleRow.setHeightInPoints(26);
    Cell titleCell = titleRow.createCell(0);
    titleCell.setCellValue("CLIENT BILLING WORKSHEET — SUMMARY");
    titleCell.setCellStyle(styles.title);
    sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, SUMMARY_HEADERS.length - 1));

    // Client & Duration metadata block
    addMetaRow(sheet, 2, "Client Name", data.clientName(), "Duration", data.durationLabel(), styles);
    addMetaRow(
        sheet,
        3,
        "Regional Business Manager",
        formatRbm(data.regionalBizMgr(), data.rbmNum()),
        "Generated On",
        LocalDateTime.now().format(GENERATED_AT_FMT),
        styles);

    Row completedRow = sheet.createRow(4);
    Cell lblComp = completedRow.createCell(0);
    lblComp.setCellValue("Completed Audits");
    lblComp.setCellStyle(styles.metaLabel);
    Cell valComp = completedRow.createCell(1);
    valComp.setCellValue(data.completedAudits());
    valComp.setCellStyle(styles.metaInt);
    sheet.addMergedRegion(new CellRangeAddress(4, 4, 1, 2));

    Row totalMetaRow = sheet.createRow(5);
    Cell lblTotal = totalMetaRow.createCell(0);
    lblTotal.setCellValue("Total Calculated Amount (INR)");
    lblTotal.setCellStyle(styles.metaLabel);
    Cell valTotal = totalMetaRow.createCell(1);
    if (data.totalBillableAmount() != null) {
      valTotal.setCellValue(data.totalBillableAmount());
      valTotal.setCellStyle(styles.metaCurrency);
    } else {
      valTotal.setCellValue("Commercial Pending");
      valTotal.setCellStyle(styles.metaValue);
    }
    sheet.addMergedRegion(new CellRangeAddress(5, 5, 1, 2));

    // Brand Summary Table Header
    int headerRowIdx = 7;
    Row headerRow = sheet.createRow(headerRowIdx);
    headerRow.setHeightInPoints(24);
    for (int col = 0; col < SUMMARY_HEADERS.length; col++) {
      Cell c = headerRow.createCell(col);
      c.setCellValue(SUMMARY_HEADERS[col]);
      c.setCellStyle(styles.tableHeader);
    }

    int rowIdx = headerRowIdx + 1;
    int firstDataRowNum = rowIdx + 1; // 1-based for Excel formulas
    List<BrandBillingBreakdown> brands = data.brands() != null ? data.brands() : List.of();
    int sr = 1;
    for (BrandBillingBreakdown b : brands) {
      Row row = sheet.createRow(rowIdx++);
      setIntCell(row, 0, sr++, styles.centerCell, maxChars);
      setStringCell(row, 1, data.clientName(), styles.textCell, maxChars);
      setStringCell(row, 2, b.brandName(), styles.boldTextCell, maxChars);
      setStringCell(row, 3, emptyDash(b.commercialNo()), styles.textCell, maxChars);
      setStringCell(row, 4, formatCommercialType(b.commercialType()), styles.textCell, maxChars);
      setStringCell(row, 5, b.commercialSummary(), styles.textWrapCell, maxChars);
      setLongCell(row, 6, b.completedCount(), styles.intCell, maxChars);
      setLongCell(row, 7, b.metroAuditCount(), styles.intCell, maxChars);
      setLongCell(row, 8, b.nonMetroAuditCount(), styles.intCell, maxChars);
      setLongCell(row, 9, b.totalPieces(), styles.intCell, maxChars);
      setLongCell(row, 10, b.totalMandays(), styles.intCell, maxChars);
      if (b.totalAmount() != null) {
        setCurrencyCell(row, 11, b.totalAmount(), styles.currencyCell, maxChars);
      } else {
        setStringCell(row, 11, "Not Configured", styles.mutedCenterCell, maxChars);
      }
    }

    int lastDataRowNum = rowIdx; // 1-based inclusive last row
    Row totalRow = sheet.createRow(rowIdx++);
    totalRow.setHeightInPoints(22);
    for (int col = 0; col < SUMMARY_HEADERS.length; col++) {
      Cell cell = totalRow.createCell(col);
      if (col == 0) {
        cell.setCellValue("TOTAL");
        cell.setCellStyle(styles.totalLabel);
      } else if (col >= 6 && col <= 10) {
        if (!brands.isEmpty()) {
          String colLetter = CellReference.convertNumToColString(col);
          cell.setCellFormula("SUM(" + colLetter + firstDataRowNum + ":" + colLetter + lastDataRowNum + ")");
        } else {
          cell.setCellValue(0);
        }
        cell.setCellStyle(styles.totalInt);
      } else if (col == 11) {
        if (!brands.isEmpty()) {
          String colLetter = CellReference.convertNumToColString(col);
          cell.setCellFormula("SUM(" + colLetter + firstDataRowNum + ":" + colLetter + lastDataRowNum + ")");
        } else {
          cell.setCellValue(0.0);
        }
        cell.setCellStyle(styles.totalCurrency);
      } else {
        cell.setCellValue("");
        cell.setCellStyle(styles.totalLabel);
      }
    }

    // How Billing Is Calculated Notes Section
    rowIdx += 2;
    Row notesHeading = sheet.createRow(rowIdx++);
    Cell notesTitle = notesHeading.createCell(0);
    notesTitle.setCellValue("HOW BILLING IS CALCULATED (BRAND BREAKDOWN)");
    notesTitle.setCellStyle(styles.sectionHeader);
    sheet.addMergedRegion(new CellRangeAddress(notesHeading.getRowNum(), notesHeading.getRowNum(), 0, 8));

    for (BrandBillingBreakdown b : brands) {
      Row brandHdr = sheet.createRow(rowIdx++);
      Cell bCell = brandHdr.createCell(0);
      bCell.setCellValue(
          b.brandName() + " (" + formatCommercialType(b.commercialType()) + ")");
      bCell.setCellStyle(styles.boldTextNoBorder);
      sheet.addMergedRegion(new CellRangeAddress(brandHdr.getRowNum(), brandHdr.getRowNum(), 0, 8));

      for (String step : b.formulaSteps()) {
        Row stepRow = sheet.createRow(rowIdx++);
        Cell sCell = stepRow.createCell(0);
        sCell.setCellValue("  • " + step);
        sCell.setCellStyle(styles.plainText);
        sheet.addMergedRegion(new CellRangeAddress(stepRow.getRowNum(), stepRow.getRowNum(), 0, 8));
      }
    }

    // Apply clean bounded widths
    for (int col = 0; col < SUMMARY_HEADERS.length; col++) {
      int widthChars = Math.max(SUMMARY_HEADERS[col].length() + 4, Math.min(46, maxChars[col] + 4));
      if (col == 5) {
        widthChars = Math.max(widthChars, 36);
      }
      sheet.setColumnWidth(col, widthChars * 256);
    }
    sheet.createFreezePane(0, headerRowIdx + 1);
  }

  private void buildAuditDetailsSheet(
      XSSFWorkbook workbook, ClientBillingCalculationResponse data, WorksheetStyles styles) {
    Sheet sheet = workbook.createSheet("Audit Details");
    sheet.setDisplayGridlines(true);

    int[] maxChars = new int[DETAIL_HEADERS.length];
    for (int i = 0; i < DETAIL_HEADERS.length; i++) {
      maxChars[i] = DETAIL_HEADERS[i].length();
    }

    Row headerRow = sheet.createRow(0);
    headerRow.setHeightInPoints(24);
    for (int col = 0; col < DETAIL_HEADERS.length; col++) {
      Cell c = headerRow.createCell(col);
      c.setCellValue(DETAIL_HEADERS[col]);
      c.setCellStyle(styles.tableHeader);
    }

    int rowIdx = 1;
    int firstDataRowNum = 2; // 1-based row 2
    int sr = 1;
    List<BrandBillingBreakdown> brands = data.brands() != null ? data.brands() : List.of();
    for (BrandBillingBreakdown b : brands) {
      List<AuditBillingLineItem> items = b.audits() != null ? b.audits() : List.of();
      for (AuditBillingLineItem item : items) {
        Row row = sheet.createRow(rowIdx++);
        String lineCommNo = item.commercialNo() != null ? item.commercialNo() : b.commercialNo();
        String lineCommType =
            item.commercialType() != null ? item.commercialType() : b.commercialType();

        setIntCell(row, 0, sr++, styles.centerCell, maxChars);
        setLongCell(row, 1, item.auditId(), styles.intCell, maxChars);
        setStringCell(row, 2, emptyDash(item.proformaNumber()), styles.textCell, maxChars);
        setStringCell(row, 3, data.clientName(), styles.textCell, maxChars);
        setStringCell(row, 4, b.brandName(), styles.boldTextCell, maxChars);
        setStringCell(row, 5, emptyDash(lineCommNo), styles.textCell, maxChars);
        setStringCell(row, 6, formatCommercialType(lineCommType), styles.textCell, maxChars);
        setStringCell(row, 7, emptyDash(item.storeCode()), styles.textCell, maxChars);
        setStringCell(row, 8, emptyDash(item.storeName()), styles.textCell, maxChars);
        setStringCell(row, 9, formatStoreType(item.storeType()), styles.textCell, maxChars);
        setStringCell(row, 10, emptyDash(item.cityName()), styles.textCell, maxChars);
        setStringCell(row, 11, emptyDash(item.state()), styles.textCell, maxChars);
        setStringCell(row, 12, emptyDash(item.zone()), styles.textCell, maxChars);
        setStringCell(row, 13, item.isMetro() ? "Metro" : "Non-Metro", styles.centerCell, maxChars);
        setStringCell(row, 14, formatDate(item.auditDate()), styles.centerCell, maxChars);
        setStringCell(row, 15, formatDate(item.completedDate()), styles.centerCell, maxChars);
        setStringCell(row, 16, formatAuditStatus(item.status()), styles.centerCell, maxChars);
        setStringCell(row, 17, emptyDash(item.projectManagerName()), styles.textCell, maxChars);
        setNullableIntCell(row, 18, item.stockQty(), styles.intCell, maxChars);
        setNullableCurrencyCell(
            row,
            19,
            item.stockValue() != null ? item.stockValue().doubleValue() : null,
            styles.currencyCell,
            maxChars);
        setNullableIntCell(row, 20, item.physicalStockQty(), styles.intCell, maxChars);
        setNullableCurrencyCell(row, 21, item.physicalStockValue(), styles.currencyCell, maxChars);
        setNullableIntCell(row, 22, item.quantityUsed(), styles.intCell, maxChars);
        setNullableIntCell(row, 23, item.mandays(), styles.intCell, maxChars);
        setNullableCurrencyCell(row, 24, item.appliedRate(), styles.currencyCell, maxChars);
        setStringCell(row, 25, emptyDash(item.slabApplied()), styles.textCell, maxChars);
        setNullableCurrencyCell(row, 26, item.amount(), styles.currencyCell, maxChars);
        setStringCell(row, 27, emptyDash(item.explanation()), styles.textWrapCell, maxChars);
      }
    }

    int lastDataRowNum = rowIdx;
    int totalItems = rowIdx - 1;
    Row totalRow = sheet.createRow(rowIdx);
    totalRow.setHeightInPoints(22);
    for (int col = 0; col < DETAIL_HEADERS.length; col++) {
      Cell c = totalRow.createCell(col);
      if (col == 0) {
        c.setCellValue("TOTAL");
        c.setCellStyle(styles.totalLabel);
      } else if (col == 18 || col == 20 || col == 22 || col == 23) {
        if (totalItems > 0) {
          String colLetter = CellReference.convertNumToColString(col);
          c.setCellFormula("SUM(" + colLetter + firstDataRowNum + ":" + colLetter + lastDataRowNum + ")");
        } else {
          c.setCellValue(0);
        }
        c.setCellStyle(styles.totalInt);
      } else if (col == 19 || col == 21 || col == 26) {
        if (totalItems > 0) {
          String colLetter = CellReference.convertNumToColString(col);
          c.setCellFormula("SUM(" + colLetter + firstDataRowNum + ":" + colLetter + lastDataRowNum + ")");
        } else {
          c.setCellValue(0.0);
        }
        c.setCellStyle(styles.totalCurrency);
      } else {
        c.setCellValue("");
        c.setCellStyle(styles.totalLabel);
      }
    }

    for (int col = 0; col < DETAIL_HEADERS.length; col++) {
      int widthChars = Math.max(DETAIL_HEADERS[col].length() + 4, Math.min(48, maxChars[col] + 4));
      if (col == 27) {
        widthChars = 54;
      }
      sheet.setColumnWidth(col, widthChars * 256);
    }
    sheet.createFreezePane(0, 1);
  }

  private static void addMetaRow(
      Sheet sheet,
      int rowIdx,
      String label1,
      String val1,
      String label2,
      String val2,
      WorksheetStyles styles) {
    Row row = sheet.createRow(rowIdx);
    Cell l1 = row.createCell(0);
    l1.setCellValue(label1);
    l1.setCellStyle(styles.metaLabel);

    Cell v1 = row.createCell(1);
    v1.setCellValue(val1 != null && !val1.isBlank() ? val1 : "-");
    v1.setCellStyle(styles.metaValue);
    sheet.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, 1, 2));

    Cell l2 = row.createCell(3);
    l2.setCellValue(label2);
    l2.setCellStyle(styles.metaLabel);

    Cell v2 = row.createCell(4);
    v2.setCellValue(val2 != null && !val2.isBlank() ? val2 : "-");
    v2.setCellStyle(styles.metaValue);
    sheet.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, 4, 8));
  }

  private static void setStringCell(
      Row row, int col, String value, CellStyle style, int[] maxChars) {
    String text = value != null ? value : "";
    Cell c = row.createCell(col);
    c.setCellValue(text);
    c.setCellStyle(style);
    if (col < maxChars.length) {
      maxChars[col] = Math.max(maxChars[col], text.length());
    }
  }

  private static void setIntCell(Row row, int col, int value, CellStyle style, int[] maxChars) {
    Cell c = row.createCell(col);
    c.setCellValue(value);
    c.setCellStyle(style);
    if (col < maxChars.length) {
      maxChars[col] = Math.max(maxChars[col], String.valueOf(value).length());
    }
  }

  private static void setLongCell(Row row, int col, long value, CellStyle style, int[] maxChars) {
    Cell c = row.createCell(col);
    c.setCellValue(value);
    c.setCellStyle(style);
    if (col < maxChars.length) {
      maxChars[col] = Math.max(maxChars[col], String.valueOf(value).length() + 2);
    }
  }

  private static void setNullableIntCell(
      Row row, int col, Integer value, CellStyle style, int[] maxChars) {
    Cell c = row.createCell(col);
    if (value != null) {
      c.setCellValue(value);
      if (col < maxChars.length) {
        maxChars[col] = Math.max(maxChars[col], String.valueOf(value).length() + 2);
      }
    } else {
      c.setBlank();
    }
    c.setCellStyle(style);
  }

  private static void setCurrencyCell(
      Row row, int col, double value, CellStyle style, int[] maxChars) {
    Cell c = row.createCell(col);
    c.setCellValue(value);
    c.setCellStyle(style);
    if (col < maxChars.length) {
      maxChars[col] = Math.max(maxChars[col], 16);
    }
  }

  private static void setNullableCurrencyCell(
      Row row, int col, Double value, CellStyle style, int[] maxChars) {
    Cell c = row.createCell(col);
    if (value != null) {
      c.setCellValue(value);
      if (col < maxChars.length) {
        maxChars[col] = Math.max(maxChars[col], 16);
      }
    } else {
      c.setBlank();
    }
    c.setCellStyle(style);
  }

  private static String emptyDash(String s) {
    return s != null && !s.isBlank() ? s : "-";
  }

  private static String formatDate(LocalDate d) {
    return d != null ? d.format(DATE_FMT) : "-";
  }

  private static String formatRbm(String rbm, String rbmNum) {
    if ((rbm == null || rbm.isBlank()) && (rbmNum == null || rbmNum.isBlank())) {
      return "-";
    }
    if (rbm != null && !rbm.isBlank() && rbmNum != null && !rbmNum.isBlank()) {
      return rbm + " (" + rbmNum + ")";
    }
    return rbm != null && !rbm.isBlank() ? rbm : rbmNum;
  }

  private static String formatCommercialType(String type) {
    if (type == null || type.isBlank()) return "Not Configured";
    return switch (type.trim().toLowerCase(Locale.ROOT)) {
      case "fixed" -> "Fixed";
      case "per-piece", "perpiece" -> "Per-Piece";
      case "fixed+per-piece" -> "Fixed + Per-Piece";
      case "min-fixed-per-piece" -> "Min Fixed / Per-Piece";
      case "slab" -> "Slab";
      case "mandays" -> "Mandays";
      default -> type;
    };
  }

  private static String formatStoreType(String type) {
    if (type == null || type.isBlank()) return "-";
    return switch (type.trim().toUpperCase(Locale.ROOT)) {
      case "STORE" -> "Store";
      case "DISTRIBUTOR" -> "Distributor";
      case "WAREHOUSE" -> "Warehouse";
      default -> type;
    };
  }

  private static String formatAuditStatus(String status) {
    if (status == null || status.isBlank()) return "-";
    return switch (status.trim().toLowerCase(Locale.ROOT)) {
      case "completed" -> "Completed";
      case "in_review", "in-review", "inreview" -> "In Review";
      case "pending" -> "Pending";
      case "running" -> "Running";
      case "missed" -> "Missed";
      case "unassigned" -> "Unassigned";
      case "unscheduled" -> "Unscheduled";
      case "cancelled" -> "Cancelled";
      default -> status;
    };
  }

  private static final class WorksheetStyles {
    final CellStyle title;
    final CellStyle sectionHeader;
    final CellStyle metaLabel;
    final CellStyle metaValue;
    final CellStyle metaInt;
    final CellStyle metaCurrency;
    final CellStyle tableHeader;
    final CellStyle textCell;
    final CellStyle textWrapCell;
    final CellStyle boldTextCell;
    final CellStyle boldTextNoBorder;
    final CellStyle plainText;
    final CellStyle centerCell;
    final CellStyle mutedCenterCell;
    final CellStyle intCell;
    final CellStyle currencyCell;
    final CellStyle totalLabel;
    final CellStyle totalInt;
    final CellStyle totalCurrency;

    WorksheetStyles(XSSFWorkbook wb) {
      DataFormat df = wb.createDataFormat();
      short intFormat = df.getFormat("#,##0");
      short inrFormat = df.getFormat("₹#,##0.00");

      Font titleFont = wb.createFont();
      titleFont.setBold(true);
      titleFont.setFontHeightInPoints((short) 14);
      titleFont.setColor(IndexedColors.WHITE.getIndex());
      this.title = wb.createCellStyle();
      this.title.setFont(titleFont);
      this.title.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
      this.title.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      this.title.setVerticalAlignment(VerticalAlignment.CENTER);

      Font secFont = wb.createFont();
      secFont.setBold(true);
      secFont.setFontHeightInPoints((short) 11);
      this.sectionHeader = wb.createCellStyle();
      this.sectionHeader.setFont(secFont);
      this.sectionHeader.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
      this.sectionHeader.setFillPattern(FillPatternType.SOLID_FOREGROUND);

      Font boldFont = wb.createFont();
      boldFont.setBold(true);

      this.metaLabel = wb.createCellStyle();
      this.metaLabel.setFont(boldFont);
      this.metaLabel.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
      this.metaLabel.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      applyBorders(this.metaLabel);

      this.metaValue = wb.createCellStyle();
      applyBorders(this.metaValue);

      this.metaInt = wb.createCellStyle();
      this.metaInt.setFont(boldFont);
      this.metaInt.setAlignment(HorizontalAlignment.RIGHT);
      this.metaInt.setDataFormat(intFormat);
      applyBorders(this.metaInt);

      this.metaCurrency = wb.createCellStyle();
      this.metaCurrency.setFont(boldFont);
      this.metaCurrency.setDataFormat(inrFormat);
      applyBorders(this.metaCurrency);

      Font headerFont = wb.createFont();
      headerFont.setBold(true);
      headerFont.setColor(IndexedColors.WHITE.getIndex());
      this.tableHeader = wb.createCellStyle();
      this.tableHeader.setFont(headerFont);
      this.tableHeader.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
      this.tableHeader.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      this.tableHeader.setAlignment(HorizontalAlignment.CENTER);
      this.tableHeader.setVerticalAlignment(VerticalAlignment.CENTER);
      this.tableHeader.setWrapText(true);
      applyBorders(this.tableHeader);

      this.textCell = wb.createCellStyle();
      this.textCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyBorders(this.textCell);

      this.textWrapCell = wb.createCellStyle();
      this.textWrapCell.setWrapText(true);
      this.textWrapCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyBorders(this.textWrapCell);

      this.boldTextCell = wb.createCellStyle();
      this.boldTextCell.setFont(boldFont);
      this.boldTextCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyBorders(this.boldTextCell);

      this.boldTextNoBorder = wb.createCellStyle();
      this.boldTextNoBorder.setFont(boldFont);

      this.plainText = wb.createCellStyle();

      this.centerCell = wb.createCellStyle();
      this.centerCell.setAlignment(HorizontalAlignment.CENTER);
      this.centerCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyBorders(this.centerCell);

      Font mutedFont = wb.createFont();
      mutedFont.setItalic(true);
      mutedFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
      this.mutedCenterCell = wb.createCellStyle();
      this.mutedCenterCell.setFont(mutedFont);
      this.mutedCenterCell.setAlignment(HorizontalAlignment.CENTER);
      this.mutedCenterCell.setVerticalAlignment(VerticalAlignment.CENTER);
      applyBorders(this.mutedCenterCell);

      this.intCell = wb.createCellStyle();
      this.intCell.setAlignment(HorizontalAlignment.RIGHT);
      this.intCell.setVerticalAlignment(VerticalAlignment.CENTER);
      this.intCell.setDataFormat(intFormat);
      applyBorders(this.intCell);

      this.currencyCell = wb.createCellStyle();
      this.currencyCell.setAlignment(HorizontalAlignment.RIGHT);
      this.currencyCell.setVerticalAlignment(VerticalAlignment.CENTER);
      this.currencyCell.setDataFormat(inrFormat);
      applyBorders(this.currencyCell);

      this.totalLabel = wb.createCellStyle();
      this.totalLabel.setFont(boldFont);
      this.totalLabel.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
      this.totalLabel.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      this.totalLabel.setVerticalAlignment(VerticalAlignment.CENTER);
      applyBorders(this.totalLabel);

      this.totalInt = wb.createCellStyle();
      this.totalInt.setFont(boldFont);
      this.totalInt.setAlignment(HorizontalAlignment.RIGHT);
      this.totalInt.setVerticalAlignment(VerticalAlignment.CENTER);
      this.totalInt.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
      this.totalInt.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      this.totalInt.setDataFormat(intFormat);
      applyBorders(this.totalInt);

      this.totalCurrency = wb.createCellStyle();
      this.totalCurrency.setFont(boldFont);
      this.totalCurrency.setAlignment(HorizontalAlignment.RIGHT);
      this.totalCurrency.setVerticalAlignment(VerticalAlignment.CENTER);
      this.totalCurrency.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
      this.totalCurrency.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      this.totalCurrency.setDataFormat(inrFormat);
      applyBorders(this.totalCurrency);
    }

    private static void applyBorders(CellStyle style) {
      style.setBorderTop(BorderStyle.THIN);
      style.setBorderBottom(BorderStyle.THIN);
      style.setBorderLeft(BorderStyle.THIN);
      style.setBorderRight(BorderStyle.THIN);
      style.setTopBorderColor(IndexedColors.GREY_40_PERCENT.getIndex());
      style.setBottomBorderColor(IndexedColors.GREY_40_PERCENT.getIndex());
      style.setLeftBorderColor(IndexedColors.GREY_40_PERCENT.getIndex());
      style.setRightBorderColor(IndexedColors.GREY_40_PERCENT.getIndex());
    }
  }
}
