package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;

public record PaymentEventUpdateRequest(
        String operationRequestId,
        BigDecimal amount,
        @NotBlank(message = "Trạng thái xác minh thanh toán là bắt buộc.")
        String verificationStatus,
        String externalReference,
        String evidenceNote
) {
}
