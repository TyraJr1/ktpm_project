package com.ktpm.salesmanagement.service;

import com.ktpm.salesmanagement.dto.response.InventoryReportResponse;
import com.ktpm.salesmanagement.dto.response.ReportSummaryResponse;
import com.ktpm.salesmanagement.dto.response.TopProductsReportResponse;
import java.time.LocalDate;
import org.springframework.data.domain.Pageable;

public interface AdminReportService {
    ReportSummaryResponse getSummary(LocalDate fromDate, LocalDate toDate);

    TopProductsReportResponse getTopProducts(LocalDate fromDate, LocalDate toDate, int limit);

    InventoryReportResponse getInventory(String query, String alertLevel, Pageable pageable);
}
