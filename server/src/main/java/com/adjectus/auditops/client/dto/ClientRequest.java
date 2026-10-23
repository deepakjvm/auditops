package com.adjectus.auditops.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ClientRequest(
    String name, String regionalBizMgr, String rbmNum, List<Object> brands, Boolean active) {
  public ClientRequest(String name, String regionalBizMgr, String rbmNum) {
    this(name, regionalBizMgr, rbmNum, null, null);
  }

  public ClientRequest(String name, String regionalBizMgr, String rbmNum, List<Object> brands) {
    this(name, regionalBizMgr, rbmNum, brands, null);
  }

  public List<String> extractBrandNames() {
    if (brands == null) return List.of();
    List<String> names = new ArrayList<>();
    for (Object b : brands) {
      if (b instanceof String s && !s.isBlank()) {
        names.add(s.trim());
      } else if (b instanceof Map<?, ?> m) {
        Object nameObj = m.get("name");
        if (nameObj != null && !nameObj.toString().isBlank()) {
          names.add(nameObj.toString().trim());
        }
      }
    }
    return names;
  }
}
