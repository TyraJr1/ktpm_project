package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record InventoryReportResponse(
        Instant retrievedAt,
        boolean hasAnomaly,
        long anomalyCount,
        PageResponse<InventoryItemResponse> page
) {
}
