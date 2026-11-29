package com.ktpm.salesmanagement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.dto.request.CustomerCreateRequest;
import com.ktpm.salesmanagement.dto.request.CustomerUpdateRequest;
import com.ktpm.salesmanagement.entity.Customer;
import com.ktpm.salesmanagement.entity.Invoice;
import com.ktpm.salesmanagement.entity.Order;
import com.ktpm.salesmanagement.entity.OrderItem;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.entity.SaleRequest;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.exception.DuplicateResourceException;
import com.ktpm.salesmanagement.repository.CustomerRepository;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.repository.OrderRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
class SalesCustomerServiceImplTest {

    @Mock CustomerRepository customerRepository;
    @Mock OrderRepository orderRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock OperationRequestService operationRequestService;
    @Mock AuditLogService auditLogService;

    private SalesCustomerServiceImpl service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager noopTx = new AbstractPlatformTransactionManager() {
            @Override protected Object doGetTransaction() { return new Object(); }
            @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
            @Override protected void doCommit(DefaultTransactionStatus status) {}
            @Override protected void doRollback(DefaultTransactionStatus status) {}
        };
        service = new SalesCustomerServiceImpl(
                customerRepository, orderRepository, orderItemRepository, invoiceRepository,
                operationRequestService, auditLogService, noopTx);
        lenient().when(operationRequestService.acquire(any(), any(), any(), any(), any(), any()))
                .thenReturn(new OperationRequestService.AcquireResult(UUID.randomUUID().toString(), false, null));
    }

    @Test
    void createCustomerTrimsAndNormalizesOptionalPhone() {
        when(customerRepository.existsByNormalizedPhone("0901234567")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        var response = service.createCustomer(
                new CustomerCreateRequest("  Nguyễn Văn A  ", "0901-234-567", "   ", null), 2L);

        assertEquals(10L, response.id());
        assertEquals("Nguyễn Văn A", response.fullName());
        assertEquals("0901-234-567", response.phone());
        assertNull(response.email());
    }

    @Test
    void createCustomerRejectsBlankNameAndDuplicateNormalizedPhone() {
        assertThrows(BusinessRuleException.class, () ->
                service.createCustomer(new CustomerCreateRequest("   ", "0901234567", null, null), 2L));

        when(customerRepository.existsByNormalizedPhone("0901234567")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () ->
                service.createCustomer(new CustomerCreateRequest("Khách Trùng", "0901234567", null, null), 2L));
    }

    @Test
    void updateCustomerChecksRowVersion() {
        Customer existing = new Customer();
        existing.setId(5L);
        existing.setFullName("A");
        existing.setRowVersion(2L);
        when(customerRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing));

        assertThrows(ConflictException.class, () ->
                service.updateCustomer(5L, new CustomerUpdateRequest("B", null, null, 1L, null), 2L));
    }

    @Test
    void getPurchaseHistoryReturnsPaginatedOrdersInvoicesAndHistoricalLines() {
        when(customerRepository.existsById(5L)).thenReturn(true);

        User staff = new User();
        staff.setFullName("Nhân viên Bán Hàng");
        SaleRequest sr = new SaleRequest();
        sr.setPaymentMethod("TRANSFER");
        Order order = new Order();
        order.setId(100L);
        order.setOrderCode("ORD-100");
        order.setCreatedAt(Instant.parse("2026-11-09T03:00:00Z"));
        order.setSaleRequest(sr);
        order.setSeller(staff);
        order.setTotalAmount(new BigDecimal("45000"));
        when(orderRepository.findByCustomer_IdOrderByCreatedAtDescIdDesc(5L, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(order)));

        Invoice invoice = new Invoice();
        invoice.setId(200L);
        invoice.setInvoiceCode("INV-200");
        invoice.setPaymentMethod("TRANSFER");
        invoice.setStatus("COMPLETED");
        when(invoiceRepository.findByOrder_Id(100L)).thenReturn(Optional.of(invoice));

        Product product = new Product();
        product.setId(7L);
        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setProductCode("SP007");
        item.setProductName("Bút bi Thiên Long");
        item.setUnit("Cây");
        item.setQuantity(3);
        item.setUnitPrice(new BigDecimal("15000"));
        when(orderItemRepository.findByOrder_IdOrderByIdAsc(100L)).thenReturn(List.of(item));

        var history = service.getPurchaseHistory(5L, PageRequest.of(0, 20));

        assertEquals(1, history.content().size());
        assertEquals("ORD-100", history.content().getFirst().orderCode());
        assertEquals("INV-200", history.content().getFirst().invoiceCode());
        assertEquals("TRANSFER", history.content().getFirst().paymentMethod());
        assertEquals(new BigDecimal("45000"), history.content().getFirst().totalAmount());
        assertEquals("SP007", history.content().getFirst().items().getFirst().productCode());
    }
}
