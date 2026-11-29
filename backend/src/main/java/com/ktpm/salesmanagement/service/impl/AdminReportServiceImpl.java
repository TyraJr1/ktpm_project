package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.StockAlertLevel;
import com.ktpm.salesmanagement.common.ValidationRules;
import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.response.InventoryItemResponse;
import com.ktpm.salesmanagement.dto.response.InventoryReportResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.ReportSummaryResponse;
import com.ktpm.salesmanagement.dto.response.TopProductResponse;
import com.ktpm.salesmanagement.dto.response.TopProductsReportResponse;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.TopSellingProductView;
import com.ktpm.salesmanagement.service.AdminReportService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminReportServiceImpl implements AdminReportService {

    private static final String COMPLETED = "COMPLETED";

    private final InvoiceRepository invoiceRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;

    public AdminReportServiceImpl(
            InvoiceRepository invoiceRepository,
            OrderItemRepository orderItemRepository,
            ProductRepository productRepository
    ) {
        this.invoiceRepository = invoiceRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ReportSummaryResponse getSummary(LocalDate fromDate, LocalDate toDate) {
        VietnamTime.requireAndValidateDateRange(fromDate, toDate);
        Instant from = VietnamTime.startOfDayUtc(fromDate);
        Instant toExclusive = VietnamTime.endExclusiveOfDayUtc(toDate);

        BigDecimal totalRevenue = invoiceRepository.sumTotalAmountByStatusAndDateRange(COMPLETED, from, toExclusive);
        if (totalRevenue == null) {
            totalRevenue = BigDecimal.ZERO;
        }
        long invoiceCount = invoiceRepository.countByStatusAndDateRange(COMPLETED, from, toExclusive);
        return new ReportSummaryResponse(
                fromDate,
                toDate,
                VietnamTime.nowUtc(),
                totalRevenue,
                invoiceCount,
                invoiceCount > 0
        );
    }

    @Override
    @Transactional(readOnly = true)
    public TopProductsReportResponse getTopProducts(LocalDate fromDate, LocalDate toDate, int limit) {
        VietnamTime.requireAndValidateDateRange(fromDate, toDate);
        if (limit < 1 || limit > 100) {
            throw new BusinessRuleException("Số lượng sản phẩm bán chạy phải là số nguyên dương từ 1 đến 100.");
        }
        Instant from = VietnamTime.startOfDayUtc(fromDate);
        Instant toExclusive = VietnamTime.endExclusiveOfDayUtc(toDate);

        List<TopSellingProductView> raw = orderItemRepository.findTopSellingProducts(
                COMPLETED, from, toExclusive, PageRequest.of(0, limit));
        List<TopProductResponse> items = new ArrayList<>(raw.size());
        for (int i = 0; i < raw.size(); i++) {
            TopSellingProductView item = raw.get(i);
            items.add(new TopProductResponse(
                    i + 1,
                    item.getProductId(),
                    item.getProductCode(),
                    item.getProductName(),
                    item.getUnit(),
                    item.getImagePath(),
                    item.getTotalQuantity() == null ? 0L : item.getTotalQuantity()
            ));
        }

        return new TopProductsReportResponse(
                fromDate,
                toDate,
                limit,
                VietnamTime.nowUtc(),
                items
        );
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryReportResponse getInventory(String query, String alertLevel, Pageable pageable) {
        long anomalyCount = productRepository.countNegativeStock();
        PageResponse<InventoryItemResponse> page = PageResponse.from(
                productRepository.search(
                        ValidationRules.blankToNull(query),
                        null,
                        null,
                        StockAlertLevel.normalizeOptionalFilter(alertLevel),
                        pageable
                ).map(this::toInventory)
        );
        return new InventoryReportResponse(
                VietnamTime.nowUtc(),
                anomalyCount > 0,
                anomalyCount,
                page
        );
    }

    private InventoryItemResponse toInventory(Product product) {
        StockAlertLevel alert = StockAlertLevel.fromQuantity(product.getStockQuantity());
        return new InventoryItemResponse(
                product.getId(),
                product.getCode(),
                product.getName(),
                product.getUnit(),
                product.getCategory().getName(),
                product.getImagePath(),
                product.getStockQuantity(),
                product.getStockVersion(),
                product.getStatus(),
                alert.name(),
                alert.getLabel()
        );
    }
}
