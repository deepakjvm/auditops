package com.adjectus.silver.dto;

import java.util.List;

public record PendingClientShow(
    Long id,
    String name,
    String regionalBizMgr,
    String rbmNum,
    List<PendingClientAudit> audits) {
}
