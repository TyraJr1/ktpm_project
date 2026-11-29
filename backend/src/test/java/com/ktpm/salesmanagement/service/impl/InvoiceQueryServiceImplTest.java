package com.ktpm.salesmanagement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ktpm.salesmanagement.entity.Invoice;
import com.ktpm.salesmanagement.entity.Order;
import com.ktpm.salesmanagement.entity.OrderItem;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class InvoiceQueryServiceImplTest {
    @Mock InvoiceRepository invoiceRepository;
    @Mock OrderItemRepository orderItemRepository;

    private InvoiceQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new InvoiceQueryServiceImpl(invoiceRepository, orderItemRepository);
    }

    @Test
    void searchRejectsReversedDateRangeBeforeRepositoryCall() {
        Pageable pageable = Pageable.unpaged();

        assertThrows(BusinessRuleException.class, () -> service.search(
                null, null, null, null, null,
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 1), pageable));

        verify(invoiceRepository, never()).search(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void detailUsesRetailCustomerLabelAndHistoricalUnitPriceSnapshot() {
        User seller = new User();
        seller.setFullName("Nhân viên A");
        Order order = new Order();
        order.setId(20L);
        order.setOrderCode("ORD-20");
        order.setCreatedAt(Instant.parse("2026-11-01T01:00:00Z"));
        order.setSeller(seller);

        Invoice invoice = new Invoice();
        invoice.setId(30L);
        invoice.setOrder(order);
        invoice.setInvoiceCode("INV-30");
        invoice.setIssuedAt(Instant.parse("2026-11-01T01:00:00Z"));
        invoice.setTotalAmount(new BigDecimal("20000"));
        invoice.setPaymentMethod("CASH");
        invoice.setStatus("COMPLETED");

        Product product = new Product();
        product.setId(7L);
        product.setSalePrice(new BigDecimal("99000")); // Changed current price must not affect history

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setProductCode("SP007");
        item.setProductName("Bút bi cũ");
        item.setUnit("Cây");
        item.setQuantity(2);
        item.setUnitPrice(new BigDecimal("10000"));

        when(invoiceRepository.findDetailById(30L)).thenReturn(Optional.of(invoice));
        when(orderItemRepository.findByOrder_IdOrderByIdAsc(20L)).thenReturn(List.of(item));

        var result = service.getDetail(30L);

        assertEquals("Khách mua lẻ", result.customerName());
        assertEquals("Nhân viên A", result.sellerName());
        assertEquals(1, result.items().size());
        assertEquals(new BigDecimal("10000"), result.items().getFirst().unitPrice());
        assertEquals(new BigDecimal("20000"), result.items().getFirst().lineTotal());
    }
}
