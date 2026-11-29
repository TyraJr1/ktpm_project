package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AccountRoleUpdateRequest(
        @NotBlank(message = "Vai trò không được để trống.")
        String role,
        @NotNull(message = "Phiên bản dữ liệu (rowVersion) là bắt buộc.")
        Long rowVersion,
        String operationRequestId
) {
}
