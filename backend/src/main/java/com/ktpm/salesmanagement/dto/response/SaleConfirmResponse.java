package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record SaleConfirmResponse(
        String operationRequestId,
        String requestCode,
        Long orderId,
        String orderCode,
        Long invoiceId,
        String invoiceCode,
        String saleStatus,
        String handoverStatus,
        String changeStatus,
        String paymentMethod,
        BigDecimal totalAmount,
        BigDecimal verifiedReceivedAmount,
        BigDecimal changeAmount,
        Instant createdAt,
        InvoiceDetailResponse invoice
) {
}
