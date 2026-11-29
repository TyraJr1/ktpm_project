package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;

public record CustomerCreateRequest(
        @NotBlank(message = "Họ tên khách hàng không được để trống.")
        String fullName,
        String phone,
        String email,
        String operationRequestId
) {
}
