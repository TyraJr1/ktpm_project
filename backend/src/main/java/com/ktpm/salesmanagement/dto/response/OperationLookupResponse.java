package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;
import java.util.List;

public record OperationLookupResponse(
        String operationRequestId,
        String operationType,
        String status,
        String errorCode,
        String actorName,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt,
        String resultPayload,
        String guidance,
        PurchaseReceiptSummaryResponse receipt,
        List<StockMovementResponse> movements
) {
}
