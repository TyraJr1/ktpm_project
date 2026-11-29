package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;

public record SupplierRequest(
        @NotBlank(message = "Mã nhà cung cấp không được để trống.")
        String code,
        @NotBlank(message = "Tên nhà cung cấp không được để trống.")
        String name,
        String phone,
        String email,
        Long rowVersion,
        String operationRequestId
) {
}
