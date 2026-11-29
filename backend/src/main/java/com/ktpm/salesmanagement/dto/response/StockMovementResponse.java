package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record StockMovementResponse(
        Long id,
        Long productId,
        String productCode,
        String productName,
        String unit,
        String productStatus,
        String movementType,
        Integer quantityChange,
        Integer stockBefore,
        Integer stockAfter,
        Long stockVersionAfter,
        Long receiptId,
        String receiptCode,
        Long orderId,
        String orderCode,
        String operationRequestId,
        String reason,
        Long performedById,
        String performedByName,
        Instant createdAt,
        boolean formulaAnomaly
) {
}
