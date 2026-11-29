package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record StockCheckpointResponse(
        Long productId,
        String productCode,
        String productName,
        String unit,
        String productStatus,
        Integer stockQuantity,
        Long stockVersion,
        Instant retrievedAt
) {
}
