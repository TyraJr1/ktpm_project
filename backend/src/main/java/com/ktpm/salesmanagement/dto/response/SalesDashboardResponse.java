package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SalesDashboardResponse(
        Instant retrievedAt,
        BigDecimal todayRevenue,
        long todayInvoiceCount,
        long activeProductCount,
        long totalCustomerCount,
        long pendingReconciliationCount,
        List<InvoiceSummaryResponse> recentInvoices
) {
}
