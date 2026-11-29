package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotNull;

public record PurchaseReceiptConfirmRequest(
        @NotNull(message = "Phiên bản phiếu nhập (rowVersion) là bắt buộc.")
        Long rowVersion,
        String operationRequestId
) {
}
