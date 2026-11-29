package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;
import java.util.List;

public record WarehouseDashboardResponse(
        Instant retrievedAt,
        long totalProducts,
        long totalStockQuantity,
        long outOfStockCount,
        long lowStockCount,
        long anomalyStockCount,
        long pendingReceiptCount,
        List<StockMovementResponse> recentMovements
) {
}
