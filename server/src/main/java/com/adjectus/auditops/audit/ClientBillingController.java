package com.adjectus.auditops.audit;

import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse;
import com.adjectus.auditops.audit.dto.ClientBrandBillingRow;
import com.adjectus.auditops.common.util.RaQueryParser;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@RestController
public class ClientBillingController {

  private static final ObjectMapper mapper = new ObjectMapper();

  private final ClientBillingService clientBillingService;
  private final ClientBillingWorksheetService worksheetService;

  public ClientBillingController(
      ClientBillingService clientBillingService,
      ClientBillingWorksheetService worksheetService) {
    this.clientBillingService = clientBillingService;
    this.worksheetService = worksheetService;
  }

  @GetMapping("/api/client-billing")
  public ResponseEntity<List<ClientBrandBillingRow>> getClientBillingRows(
      @RequestParam(required = false) Long clientId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter) {

    Long effectiveClientId = clientId;
    LocalDate effectiveFrom = from;
    LocalDate effectiveTo = to;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode node = mapper.readTree(filter);
        if (effectiveClientId == null && node.has("clientId") && !node.get("clientId").isNull()) {
          long parsed = node.get("clientId").asLong();
          if (parsed > 0) {
            effectiveClientId = parsed;
          }
        }
        if (node.has("dateRange") && !node.get("dateRange").isNull()) {
          JsonNode dr = node.get("dateRange");
          if (effectiveFrom == null
              && dr.has("from")
              && !dr.get("from").isNull()
              && !dr.get("from").asText().isBlank()) {
            effectiveFrom = LocalDate.parse(dr.get("from").asText().trim());
          }
          if (effectiveTo == null
              && dr.has("to")
              && !dr.get("to").isNull()
              && !dr.get("to").asText().isBlank()) {
            effectiveTo = LocalDate.parse(dr.get("to").asText().trim());
          }
        }
      } catch (Exception ignored) {
      }
    }

    if (effectiveFrom != null && effectiveTo == null) {
      effectiveTo = effectiveFrom;
    }

    List<ClientBrandBillingRow> rows =
        new ArrayList<>(
            clientBillingService.getClientBrandBillingRows(
                effectiveClientId, effectiveFrom, effectiveTo));

    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        Sort sorting = RaQueryParser.parseSort(sort);
        for (Sort.Order order : sorting) {
          Comparator<ClientBrandBillingRow> comp = comparatorForField(order.getProperty());
          if (comp != null) {
            if (order.isDescending()) {
              comp = comp.reversed();
            }
            rows.sort(
                comp.thenComparing(
                        r -> r.clientName() != null ? r.clientName() : "",
                        String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(
                        r -> r.brandName() != null ? r.brandName() : "",
                        String.CASE_INSENSITIVE_ORDER));
            break;
          }
        }
      } catch (Exception ignored) {
      }
    }

    int total = rows.size();
    int start = 0;
    int end = total > 0 ? total - 1 : 0;
    List<ClientBrandBillingRow> pageRows = rows;
    if (range != null && !range.isBlank()) {
      try {
        long[] rangeValues = RaQueryParser.parseRange(range);
        start = (int) Math.max(0, Math.min(rangeValues[0], total));
        end = (int) Math.min(rangeValues[1], total > 0 ? total - 1 : 0);
        if (start <= end && start < total) {
          pageRows = rows.subList(start, end + 1);
        } else {
          pageRows = List.of();
        }
      } catch (Exception ignored) {
      }
    }

    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "client-billing " + start + "-" + end + "/" + total);
    return ResponseEntity.ok().headers(headers).body(pageRows);
  }

  @GetMapping("/api/client-billing/calculation")
  public ResponseEntity<ClientBillingCalculationResponse> getClientBillingCalculation(
      @RequestParam Long clientId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(
        clientBillingService.getClientBillingCalculation(clientId, from, to));
  }

  @GetMapping("/api/client-billing/worksheet")
  public ResponseEntity<byte[]> downloadBillingWorksheet(
      @RequestParam Long clientId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false, defaultValue = "finance") String type)
      throws IOException {
    boolean isClientWorksheet = "client".equalsIgnoreCase(type != null ? type.trim() : "");
    ClientBillingCalculationResponse data =
        isClientWorksheet
            ? clientBillingService.getClientBillingCalculationForClientWorksheet(clientId, from, to)
            : clientBillingService.getClientBillingCalculationForWorksheet(clientId, from, to);
    byte[] xlsxBytes =
        isClientWorksheet
            ? worksheetService.generateClientWorksheet(data)
            : worksheetService.generateWorksheet(data);

    String clientSlug =
        (data.clientName() != null ? data.clientName() : "client-" + clientId)
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("(^-|-$)", "");
    if (clientSlug.isBlank()) {
      clientSlug = "client-" + clientId;
    }

    String durationPart;
    if (data.fromDate() != null && data.toDate() != null) {
      durationPart = data.fromDate() + "_to_" + data.toDate();
    } else if (data.fromDate() != null) {
      durationPart = "from_" + data.fromDate();
    } else {
      durationPart = "all-time";
    }

    String prefix = isClientWorksheet ? "billing-for-client-" : "billing-worksheet-";
    String filename = prefix + clientSlug + "-" + durationPart + ".xlsx";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(xlsxBytes);
  }

  private static Comparator<ClientBrandBillingRow> comparatorForField(String field) {
    if (field == null) return null;
    return switch (field) {
      case "clientName", "client" ->
          Comparator.comparing(
              r -> r.clientName() != null ? r.clientName() : "",
              String.CASE_INSENSITIVE_ORDER);
      case "brandName", "brand" ->
          Comparator.comparing(
              r -> r.brandName() != null ? r.brandName() : "",
              String.CASE_INSENSITIVE_ORDER);
      case "commercialNo" ->
          Comparator.comparing(
              r -> r.commercialNo() != null ? r.commercialNo() : "",
              String.CASE_INSENSITIVE_ORDER);
      case "commercialType" ->
          Comparator.comparing(
              r -> r.commercialType() != null ? r.commercialType() : "",
              String.CASE_INSENSITIVE_ORDER);
      case "commercialSummary" ->
          Comparator.comparing(
              r -> r.commercialSummary() != null ? r.commercialSummary() : "",
              String.CASE_INSENSITIVE_ORDER);
      case "completedAuditCount", "completedAudits", "auditCount", "noOfAudits" ->
          Comparator.comparingLong(ClientBrandBillingRow::completedAuditCount);
      case "pendingAuditCount", "pendingAudits" ->
          Comparator.comparingLong(ClientBrandBillingRow::pendingAuditCount);
      default -> null;
    };
  }
}
