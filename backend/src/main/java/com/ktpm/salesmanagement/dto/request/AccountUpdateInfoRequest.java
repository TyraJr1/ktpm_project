package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AccountUpdateInfoRequest(
        @NotBlank(message = "Họ tên không được để trống.")
        String fullName,
        String phone,
        String email,
        @NotNull(message = "Phiên bản dữ liệu (rowVersion) là bắt buộc.")
        Long rowVersion,
        String operationRequestId
) {
}
