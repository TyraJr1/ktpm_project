package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.dto.response.InventoryReportResponse;
import com.ktpm.salesmanagement.dto.response.ReportSummaryResponse;
import com.ktpm.salesmanagement.dto.response.TopProductsReportResponse;
import com.ktpm.salesmanagement.service.AdminReportService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportController {

    private final AdminReportService service;

    public AdminReportController(AdminReportService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    public ReportSummaryResponse summary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return service.getSummary(fromDate, toDate);
    }

    @GetMapping("/top-products")
    public TopProductsReportResponse topProducts(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit
    ) {
        return service.getTopProducts(fromDate, toDate, limit);
    }

    @GetMapping("/inventory")
    public InventoryReportResponse inventory(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String alertLevel,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.getInventory(query, alertLevel, PageRequest.of(page, size));
    }
}
