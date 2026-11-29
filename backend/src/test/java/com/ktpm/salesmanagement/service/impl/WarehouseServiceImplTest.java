package com.ktpm.salesmanagement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptConfirmRequest;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptCreateRequest;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptItemRequest;
import com.ktpm.salesmanagement.dto.request.StockAdjustmentRequest;
import com.ktpm.salesmanagement.dto.request.StockOutboundRequest;
import com.ktpm.salesmanagement.entity.Category;
import com.ktpm.salesmanagement.entity.OperationRequest;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.entity.PurchaseReceipt;
import com.ktpm.salesmanagement.entity.PurchaseReceiptItem;
import com.ktpm.salesmanagement.entity.StockMovement;
import com.ktpm.salesmanagement.entity.Supplier;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.repository.CategoryRepository;
import com.ktpm.salesmanagement.repository.OperationRequestRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptItemRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptRepository;
import com.ktpm.salesmanagement.repository.StockMovementRepository;
import com.ktpm.salesmanagement.repository.SupplierRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
class WarehouseServiceImplTest {

    @Mock ProductRepository productRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock SupplierRepository supplierRepository;
    @Mock PurchaseReceiptRepository purchaseReceiptRepository;
    @Mock PurchaseReceiptItemRepository purchaseReceiptItemRepository;
    @Mock StockMovementRepository stockMovementRepository;
    @Mock UserRepository userRepository;
    @Mock OperationRequestRepository operationRequestRepository;
    @Mock OperationRequestService operationRequestService;
    @Mock AuditLogService auditLogService;

    private WarehouseServiceImpl service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager noopTx = new AbstractPlatformTransactionManager() {
            @Override protected Object doGetTransaction() { return new Object(); }
            @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
            @Override protected void doCommit(DefaultTransactionStatus status) {}
            @Override protected void doRollback(DefaultTransactionStatus status) {}
        };
        service = new WarehouseServiceImpl(
                productRepository, categoryRepository, supplierRepository,
                purchaseReceiptRepository, purchaseReceiptItemRepository, stockMovementRepository,
                userRepository, operationRequestRepository, operationRequestService, auditLogService, noopTx);
        lenient().when(operationRequestService.acquire(any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> new OperationRequestService.AcquireResult(UUID.randomUUID().toString(), false, null));
        lenient().when(operationRequestRepository.getReferenceById(any())).thenAnswer(inv -> {
            OperationRequest op = new OperationRequest();
            op.setId(inv.getArgument(0));
            return op;
        });
    }

