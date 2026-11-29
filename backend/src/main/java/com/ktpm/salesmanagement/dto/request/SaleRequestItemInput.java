package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record SaleRequestItemInput(
        @NotNull(message = "Mã sản phẩm là bắt buộc.")
        Long productId,
        @NotNull(message = "Số lượng là bắt buộc.")
        @Min(value = 1, message = "Số lượng bán phải là số nguyên dương.")
        Integer quantity,
        BigDecimal expectedUnitPrice
) {
}
