package com.adjectus.silver.dto.request;

import org.springframework.web.multipart.MultipartFile;

public record ProformaCreateRequest(String number, Integer amount, MultipartFile auditsFile) {}
