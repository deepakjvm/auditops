package com.adjectus.auditops.client.dto;

import java.util.List;
import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.client.Client;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClientResponse {
  private Long id;
  private String name;
  private String regionalBizMgr;
  private String rbmNum;
  private ProjectManager createdByPm;
  private BusinessHead createdByBh;
  private Boolean active;
  private Boolean hasOngoingAudits;
  private List<Brand> brands;

  public static ClientResponse from(Client client, boolean hasOngoingAudits) {
    return from(client, hasOngoingAudits, java.util.Collections.emptyList());
  }

  public static ClientResponse from(Client client, boolean hasOngoingAudits, List<Brand> brands) {
    if (client == null) return null;
    return ClientResponse.builder()
        .id(client.getId())
        .name(client.getName())
        .regionalBizMgr(client.getRegionalBizMgr())
        .rbmNum(client.getRbmNum())
        .createdByPm(client.getCreatedByPm())
        .createdByBh(client.getCreatedByBh())
        .active(client.getActive())
        .hasOngoingAudits(hasOngoingAudits)
        .brands(brands != null ? brands : java.util.Collections.emptyList())
        .build();
  }
}
