package com.ktpm.salesmanagement.dto.response;

public record TopProductResponse(
        int rank,
        Long productId,
        String productCode,
        String productName,
        String unit,
        String imagePath,
        long totalQuantity
) {
}
