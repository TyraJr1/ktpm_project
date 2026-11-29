package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;

public record AccountCreateRequest(
        @NotBlank(message = "Tên đăng nhập không được để trống.")
        String username,
        @NotBlank(message = "Họ tên không được để trống.")
        String fullName,
        String phone,
        String email,
        @NotBlank(message = "Vai trò không được để trống.")
        String role,
        String operationRequestId
) {
}
