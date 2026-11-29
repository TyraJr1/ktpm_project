package com.ktpm.salesmanagement.dto.response;

public record StockAuditCheckResponse(
        Long productId,
        String productCode,
        String productName,
        String unit,
        Long expectedStockVersion,
        Long currentStockVersion,
        Integer expectedStockQuantity,
        Integer currentStockQuantity,
        Integer actualQuantity,
        Integer difference,
        boolean checkpointValid,
        boolean requiresReason,
        String message
) {
}
