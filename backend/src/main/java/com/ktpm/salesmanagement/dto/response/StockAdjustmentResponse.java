package com.ktpm.salesmanagement.dto.response;

public record StockAdjustmentResponse(
        String operationRequestId,
        Long productId,
        String productCode,
        String productName,
        Integer stockBefore,
        Integer actualQuantity,
        Integer difference,
        Integer stockAfter,
        Long stockVersionAfter,
        boolean adjusted,
        String message,
        StockMovementResponse movement
) {
}
