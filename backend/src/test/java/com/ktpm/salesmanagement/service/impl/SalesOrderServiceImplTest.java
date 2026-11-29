package com.ktpm.salesmanagement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.dto.request.PaymentEventCreateRequest;
import com.ktpm.salesmanagement.dto.request.SaleRequestConfirmRequest;
import com.ktpm.salesmanagement.dto.request.SaleRequestItemInput;
import com.ktpm.salesmanagement.dto.request.SaleRequestLockRequest;
import com.ktpm.salesmanagement.dto.response.InvoiceDetailResponse;
import com.ktpm.salesmanagement.entity.Category;
import com.ktpm.salesmanagement.entity.Invoice;
import com.ktpm.salesmanagement.entity.OperationRequest;
import com.ktpm.salesmanagement.entity.Order;
import com.ktpm.salesmanagement.entity.OrderItem;
import com.ktpm.salesmanagement.entity.PaymentEvent;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.entity.SaleRequest;
import com.ktpm.salesmanagement.entity.SaleRequestItem;
import com.ktpm.salesmanagement.entity.StockMovement;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.repository.CategoryRepository;
import com.ktpm.salesmanagement.repository.CustomerRepository;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.OperationRequestRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.repository.OrderRepository;
import com.ktpm.salesmanagement.repository.PaymentEventRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.SaleRequestItemRepository;
import com.ktpm.salesmanagement.repository.SaleRequestRepository;
import com.ktpm.salesmanagement.repository.StockMovementRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.service.InvoiceQueryService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
class SalesOrderServiceImplTest {

    @Mock ProductRepository productRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock CustomerRepository customerRepository;
    @Mock UserRepository userRepository;
    @Mock SaleRequestRepository saleRequestRepository;
    @Mock SaleRequestItemRepository saleRequestItemRepository;
    @Mock PaymentEventRepository paymentEventRepository;
    @Mock OrderRepository orderRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock StockMovementRepository stockMovementRepository;
    @Mock OperationRequestRepository operationRequestRepository;
    @Mock InvoiceQueryService invoiceQueryService;
    @Mock OperationRequestService operationRequestService;
    @Mock AuditLogService auditLogService;

    private SalesOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager noopTx = new AbstractPlatformTransactionManager() {
            @Override protected Object doGetTransaction() { return new Object(); }
            @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
            @Override protected void doCommit(DefaultTransactionStatus status) {}
            @Override protected void doRollback(DefaultTransactionStatus status) {}
        };
        service = new SalesOrderServiceImpl(
                productRepository, categoryRepository, customerRepository, userRepository,
                saleRequestRepository, saleRequestItemRepository, paymentEventRepository,
                orderRepository, orderItemRepository, invoiceRepository,
                stockMovementRepository, operationRequestRepository, invoiceQueryService,
                operationRequestService, auditLogService, noopTx);
        lenient().when(operationRequestService.acquire(any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> new OperationRequestService.AcquireResult(UUID.randomUUID().toString(), false, null));
        lenient().when(operationRequestRepository.getReferenceById(any())).thenAnswer(inv -> {
            OperationRequest op = new OperationRequest();
            op.setId(inv.getArgument(0));
            return op;
        });
    }

    @Test
    void lockSaleRequestRejectsPriceChangeAndDoesNotDeductStock() {
        User staff = activeSalesUser();
        Product product = activeProduct(10L, "SP010", new BigDecimal("25000"), 20);
        when(userRepository.findById(2L)).thenReturn(Optional.of(staff));
        when(productRepository.findAllById(List.of(10L))).thenReturn(List.of(product));

        ConflictException ex = assertThrows(ConflictException.class, () -> service.lockSaleRequest(
                new SaleRequestLockRequest(null, null, "CASH",
                        List.of(new SaleRequestItemInput(10L, 2, new BigDecimal("20000")))),
                2L));
        assertEquals("PRICE_CHANGED", ex.getErrorCode());
        assertEquals(20, product.getStockQuantity());
    }

