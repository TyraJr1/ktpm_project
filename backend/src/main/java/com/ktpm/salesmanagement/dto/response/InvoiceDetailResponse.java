package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record InvoiceDetailResponse(
        Long id,
        String invoiceCode,
        Instant issuedAt,
        Long orderId,
        String orderCode,
        Instant orderCreatedAt,
        Long customerId,
        String customerName,
        String customerPhone,
        String sellerName,
        BigDecimal totalAmount,
        String paymentMethod,
        String status,
        List<InvoiceLineResponse> items
) {
}