    @Test
    void createPendingPurchaseReceiptMergesSameCostAndRejectsDifferentCost() {
        User staff = warehouseStaff();
        Supplier supplier = activeSupplier();
        Product product = product(10L, "SP010", 20, 5L, "ACTIVE");

        when(userRepository.findById(3L)).thenReturn(Optional.of(staff));
        when(supplierRepository.findById(100L)).thenReturn(Optional.of(supplier));
        when(productRepository.findAllById(List.of(10L))).thenReturn(List.of(product));
        when(purchaseReceiptRepository.saveAndFlush(any(PurchaseReceipt.class))).thenAnswer(inv -> {
            PurchaseReceipt pr = inv.getArgument(0);
            pr.setId(900L);
            return pr;
        });
        when(purchaseReceiptItemRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        // Different unit cost on same product rejected
        assertThrows(BusinessRuleException.class, () -> service.createPurchaseReceipt(
                new PurchaseReceiptCreateRequest(100L, List.of(
                        new PurchaseReceiptItemRequest(10L, 5, new BigDecimal("10000")),
                        new PurchaseReceiptItemRequest(10L, 5, new BigDecimal("12000"))
                ), null), 3L));

        // Same unit cost merges into 15
        var response = service.createPurchaseReceipt(
                new PurchaseReceiptCreateRequest(100L, List.of(
                        new PurchaseReceiptItemRequest(10L, 10, new BigDecimal("12000")),
                        new PurchaseReceiptItemRequest(10L, 5, new BigDecimal("12000"))
                ), null), 3L);

        assertEquals(900L, response.id());
        assertEquals("PENDING", response.status());
        assertEquals(new BigDecimal("180000"), response.totalAmount());
        assertEquals(20, product.getStockQuantity());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void confirmPurchaseReceiptIncreasesStockLogsImportAndIsIdempotent() {
        User staff = warehouseStaff();
        Supplier supplier = activeSupplier();
        Product product = product(10L, "SP010", 20, 5L, "ACTIVE");
        BigDecimal originalSalePrice = product.getSalePrice();

        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setId(900L);
        receipt.setReceiptCode("PNK-20261129-1111");
        receipt.setSupplier(supplier);
        receipt.setCreatedBy(staff);
        receipt.setStatus("PENDING");
        receipt.setTotalAmount(new BigDecimal("180000"));
        receipt.setRowVersion(0L);

        PurchaseReceiptItem item = new PurchaseReceiptItem();
        item.setId(901L);
        item.setReceipt(receipt);
        item.setProduct(product);
        item.setProductCode("SP010");
        item.setProductName("Bút bi");
        item.setUnit("Cây");
        item.setQuantity(15);
        item.setUnitCost(new BigDecimal("12000"));

        when(userRepository.findById(3L)).thenReturn(Optional.of(staff));
        when(purchaseReceiptRepository.findByIdForUpdate(900L)).thenReturn(Optional.of(receipt));
        when(purchaseReceiptItemRepository.findByReceipt_IdOrderByProduct_IdAsc(900L)).thenReturn(List.of(item));
        when(supplierRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(supplier));
        when(productRepository.findAllByIdInOrderByIdAscForUpdate(List.of(10L))).thenReturn(List.of(product));
        when(purchaseReceiptRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = service.confirmPurchaseReceipt(900L, new PurchaseReceiptConfirmRequest(0L, null), 3L);

        assertEquals("CONFIRMED", response.status());
        assertEquals(35, product.getStockQuantity());
        assertEquals(6L, product.getStockVersion());
        assertEquals(originalSalePrice, product.getSalePrice());

        ArgumentCaptor<StockMovement> mvCaptor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository).save(mvCaptor.capture());
        assertEquals("IMPORT", mvCaptor.getValue().getMovementType());
        assertEquals(15, mvCaptor.getValue().getQuantityChange());

        // NH-03: Repeating confirmation even with another opId returns CONFIRMED without adding stock twice
        var replay = service.confirmPurchaseReceipt(900L, new PurchaseReceiptConfirmRequest(0L, null), 3L);
        assertEquals("CONFIRMED", replay.status());
        assertEquals(35, product.getStockQuantity());
    }

    @Test
    void outboundAllowsInactiveProductWithStockAndRejectsExceedingStock() {
        User staff = warehouseStaff();
        Product inactiveProduct = product(10L, "SP010", 12, 2L, "INACTIVE");

        when(userRepository.findById(3L)).thenReturn(Optional.of(staff));
        when(productRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(inactiveProduct));
        when(stockMovementRepository.saveAndFlush(any(StockMovement.class))).thenAnswer(inv -> {
            StockMovement m = inv.getArgument(0);
            m.setId(700L);
            return m;
        });

        var res = service.createOutboundTransaction(
                new StockOutboundRequest(10L, 5, "Trả hàng ngừng bán cho NCC", null), 3L);

        assertEquals("EXPORT", res.movementType());
        assertEquals(-5, res.quantityChange());
        assertEquals(7, inactiveProduct.getStockQuantity());
        assertEquals(3L, inactiveProduct.getStockVersion());

        ConflictException ex = assertThrows(ConflictException.class, () -> service.createOutboundTransaction(
                new StockOutboundRequest(10L, 8, "Xuất vượt tồn", null), 3L));
        assertEquals("INSUFFICIENT_STOCK", ex.getErrorCode());
    }

    @Test
    void adjustmentEnforcesAbaStockVersionAndSkipsMovementWhenMatched() {
        User staff = warehouseStaff();
        // KK-03: stock returned to 10 after version advanced from 15 to 17
        Product product = product(10L, "SP010", 10, 17L, "ACTIVE");
        when(userRepository.findById(3L)).thenReturn(Optional.of(staff));
        when(productRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(product));

        ConflictException abaEx = assertThrows(ConflictException.class, () -> service.confirmAdjustment(
                new StockAdjustmentRequest(10L, 15L, 10, 8, "Thất thoát", null), 3L));
        assertEquals("STOCK_CHECKPOINT_CHANGED", abaEx.getErrorCode());

        // KK-02: Matched count with valid version returns adjusted=false and creates NO movement
        var matched = service.confirmAdjustment(
                new StockAdjustmentRequest(10L, 17L, 10, 10, null, null), 3L);
        assertFalse(matched.adjusted());
        assertEquals(17L, product.getStockVersion());
        verify(stockMovementRepository, never()).saveAndFlush(any());

        // KK-01: Valid discrepancy updates stock, increments version, logs ADJUSTMENT
        when(stockMovementRepository.saveAndFlush(any(StockMovement.class))).thenAnswer(inv -> {
            StockMovement m = inv.getArgument(0);
            m.setId(801L);
            return m;
        });
        var adjusted = service.confirmAdjustment(
                new StockAdjustmentRequest(10L, 17L, 10, 8, "Thiếu 2 cây", null), 3L);
        assertEquals(-2, adjusted.difference());
        assertEquals(8, product.getStockQuantity());
        assertEquals(18L, product.getStockVersion());
    }

    @Test
    void getDashboardPopulatesNonOverlappingStockCounts() {
        when(productRepository.count()).thenReturn(25L);
        when(productRepository.sumTotalStockQuantity()).thenReturn(350L);
        when(productRepository.countOutOfStock()).thenReturn(2L);
        when(productRepository.countLowStock()).thenReturn(4L);
        when(productRepository.countNegativeStock()).thenReturn(0L);
        when(purchaseReceiptRepository.countByStatus("PENDING")).thenReturn(3L);
        when(stockMovementRepository.search(any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        var dashboard = service.getDashboard();

        assertEquals(25L, dashboard.totalProducts());
        assertEquals(350L, dashboard.totalStockQuantity());
        assertEquals(2L, dashboard.outOfStockCount());
        assertEquals(4L, dashboard.lowStockCount());
        assertEquals(3L, dashboard.pendingReceiptCount());
    }

    private User warehouseStaff() {
        User u = new User();
        u.setId(3L);
        u.setUsername("warehouse01");
        u.setFullName("Nhân viên Kho 01");
        u.setRole("WAREHOUSE");
        u.setStatus("ACTIVE");
        return u;
    }

    private Supplier activeSupplier() {
        Supplier s = new Supplier();
        s.setId(100L);
        s.setCode("NCC001");
        s.setName("Thiên Long");
        s.setStatus("ACTIVE");
        return s;
    }

    private Product product(Long id, String code, int stock, long stockVersion, String status) {
        Category cat = new Category();
        cat.setId(1L);
        cat.setName("Bút viết");
        cat.setStatus("ACTIVE");

        Product p = new Product();
        p.setId(id);
        p.setCategory(cat);
        p.setCode(code);
        p.setName("Bút bi Thiên Long");
        p.setUnit("Cây");
        p.setSalePrice(new BigDecimal("5000"));
        p.setStockQuantity(stock);
        p.setStockVersion(stockVersion);
        p.setStatus(status);
        return p;
    }
}
