package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SaleRequestResponse(
        Long id,
        String requestCode,
        Long customerId,
        String customerName,
        String customerPhone,
        String paymentMethod,
        BigDecimal totalAmount,
        String saleStatus,
        String handoverStatus,
        String changeStatus,
        Long createdById,
        String createdByName,
        Long rowVersion,
        Instant closedAt,
        Instant updatedAt,
        List<SaleRequestItemResponse> items,
        List<PaymentEventResponse> paymentEvents,
        BigDecimal verifiedReceivedAmount,
        BigDecimal verifiedRefundedAmount,
        BigDecimal changeAmount,
        boolean paymentReady,
        boolean hasUnknownPaymentEvent,
        Long orderId,
        String orderCode,
        Long invoiceId,
        String invoiceCode
) {
}