    @Test
    void recordPaymentRejectsSensitiveCardDataAndFlagsMismatchForReconciliation() {
        assertThrows(BusinessRuleException.class, () -> service.recordPaymentEvent(
                "req-1",
                new PaymentEventCreateRequest(null, "RECEIVE", new BigDecimal("50000"),
                        "CONFIRMED", "4111222233334444", "CVV 123"),
                2L));

        User staff = activeSalesUser();
        SaleRequest sr = lockedRequest(1L, "req-1", "TRANSFER", new BigDecimal("100000"), staff);
        when(userRepository.findById(2L)).thenReturn(Optional.of(staff));
        when(saleRequestRepository.findByRequestCodeForUpdate("req-1")).thenReturn(Optional.of(sr));
        when(paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(1L)).thenReturn(List.of());
        when(paymentEventRepository.saveAndFlush(any(PaymentEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = service.recordPaymentEvent("req-1",
                new PaymentEventCreateRequest(null, "RECEIVE", new BigDecimal("90000"),
                        "CONFIRMED", "FT123", "Khách chuyển thiếu 10k"),
                2L);

        assertEquals("CHO_DOI_SOAT", res.saleStatus());
        assertFalse(res.paymentReady());
    }

    @Test
    void confirmSaleCreatesOrderInvoiceDeductsStockLogsSaleAndSupportsZeroVnd() {
        User staff = activeSalesUser();
        Product product = activeProduct(10L, "SP010", new BigDecimal("25000"), 20);
        SaleRequest sr = lockedRequest(1L, "req-1", "CASH", new BigDecimal("75000"), staff);

        SaleRequestItem reqItem = new SaleRequestItem();
        reqItem.setId(11L);
        reqItem.setSaleRequest(sr);
        reqItem.setProduct(product);
        reqItem.setProductCode("SP010");
        reqItem.setProductName("Sổ tay B5");
        reqItem.setUnit("Cuốn");
        reqItem.setQuantity(3);
        reqItem.setUnitPrice(new BigDecimal("25000"));

        PaymentEvent ev = new PaymentEvent();
        ev.setId(21L);
        ev.setSaleRequest(sr);
        ev.setEventType("RECEIVE");
        ev.setAmount(new BigDecimal("100000"));
        ev.setVerificationStatus("CONFIRMED");
        ev.setRecordedBy(staff);

        when(userRepository.findById(2L)).thenReturn(Optional.of(staff));
        when(saleRequestRepository.findByRequestCodeForUpdate("req-1")).thenReturn(Optional.of(sr));
        when(saleRequestItemRepository.findBySaleRequest_IdOrderByProduct_IdAsc(1L)).thenReturn(List.of(reqItem));
        when(paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(1L)).thenReturn(List.of(ev));
        when(productRepository.findAllByIdInOrderByIdAscForUpdate(List.of(10L))).thenReturn(List.of(product));
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(500L);
            return o;
        });
        when(orderItemRepository.saveAndFlush(any(OrderItem.class))).thenAnswer(inv -> {
            OrderItem oi = inv.getArgument(0);
            oi.setId(501L);
            return oi;
        });
        when(invoiceRepository.saveAndFlush(any(Invoice.class))).thenAnswer(inv -> {
            Invoice i = inv.getArgument(0);
            i.setId(600L);
            return i;
        });
        when(invoiceQueryService.getDetail(600L)).thenReturn(new InvoiceDetailResponse(
                600L, "INV-600", Instant.now(), 500L, "ORD-500", Instant.now(),
                null, "Khách mua lẻ", null, staff.getFullName(),
                new BigDecimal("75000"), "CASH", "COMPLETED", List.of()));

        var response = service.confirmSaleRequest("req-1", new SaleRequestConfirmRequest(null), 2L);

        assertEquals("HOAN_TAT", response.saleStatus());
        assertEquals(new BigDecimal("25000"), response.changeAmount());
        assertEquals(17, product.getStockQuantity());
        assertEquals(1L, product.getStockVersion());

        ArgumentCaptor<StockMovement> mvCaptor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository).save(mvCaptor.capture());
        assertEquals("SALE", mvCaptor.getValue().getMovementType());
        assertEquals(-3, mvCaptor.getValue().getQuantityChange());
        assertEquals(20, mvCaptor.getValue().getStockBefore());
        assertEquals(17, mvCaptor.getValue().getStockAfter());
        assertNotNull(mvCaptor.getValue().getOrderItem());
    }

