package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CustomerPurchaseHistoryItemResponse(
        Long orderId,
        String orderCode,
        Long invoiceId,
        String invoiceCode,
        Instant createdAt,
        String paymentMethod,
        BigDecimal totalAmount,
        String invoiceStatus,
        String sellerName,
        List<InvoiceLineResponse> items
) {
}
