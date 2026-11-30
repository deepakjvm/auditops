package com.adjectus.auditops.brand.dto;

import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.Commercial;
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
public class BrandResponse {
  private Long id;
  private String name;
  private Client client;
  private Commercial currentCommercial;

  public static BrandResponse from(Brand b) {
    if (b == null) return null;
    return BrandResponse.builder()
        .id(b.getId())
        .name(b.getName())
        .client(b.getClient())
        .currentCommercial(b.getCurrentCommercial())
        .build();
  }
}
