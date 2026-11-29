package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record CategoryResponse(
        Long id,
        String name,
        String status,
        long productCount,
        Long rowVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
