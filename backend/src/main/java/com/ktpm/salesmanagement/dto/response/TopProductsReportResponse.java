package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record TopProductsReportResponse(
        LocalDate fromDate,
        LocalDate toDate,
        int limit,
        Instant retrievedAt,
        List<TopProductResponse> items
) {
}
