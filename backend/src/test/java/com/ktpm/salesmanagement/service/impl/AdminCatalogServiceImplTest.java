package com.ktpm.salesmanagement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.dto.request.ProductRequest;
import com.ktpm.salesmanagement.dto.request.StatusRequest;
import com.ktpm.salesmanagement.entity.Category;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.repository.CategoryRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptItemRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptRepository;
import com.ktpm.salesmanagement.repository.SaleRequestItemRepository;
import com.ktpm.salesmanagement.repository.StockMovementRepository;
import com.ktpm.salesmanagement.repository.SupplierRepository;
import com.ktpm.salesmanagement.service.ProductImageStorageService;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
class AdminCatalogServiceImplTest {
    @Mock CategoryRepository categoryRepository;
    @Mock ProductRepository productRepository;
    @Mock SupplierRepository supplierRepository;
    @Mock PurchaseReceiptRepository purchaseReceiptRepository;
    @Mock PurchaseReceiptItemRepository purchaseReceiptItemRepository;
    @Mock SaleRequestItemRepository saleRequestItemRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock StockMovementRepository stockMovementRepository;
    @Mock ProductImageStorageService productImageStorageService;
    @Mock OperationRequestService operationRequestService;
    @Mock AuditLogService auditLogService;

    private AdminCatalogServiceImpl service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager noopTx = new AbstractPlatformTransactionManager() {
            @Override protected Object doGetTransaction() { return new Object(); }
            @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
            @Override protected void doCommit(DefaultTransactionStatus status) {}
            @Override protected void doRollback(DefaultTransactionStatus status) {}
        };
        service = new AdminCatalogServiceImpl(
                categoryRepository, productRepository, supplierRepository,
                purchaseReceiptRepository, purchaseReceiptItemRepository,
                saleRequestItemRepository, orderItemRepository, stockMovementRepository,
                productImageStorageService, operationRequestService, auditLogService, noopTx);
        lenient().when(operationRequestService.acquire(any(), any(), any(), any(), any(), any()))
                .thenReturn(new OperationRequestService.AcquireResult(UUID.randomUUID().toString(), false, null));
    }

    @Test
    void createProductStartsAtZeroStockAndRejectsNonZeroInitialStock() {
        var nonZeroReq = new ProductRequest(" SP-01 ", "Bút bi", 10L, "Cây",
                new BigDecimal("12000"), "/api/uploads/products/sample.png", 99, null, null);
        assertThrows(BusinessRuleException.class, () -> service.createProduct(nonZeroReq, 1L));

        Category category = category(10L, "Giấy", "ACTIVE");
        when(categoryRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(category));
        when(productRepository.findByCodeIgnoreCase("SP-01")).thenReturn(Optional.empty());
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(5L);
            return p;
        });

        var req = new ProductRequest(" SP-01 ", "Bút bi", 10L, "Cây",
                new BigDecimal("12000"), "/api/uploads/products/sample.png", 0, null, null);
        var result = service.createProduct(req, 1L);

        assertEquals(0, result.stockQuantity());
        assertEquals(0L, result.stockVersion());
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void createProductRejectsInactiveCategory() {
        when(productRepository.findByCodeIgnoreCase("SP-01")).thenReturn(Optional.empty());
        when(categoryRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(category(10L, "Giấy", "INACTIVE")));

        var req = new ProductRequest("SP-01", "Bút bi", 10L, "Cây", new BigDecimal("12000"), null, null, null, null);
        assertThrows(BusinessRuleException.class, () -> service.createProduct(req, 1L));

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void updateProductRejectsRowVersionMismatchAndUnitChangeAfterHistory() {
        Category cat = category(10L, "Giấy", "ACTIVE");
        Product product = new Product();
        product.setId(1L);
        product.setCategory(cat);
        product.setCode("SP-01");
        product.setName("Giấy A4");
        product.setUnit("Ram");
        product.setSalePrice(new BigDecimal("70000"));
        product.setStockQuantity(10);
        product.setStatus("ACTIVE");
        product.setRowVersion(2L);

        when(productRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));

        assertThrows(ConflictException.class, () -> service.updateProduct(1L,
                new ProductRequest("SP-01", "Giấy A4", 10L, "Ram", new BigDecimal("70000"), null, null, 1L, null), 1L));

        product.setStockQuantity(0);
        when(orderItemRepository.existsByProduct_Id(1L)).thenReturn(true);
        assertThrows(BusinessRuleException.class, () -> service.updateProduct(1L,
                new ProductRequest("SP-01", "Giấy A4", 10L, "Tờ", new BigDecimal("70000"), null, null, 2L, null), 1L));
    }

    @Test
    void deleteProductRejectsWhenStockNonZero() {
        Product product = new Product();
        product.setId(1L);
        product.setStockQuantity(5);
        product.setRowVersion(0L);
        when(productRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));

        ConflictException ex = assertThrows(ConflictException.class, () -> service.deleteProduct(1L, 0L, null, 1L));
        assertEquals("PRODUCT_CANNOT_DELETE", ex.getErrorCode());
    }

    @Test
    void updateProductStatusRejectsUnknownValue() {
        Product product = new Product();
        product.setId(1L);
        product.setRowVersion(0L);
        lenient().when(productRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));

        assertThrows(BusinessRuleException.class, () -> service.updateProductStatus(
                1L, new StatusRequest("DELETED", 0L, null), 1L));
    }

    private Category category(Long id, String name, String status) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        category.setStatus(status);
        category.setRowVersion(0L);
        return category;
    }
}
