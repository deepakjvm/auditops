package com.adjectus.silver.controller;

import com.adjectus.silver.dto.filter.PiAuditFilters;
import com.adjectus.silver.dto.filter.ProformaFilters;
import com.adjectus.silver.dto.request.ProformaCreateRequest;
import com.adjectus.silver.dto.response.PiAuditLi;
import com.adjectus.silver.dto.response.PiShow;
import com.adjectus.silver.dto.response.ProformaClientLi;
import com.adjectus.silver.dto.response.ProformaCreateResponse;
import com.adjectus.silver.dto.response.ProformaShow;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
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
    Page<ProformaClientLi> page = svc.getProformaLis(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "proformaListItems "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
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
  ProformaCreateResponse createProforma(@RequestParam ProformaCreateRequest reqBody)
      throws IOException {
    return svc.createProforma(reqBody.number(), reqBody.amount(), reqBody.auditsFile());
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
  ResponseEntity<List<PiAuditLi>> getProformaAudits(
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

    Page<PiAuditLi> page = svc.getProformaAudits(id, filters, pageable);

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
