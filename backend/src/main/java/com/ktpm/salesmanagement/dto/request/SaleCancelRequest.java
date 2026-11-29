package com.ktpm.salesmanagement.dto.request;

public record SaleCancelRequest(
        String operationRequestId,
        String note
) {
}
