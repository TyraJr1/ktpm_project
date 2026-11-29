package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record StockOutboundRequest(
        @NotNull(message = "Sản phẩm là bắt buộc.")
        Long productId,
        @NotNull(message = "Số lượng xuất là bắt buộc.")
        @Min(value = 1, message = "Số lượng xuất phải là số nguyên dương.")
        Integer quantity,
        @NotBlank(message = "Lý do xuất kho không được để trống.")
        String reason,
        String operationRequestId
) {
}
