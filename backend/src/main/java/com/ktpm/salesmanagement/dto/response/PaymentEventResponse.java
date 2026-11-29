package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentEventResponse(
        Long id,
        String eventType,
        BigDecimal amount,
        String verificationStatus,
        String externalReference,
        String evidenceNote,
        Long recordedById,
        String recordedByName,
        Long verifiedById,
        String verifiedByName,
        Instant createdAt,
        Instant verifiedAt
) {
}
