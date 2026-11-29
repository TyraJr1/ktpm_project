package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;

public record SaleRequestItemResponse(
        Long id,
        Long productId,
        String productCode,
        String productName,
        String unit,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal
) {
}
