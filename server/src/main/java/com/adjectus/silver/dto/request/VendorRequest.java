package com.adjectus.silver.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VendorRequest(
    String name,
    String phoneNum,
    List<Object> variables
) {
  public VendorRequest(String name, String phoneNum) {
    this(name, phoneNum, null);
  }

  public record VariableItem(String name, String phoneNum) {}

  public List<VariableItem> extractVariables() {
    if (variables == null) return List.of();
    List<VariableItem> items = new ArrayList<>();
    for (Object v : variables) {
      if (v instanceof Map<?, ?> m) {
        Object n = m.get("name");
        Object p = m.get("phoneNum");
        if (n != null && !n.toString().isBlank()) {
          items.add(new VariableItem(n.toString().trim(), p != null ? p.toString().trim() : ""));
        }
      }
    }
    return items;
  }
}
