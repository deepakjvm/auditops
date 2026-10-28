package com.adjectus.auditops.proforma;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.proforma.dto.AuditsValidationResponse;
import com.adjectus.auditops.proforma.dto.PiAuditFilters;
import com.adjectus.auditops.proforma.dto.PiAuditResponse;
import com.adjectus.auditops.proforma.dto.PiShow;
import com.adjectus.auditops.proforma.dto.ProformaClientLi;
import com.adjectus.auditops.proforma.dto.ProformaCreateRequest;
import com.adjectus.auditops.proforma.dto.ProformaCreateResponse;
import com.adjectus.auditops.proforma.dto.ProformaFilters;
import com.adjectus.auditops.proforma.dto.ProformaShow;
import com.adjectus.auditops.proforma.dto.ProformaSummaryResponse;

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
        Map.of(
            "id",
            "a.store.brand.client.id",
            "clientName",
            "a.store.brand.client.name",
            "auditsCnt",
            "Count(*)",
            "totalAmount",
            "Sum(a.proforma.amount))");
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

  @GetMapping("/api/proformas")
  public ResponseEntity<List<ProformaShow>> getProformas(
      @RequestParam(required = false, defaultValue = "[0,24]") String range,
      @RequestParam(required = false, defaultValue = "[\"id\",\"ASC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    Map<String, String> fieldMap =
        Map.of(
            "id", "id",
            "proformaNum", "number",
            "number", "number",
            "proformaAmt", "amount",
            "amount", "amount",
            "creationDate", "creationDate");
    Sort sorting = getSorting(sort, fieldMap);

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    ProformaFilters filters =
        (filter != null && !filter.isBlank() && !filter.equals("{}"))
            ? mapper.readValue(filter, ProformaFilters.class)
            : new ProformaFilters(null, null, null, null, null, null, null);

    Page<ProformaShow> page = svc.getAllProformas(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "proformas "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  private Sort getSorting(String sort, Map<String, String> fieldMap) {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    String field = fieldMap.getOrDefault(parsedSort[0], "id");
    return parsedSort[1].equals("ASC") ? Sort.by(field).ascending() : Sort.by(field).descending();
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
      @RequestParam(value = "invoiceDocumentFile", required = false)
          MultipartFile invoiceDocFileFallback,
      @RequestParam(value = "document", required = false) MultipartFile docFallback,
      @RequestParam(value = "purchaseOrderDocument", required = false) MultipartFile poDocFallback,
      @RequestParam(value = "purchaseOrderDocumentFile", required = false)
          MultipartFile poDocFileFallback,
      @RequestParam(value = "purchaseOrder", required = false) MultipartFile poFallback,
      @RequestParam(value = "number", required = false) String numberFallback,
      @RequestParam(value = "amount", required = false) Integer amountFallback,
      @RequestParam(value = "clientId", required = false) Long clientIdFallback,
      @RequestParam(value = "client", required = false) String clientFallback,
      @RequestParam(value = "regionalBizMgr", required = false) String rbmFallback,
      @RequestParam(value = "rbmNum", required = false) String rbmNumFallback)
      throws IOException {
    String number = reqBody != null && reqBody.number() != null ? reqBody.number() : numberFallback;
    Integer amount =
        reqBody != null && reqBody.amount() != null ? reqBody.amount() : amountFallback;
    Long clientId =
        reqBody != null && reqBody.clientId() != null ? reqBody.clientId() : clientIdFallback;
    String clientName =
        reqBody != null && reqBody.client() != null ? reqBody.client() : clientFallback;
    String rbm =
        reqBody != null && reqBody.regionalBizMgr() != null
            ? reqBody.regionalBizMgr()
            : rbmFallback;
    String rbmNum = reqBody != null && reqBody.rbmNum() != null ? reqBody.rbmNum() : rbmNumFallback;
    MultipartFile file = null;
    if (reqBody != null && reqBody.auditsFile() != null) {
      file = reqBody.auditsFile();
    } else if (auditsFileFallback != null) {
      file = auditsFileFallback;
    } else if (auditsFallback != null) {
      file = auditsFallback;
    }
    if (file == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audits file must be provided");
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

    return svc.createProforma(
        number, amount, file, invoiceDoc, purchaseOrderDoc, clientId, clientName, rbm, rbmNum);
  }

  @PostMapping("/api/proformas/validate-audits")
  public AuditsValidationResponse validateAudits(
      @RequestParam(value = "auditsFile", required = false) MultipartFile auditsFile,
      @RequestParam(value = "audits", required = false) MultipartFile auditsFallback,
      @RequestParam(value = "clientId", required = false) Long clientId,
      @RequestParam(value = "client", required = false) String clientName,
      @RequestParam(value = "regionalBizMgr", required = false) String regionalBizMgr,
      @RequestParam(value = "rbmNum", required = false) String rbmNum) {
    MultipartFile file = auditsFile != null ? auditsFile : auditsFallback;
    return svc.validateAuditsFile(file, clientId, clientName, regionalBizMgr, rbmNum);
  }

  @GetMapping("/api/proformas/audits-template")
  public ResponseEntity<byte[]> getAuditsTemplate(
      @RequestParam(value = "isOyo", required = false) Boolean isOyo) throws IOException {
    boolean oyo = Boolean.TRUE.equals(isOyo) || (isOyo == null && svc.isCurrentUserOyoPm());
    byte[] templateBytes = oyo ? svc.generateOyoAuditsTemplate() : svc.generateAuditsTemplate();
    String filename = oyo ? "oyo_audits_template.xlsx" : "audits_template.xlsx";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(templateBytes);
  }

  @GetMapping(value = {"/api/proformas/{id}/document", "/api/proformas/{id}/invoice-document"})
  public ResponseEntity<byte[]> getInvoiceDocument(@PathVariable Long id) {
    return svc.getInvoiceDocument(id);
  }

  @GetMapping(
      value = {"/api/proformas/{id}/purchase-order", "/api/proformas/{id}/purchase-order-document"})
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

  @PutMapping("/api/proformas/{id}/cancel")
  public ResponseEntity<ProformaInvoice> cancelProforma(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> reqBody) {
    String reason =
        (reqBody != null && reqBody.containsKey("reason") && reqBody.get("reason") != null)
            ? reqBody.get("reason").toString()
            : null;
    ProformaInvoice cancelled = svc.cancelProforma(id, reason);
    return ResponseEntity.ok(cancelled);
  }

  @PutMapping({"/api/proformas/bulk-cancel", "/api/proformas/cancel"})
  public ResponseEntity<List<ProformaInvoice>> cancelProformasBulk(
      @RequestBody Map<String, Object> reqBody) {
    List<Long> ids = new java.util.ArrayList<>();
    if (reqBody.containsKey("ids")) {
      ids.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("ids"))));
    }
    if (reqBody.containsKey("proformaIds")) {
      ids.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("proformaIds"))));
    }
    ids = ids.stream().distinct().toList();
    String reason =
        (reqBody.containsKey("reason") && reqBody.get("reason") != null)
            ? reqBody.get("reason").toString()
            : null;
    return ResponseEntity.ok(svc.cancelProformasBulk(ids, reason));
  }
}
