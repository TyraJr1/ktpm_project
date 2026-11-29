package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String categoryStatus,
        String code,
        String name,
        String unit,
        BigDecimal salePrice,
        Integer stockQuantity,
        Long stockVersion,
        String alertLevel,
        String alertLabel,
        String imagePath,
        String status,
        Long rowVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
