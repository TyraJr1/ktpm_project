package com.ktpm.salesmanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;

public record SaleRefundRecordRequest(
        String operationRequestId,
        BigDecimal amount,
        @NotBlank(message = "Trạng thái xác minh hoàn tiền là bắt buộc.")
        String verificationStatus,
        String externalReference,
        String evidenceNote
) {
}
