package com.adjectus.auditops.vendor.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VendorRequest(
    String name,
    String phoneNum,
    String agreementUrl,
    String commercialUrl,
    Object variables,
    Boolean active,
    Integer fee,
    Integer dayFee,
    Integer nightFee) {

  private static final ObjectMapper mapper = new ObjectMapper();

  public VendorRequest(
      String name,
      String phoneNum,
      String agreementUrl,
      String commercialUrl,
      Object variables,
      Boolean active) {
    this(name, phoneNum, agreementUrl, commercialUrl, variables, active, null, null, null);
  }

  public VendorRequest(String name, String phoneNum) {
    this(name, phoneNum, null, null, null, null, null, null, null);
  }

  public VendorRequest(String name, String phoneNum, Object variables) {
    this(name, phoneNum, null, null, variables, null, null, null, null);
  }

  public VendorRequest(
      String name, String phoneNum, String agreementUrl, String commercialUrl, Object variables) {
    this(name, phoneNum, agreementUrl, commercialUrl, variables, null, null, null, null);
  }

  public record VariableItem(String name, String phoneNum) {}

  public List<VariableItem> extractVariables() {
    if (variables == null) return List.of();
    List<VariableItem> items = new ArrayList<>();
    if (variables instanceof List<?> list) {
      for (Object v : list) {
        if (v instanceof Map<?, ?> m) {
          Object n = m.get("name");
          Object p = m.get("phoneNum");
          if (n != null && !n.toString().isBlank()) {
            items.add(new VariableItem(n.toString().trim(), p != null ? p.toString().trim() : ""));
          }
        }
      }
    } else if (variables instanceof String str && !str.isBlank()) {
      try {
        List<?> list = mapper.readValue(str, List.class);
        for (Object v : list) {
          if (v instanceof Map<?, ?> m) {
            Object n = m.get("name");
            Object p = m.get("phoneNum");
            if (n != null && !n.toString().isBlank()) {
              items.add(new VariableItem(n.toString().trim(), p != null ? p.toString().trim() : ""));
            }
          }
        }
      } catch (Exception ignored) {
      }
    }
    return items;
  }
}
