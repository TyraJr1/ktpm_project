package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;

public record PurchaseReceiptLineResponse(
        Long id,
        Long productId,
        String productCode,
        String productName,
        String unit,
        Integer quantity,
        BigDecimal unitCost,
        BigDecimal lineTotal
) {
}
