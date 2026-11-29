package com.ktpm.salesmanagement.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ReportSummaryResponse(
        LocalDate fromDate,
        LocalDate toDate,
        Instant retrievedAt,
        BigDecimal totalRevenue,
        long invoiceCount,
        boolean hasData
) {
}
