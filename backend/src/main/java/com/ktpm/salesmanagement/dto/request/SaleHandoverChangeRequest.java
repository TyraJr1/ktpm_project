package com.ktpm.salesmanagement.dto.request;

import java.math.BigDecimal;

public record SaleHandoverChangeRequest(
        String operationRequestId,
        String handoverStatus,
        String changeStatus,
        BigDecimal changeReturnedAmount,
        String note
) {
}
