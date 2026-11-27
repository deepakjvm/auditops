package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
import java.util.List;

public record AuditQcMediaResponse(
    Long auditId,
    String storeName,
    String storeCode,
    String cityName,
    String brandName,
    String clientName,
    LocalDate scheduledDate,
    String shift,
    List<AuditQcMediaDto> images,
    List<AuditQcMediaDto> videos,
    AuditQcMediaDto video,
    boolean hasQcMedia,
    int imageCount,
    int videoCount,
    int maxImagesAllowed,
    int maxVideosAllowed) {}
