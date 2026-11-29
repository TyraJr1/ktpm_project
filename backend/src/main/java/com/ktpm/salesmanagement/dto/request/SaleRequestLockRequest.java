package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record SaleRequestLockRequest(
        String operationRequestId,
        Long customerId,
        @NotBlank(message = "Phương thức thanh toán không được để trống.")
        String paymentMethod,
        @NotEmpty(message = "Giỏ hàng phải có ít nhất một sản phẩm.")
        List<@Valid SaleRequestItemInput> items
) {
}
