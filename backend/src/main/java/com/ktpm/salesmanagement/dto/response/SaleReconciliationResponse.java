package com.ktpm.salesmanagement.dto.response;

import java.util.List;

public record SaleReconciliationResponse(
        String requestCode,
        String commitState,
        String guidance,
        SaleRequestResponse saleRequest,
        InvoiceDetailResponse invoice,
        List<OperationStatusResponse> operations
) {
}
