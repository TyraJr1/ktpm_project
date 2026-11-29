package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record OperationStatusResponse(
        String id,
        String operationType,
        String status,
        String errorCode,
        String actorName,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt,
        String resultPayload
) {
}
