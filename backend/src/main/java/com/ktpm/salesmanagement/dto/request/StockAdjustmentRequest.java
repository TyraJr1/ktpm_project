package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StockAdjustmentRequest(
        @NotNull(message = "Sản phẩm là bắt buộc.")
        Long productId,
        @NotNull(message = "Mốc biến động tồn kho (expectedStockVersion) là bắt buộc.")
        Long expectedStockVersion,
        @NotNull(message = "Tồn kho tại mốc (expectedStockQuantity) là bắt buộc.")
        Integer expectedStockQuantity,
        @NotNull(message = "Số lượng thực tế là bắt buộc.")
        @Min(value = 0, message = "Số lượng kiểm kê thực tế phải lớn hơn hoặc bằng 0.")
        Integer actualQuantity,
        String reason,
        String operationRequestId
) {
}