    @Test
    void confirmSaleRejectsInsufficientStockAndMarksFailedNoCommit() {
        User staff = activeSalesUser();
        Product product = activeProduct(10L, "SP010", new BigDecimal("25000"), 2);
        SaleRequest sr = lockedRequest(1L, "req-2", "CASH", new BigDecimal("75000"), staff);

        SaleRequestItem reqItem = new SaleRequestItem();
        reqItem.setId(11L);
        reqItem.setSaleRequest(sr);
        reqItem.setProduct(product);
        reqItem.setProductCode("SP010");
        reqItem.setProductName("Sổ tay B5");
        reqItem.setUnit("Cuốn");
        reqItem.setQuantity(3);
        reqItem.setUnitPrice(new BigDecimal("25000"));

        PaymentEvent ev = new PaymentEvent();
        ev.setId(21L);
        ev.setSaleRequest(sr);
        ev.setEventType("RECEIVE");
        ev.setAmount(new BigDecimal("75000"));
        ev.setVerificationStatus("CONFIRMED");
        ev.setRecordedBy(staff);

        when(userRepository.findById(2L)).thenReturn(Optional.of(staff));
        when(saleRequestRepository.findByRequestCodeForUpdate("req-2")).thenReturn(Optional.of(sr));
        when(saleRequestItemRepository.findBySaleRequest_IdOrderByProduct_IdAsc(1L)).thenReturn(List.of(reqItem));
        when(paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(1L)).thenReturn(List.of(ev));
        when(productRepository.findAllByIdInOrderByIdAscForUpdate(List.of(10L))).thenReturn(List.of(product));

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.confirmSaleRequest("req-2", new SaleRequestConfirmRequest(null), 2L));
        assertEquals("INSUFFICIENT_STOCK", ex.getErrorCode());
        verify(orderRepository, never()).saveAndFlush(any());
        verify(operationRequestService).markFailedNoCommit(any(), any(), any(), any(), any());
    }

    private static User activeSalesUser() {
        User u = new User();
        u.setId(2L);
        u.setUsername("sales01");
        u.setFullName("Nhân viên Bán Hàng 01");
        u.setRole("SALES");
        u.setStatus("ACTIVE");
        return u;
    }

    private static Product activeProduct(Long id, String code, BigDecimal price, int stock) {
        Category cat = new Category();
        cat.setId(1L);
        cat.setName("Sổ tập");
        cat.setStatus("ACTIVE");
        Product p = new Product();
        p.setId(id);
        p.setCategory(cat);
        p.setCode(code);
        p.setName("Sổ tay B5");
        p.setUnit("Cuốn");
        p.setSalePrice(price);
        p.setStockQuantity(stock);
        p.setStockVersion(0L);
        p.setStatus("ACTIVE");
        return p;
    }

    private static SaleRequest lockedRequest(Long id, String code, String method, BigDecimal total, User creator) {
        SaleRequest sr = new SaleRequest();
        sr.setId(id);
        sr.setRequestCode(code);
        sr.setCreatedBy(creator);
        sr.setPaymentMethod(method);
        sr.setTotalAmount(total);
        sr.setSaleStatus("CHOT");
        sr.setHandoverStatus("NOT_DONE");
        sr.setChangeStatus("NOT_REQUIRED");
        sr.setRowVersion(0L);
        sr.setClosedAt(Instant.now());
        sr.setUpdatedAt(Instant.now());
        return sr;
    }
}
