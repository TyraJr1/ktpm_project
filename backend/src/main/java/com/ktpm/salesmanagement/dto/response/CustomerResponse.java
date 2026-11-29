package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record CustomerResponse(
        Long id,
        String fullName,
        String phone,
        String email,
        Long rowVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
