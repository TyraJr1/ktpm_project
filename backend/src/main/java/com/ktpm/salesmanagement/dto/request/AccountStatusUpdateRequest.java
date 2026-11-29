package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AccountStatusUpdateRequest(
        @NotBlank(message = "Trạng thái không được để trống.")
        String status,
        @NotNull(message = "Phiên bản dữ liệu (rowVersion) là bắt buộc.")
        Long rowVersion,
        String operationRequestId
) {
}
