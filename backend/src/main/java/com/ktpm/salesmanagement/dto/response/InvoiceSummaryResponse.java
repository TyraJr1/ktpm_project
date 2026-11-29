package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record InvoiceSummaryResponse(
        Long id,
        String invoiceCode,
        Instant issuedAt,
        String orderCode,
        Long customerId,
        String customerName,
        BigDecimal totalAmount,
        String paymentMethod,
        String status
) {
}
