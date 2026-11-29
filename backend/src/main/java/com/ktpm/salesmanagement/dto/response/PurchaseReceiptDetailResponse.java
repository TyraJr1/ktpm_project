package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PurchaseReceiptDetailResponse(
        Long id,
        String receiptCode,
        Long supplierId,
        String supplierCode,
        String supplierName,
        String status,
        BigDecimal totalAmount,
        Long createdById,
        String createdByName,
        Long confirmedById,
        String confirmedByName,
        Long rowVersion,
        Instant createdAt,
        Instant updatedAt,
        Instant confirmedAt,
        List<PurchaseReceiptLineResponse> items
) {
}
