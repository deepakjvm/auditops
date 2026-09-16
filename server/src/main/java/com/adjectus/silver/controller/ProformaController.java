package com.adjectus.silver.controller;

import com.adjectus.silver.dto.filter.PiAuditFilters;
import com.adjectus.silver.dto.filter.ProformaFilters;
import com.adjectus.silver.dto.request.ProformaCreateRequest;
import com.adjectus.silver.dto.response.PiAuditLi;
import com.adjectus.silver.dto.response.PiAuditResponse;
import com.adjectus.silver.dto.response.PiShow;
import com.adjectus.silver.dto.response.ProformaClientLi;
import com.adjectus.silver.dto.response.ProformaCreateResponse;
import com.adjectus.silver.dto.response.ProformaShow;
import com.adjectus.silver.dto.response.ProformaSummaryResponse;
import com.adjectus.silver.service.ProformaService;
import com.adjectus.silver.util.RaQueryParser;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@RestController
public class ProformaController {
  private final ProformaService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public ProformaController(ProformaService proformaService) {
    this.svc = proformaService;
  }

  @GetMapping("/api/proformas/groupedByClient")
  ResponseEntity<List<ProformaClientLi>> getProformaLis(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    Map<String, String> fieldMap =
        Map.of("id", "a.store.brand.client.id", "clientName", "a.store.brand.client.name",
            "auditsCnt", "Count(*)", "totalAmount", "Sum(a.proforma.amount))");
    Sort sorting = getSorting(sort, fieldMap);

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    Map<String, String> filterMap = mapper.readValue(filter, new TypeReference<>() {});
    Page<ProformaClientLi> page = svc.getProformaLis(filterMap.get("q"), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "clientsAndProformas "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/proformas/aggregates", "/api/proformas/summary"})
  public ResponseEntity<ProformaSummaryResponse> getAggregates(
      @RequestParam(required = false) String filter) {
    String clientQry = "";
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        Map<String, String> filterMap = mapper.readValue(filter, new TypeReference<>() {});
        if (filterMap != null && filterMap.containsKey("q") && filterMap.get("q") != null) {
          clientQry = filterMap.get("q").trim();
        }
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(svc.getAggregates(clientQry));
  }

  private Sort getSorting(String sort, Map<String, String> fieldMap) {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    return parsedSort[1].equals("ASC")
        ? Sort.by(fieldMap.get(parsedSort[0])).ascending()
        : Sort.by(fieldMap.get(parsedSort[0])).descending();
  }

  private Pageable getPageable(long[] rangeValues, Sort sorting) {
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    long pageNumber = rangeValues[0] / pageSize;
    return PageRequest.of((int) pageNumber, (int) pageSize, sorting);
  }

  @PostMapping("/api/proformas")
  public ProformaCreateResponse createProforma(
      @ModelAttribute ProformaCreateRequest reqBody,
      @RequestParam(value = "audits", required = false) MultipartFile auditsFallback,
      @RequestParam(value = "auditsFile", required = false) MultipartFile auditsFileFallback,
      @RequestParam(value = "invoiceDocument", required = false) MultipartFile invoiceDocFallback,
      @RequestParam(value = "invoiceDocumentFile", required = false) MultipartFile invoiceDocFileFallback,
      @RequestParam(value = "document", required = false) MultipartFile docFallback,
      @RequestParam(value = "purchaseOrderDocument", required = false) MultipartFile poDocFallback,
      @RequestParam(value = "purchaseOrderDocumentFile", required = false) MultipartFile poDocFileFallback,
      @RequestParam(value = "purchaseOrder", required = false) MultipartFile poFallback,
      @RequestParam(value = "number", required = false) String numberFallback,
      @RequestParam(value = "amount", required = false) Integer amountFallback)
      throws IOException {
    String number = reqBody != null && reqBody.number() != null ? reqBody.number() : numberFallback;
    Integer amount = reqBody != null && reqBody.amount() != null ? reqBody.amount() : amountFallback;
    MultipartFile file = null;
    if (reqBody != null && reqBody.auditsFile() != null) {
      file = reqBody.auditsFile();
    } else if (auditsFileFallback != null) {
      file = auditsFileFallback;
    } else if (auditsFallback != null) {
      file = auditsFallback;
    }
    if (file == null) {
      throw new IllegalArgumentException("Audits file must be provided");
    }

    MultipartFile invoiceDoc = null;
    if (reqBody != null && reqBody.invoiceDocument() != null) {
      invoiceDoc = reqBody.invoiceDocument();
    } else if (invoiceDocFallback != null) {
      invoiceDoc = invoiceDocFallback;
    } else if (invoiceDocFileFallback != null) {
      invoiceDoc = invoiceDocFileFallback;
    } else if (docFallback != null) {
      invoiceDoc = docFallback;
    }

    MultipartFile purchaseOrderDoc = null;
    if (reqBody != null && reqBody.purchaseOrderDocument() != null) {
      purchaseOrderDoc = reqBody.purchaseOrderDocument();
    } else if (poDocFallback != null) {
      purchaseOrderDoc = poDocFallback;
    } else if (poDocFileFallback != null) {
      purchaseOrderDoc = poDocFileFallback;
    } else if (poFallback != null) {
      purchaseOrderDoc = poFallback;
    }

    return svc.createProforma(number, amount, file, invoiceDoc, purchaseOrderDoc);
  }

  @GetMapping(value = {"/api/proformas/{id}/document", "/api/proformas/{id}/invoice-document"})
  public ResponseEntity<byte[]> getInvoiceDocument(@PathVariable Long id) {
    return svc.getInvoiceDocument(id);
  }

  @GetMapping(value = {"/api/proformas/{id}/purchase-order", "/api/proformas/{id}/purchase-order-document"})
  public ResponseEntity<byte[]> getPurchaseOrderDocument(@PathVariable Long id) {
    return svc.getPurchaseOrderDocument(id);
  }

  @GetMapping("/api/proformas/forClient/{clientId}")
  ResponseEntity<List<ProformaShow>> getProformasForClient(
      @PathVariable Long clientId,
      @RequestParam String range,
      @RequestParam String sort,
      @RequestParam String filter)
      throws Exception {
    Map<String, String> fieldMap =
        Map.of(
            "id",
            "id",
            "proformaNum",
            "number",
            "proformaAmt",
            "amount",
            "brands",
            "b.name",
            "auditTypes",
            "st.name",
            "states",
            "c.state",
            "dates",
            "date");
    Sort sorting = getSorting(sort, fieldMap);

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    ProformaFilters filters = mapper.readValue(filter, ProformaFilters.class);
    Page<ProformaShow> page = svc.getProformasForClient(clientId, filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "proformasForClient "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/proformas/{id}/audits")
  ResponseEntity<List<PiAuditResponse>> getProformaAudits(
      @PathVariable Long id,
      @RequestParam String range,
      @RequestParam String sort,
      @RequestParam String filter)
      throws Exception {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    Sort sorting =
        parsedSort[1].equals("ASC")
            ? Sort.by(parsedSort[0]).ascending()
            : Sort.by(parsedSort[0]).descending();

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    PiAuditFilters filters = mapper.readValue(filter, PiAuditFilters.class);

    Page<PiAuditResponse> page = svc.getProformaAudits(id, filters, pageable);

    String contentRange =
        "proformaAudits "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements();
    return ResponseEntity.ok().header("Content-Range", contentRange).body(page.getContent());
  }

  @GetMapping("/api/proformas/{id}")
  PiShow getPi(@PathVariable Long id) {
    return svc.getPi(id);
  }
}
