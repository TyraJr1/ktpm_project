package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record PurchaseReceiptItemRequest(
        @NotNull(message = "Mã sản phẩm là bắt buộc.")
        Long productId,
        @NotNull(message = "Số lượng nhập là bắt buộc.")
        @Min(value = 1, message = "Số lượng nhập phải là số nguyên dương.")
        Integer quantity,
        @NotNull(message = "Đơn giá nhập là bắt buộc.")
        BigDecimal unitCost
) {
}
