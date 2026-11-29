package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record PurchaseReceiptUpdateRequest(
        @NotNull(message = "Phiên bản phiếu nhập (rowVersion) là bắt buộc.")
        Long rowVersion,
        @NotEmpty(message = "Phiếu nhập phải có ít nhất một dòng sản phẩm.")
        List<@Valid PurchaseReceiptItemRequest> items,
        String operationRequestId
) {
}
