package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record AdminDashboardResponse(
        Instant retrievedAt,
        long totalCategories,
        long totalProducts,
        long totalSuppliers,
        long totalAccounts,
        long totalStockQuantity,
        long totalCompletedInvoices,
        long stockAnomalyCount
) {
}
