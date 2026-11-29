package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotNull;

public record AccountResetPasswordRequest(
        @NotNull(message = "Phiên bản dữ liệu (rowVersion) là bắt buộc.")
        Long rowVersion,
        String operationRequestId
) {
}
