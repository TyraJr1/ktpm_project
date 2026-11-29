package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank(message = "Mã sản phẩm không được để trống.")
        String code,
        @NotBlank(message = "Tên sản phẩm không được để trống.")
        String name,
        @NotNull(message = "Danh mục là bắt buộc.")
        Long categoryId,
        @NotBlank(message = "Đơn vị tính không được để trống.")
        String unit,
        @NotNull(message = "Giá bán không được để trống.")
        BigDecimal salePrice,
        String imagePath,
        Integer stockQuantity,
        Long rowVersion,
        String operationRequestId
) {
}
