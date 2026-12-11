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
import com.adjectus.auditops.proforma.dto.PiAuditFilters;
import com.adjectus.auditops.proforma.dto.PiAuditResponse;
import com.adjectus.auditops.proforma.dto.PiShow;
import com.adjectus.auditops.proforma.dto.ProformaClientLi;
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
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    String sortField = parsedSort != null && parsedSort.length > 0 ? parsedSort[0] : "id";
    String sortDir = parsedSort != null && parsedSort.length > 1 ? parsedSort[1] : "DESC";
    Sort sorting =
        "ASC".equalsIgnoreCase(sortDir)
            ? Sort.by(sortField).ascending()
            : Sort.by(sortField).descending();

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

  @GetMapping(value = {"/api/proformas/{id}/document", "/api/proformas/{id}/invoice-document"})
  public ResponseEntity<?> getInvoiceDocument(@PathVariable Long id) {
    return svc.getInvoiceDocument(id);
  }

  @GetMapping(
      value = {"/api/proformas/{id}/purchase-order", "/api/proformas/{id}/purchase-order-document"})
  public ResponseEntity<?> getPurchaseOrderDocument(@PathVariable Long id) {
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
