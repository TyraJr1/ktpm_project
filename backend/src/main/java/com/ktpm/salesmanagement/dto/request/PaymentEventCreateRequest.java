package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;

public record PaymentEventCreateRequest(
        String operationRequestId,
        @NotBlank(message = "Loại sự kiện thanh toán là bắt buộc.")
        String eventType,
        BigDecimal amount,
        @NotBlank(message = "Trạng thái xác minh thanh toán là bắt buộc.")
        String verificationStatus,
        String externalReference,
        String evidenceNote
) {
}
