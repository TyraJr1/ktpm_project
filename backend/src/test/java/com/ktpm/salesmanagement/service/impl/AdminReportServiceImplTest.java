package com.ktpm.salesmanagement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.TopSellingProductView;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class AdminReportServiceImplTest {
    @Mock InvoiceRepository invoiceRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock ProductRepository productRepository;
    @Mock TopSellingProductView topProduct;

    private AdminReportServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminReportServiceImpl(invoiceRepository, orderItemRepository, productRepository);
    }

    @Test
    void summaryCountsCompletedInvoicesIncludingZeroVndInVietnamTimezoneBounds() {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 2);
        Instant start = VietnamTime.startOfDayUtc(from);
        Instant endExclusive = VietnamTime.endExclusiveOfDayUtc(to);

        when(invoiceRepository.sumTotalAmountByStatusAndDateRange("COMPLETED", start, endExclusive))
                .thenReturn(new BigDecimal("100000"));
        when(invoiceRepository.countByStatusAndDateRange("COMPLETED", start, endExclusive)).thenReturn(2L);

        var result = service.getSummary(from, to);

        assertEquals(new BigDecimal("100000"), result.totalRevenue());
        assertEquals(2L, result.invoiceCount());
        assertTrue(result.hasData());
    }

    @Test
    void summaryRejectsReversedDateRangeBeforeQuery() {
        assertThrows(BusinessRuleException.class, () -> service.getSummary(
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 1)));

        verify(invoiceRepository, never()).countByStatusAndDateRange(any(), any(), any());
    }

    @Test
    void topProductsMapsProjectionAndRejectsNonPositiveLimit() {
        assertThrows(BusinessRuleException.class, () -> service.getTopProducts(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2), 0));

        when(topProduct.getProductId()).thenReturn(7L);
        when(topProduct.getProductCode()).thenReturn("SP-07");
        when(topProduct.getProductName()).thenReturn("Bút bi");
        when(topProduct.getUnit()).thenReturn("Cây");
        when(topProduct.getTotalQuantity()).thenReturn(12L);
        when(orderItemRepository.findTopSellingProducts(eq("COMPLETED"), any(), any(), any(Pageable.class)))
                .thenReturn(List.of(topProduct));

        var result = service.getTopProducts(LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 2), 10);

        assertEquals(1, result.items().size());
        assertEquals(1, result.items().getFirst().rank());
        assertEquals(12L, result.items().getFirst().totalQuantity());
    }
}
