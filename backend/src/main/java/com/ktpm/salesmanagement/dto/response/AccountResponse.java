package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record AccountResponse(
        Long id,
        String username,
        String fullName,
        String phone,
        String email,
        String role,
        String status,
        boolean mustChangePassword,
        Long rowVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
