package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record SupplierResponse(
        Long id,
        String code,
        String name,
        String phone,
        String email,
        String status,
        Long rowVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
