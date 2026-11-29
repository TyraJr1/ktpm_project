package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.common.StockAlertLevel;
import com.ktpm.salesmanagement.common.ValidationRules;
import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.request.CategoryRequest;
import com.ktpm.salesmanagement.dto.request.ProductRequest;
import com.ktpm.salesmanagement.dto.request.StatusRequest;
import com.ktpm.salesmanagement.dto.request.SupplierRequest;
import com.ktpm.salesmanagement.dto.response.CategoryResponse;
import com.ktpm.salesmanagement.dto.response.InventoryItemResponse;
import com.ktpm.salesmanagement.dto.response.MessageResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.ProductResponse;
import com.ktpm.salesmanagement.dto.response.SupplierResponse;
import com.ktpm.salesmanagement.entity.Category;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.entity.Supplier;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.exception.DuplicateResourceException;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
import com.ktpm.salesmanagement.repository.CategoryRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptItemRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptRepository;
import com.ktpm.salesmanagement.repository.SaleRequestItemRepository;
import com.ktpm.salesmanagement.repository.StockMovementRepository;
import com.ktpm.salesmanagement.repository.SupplierRepository;
import com.ktpm.salesmanagement.service.AdminCatalogService;
import com.ktpm.salesmanagement.service.ProductImageStorageService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AdminCatalogServiceImpl implements AdminCatalogService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final PurchaseReceiptRepository purchaseReceiptRepository;
    private final PurchaseReceiptItemRepository purchaseReceiptItemRepository;
    private final SaleRequestItemRepository saleRequestItemRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ProductImageStorageService productImageStorageService;
    private final OperationRequestService operationRequestService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    public AdminCatalogServiceImpl(
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            SupplierRepository supplierRepository,
            PurchaseReceiptRepository purchaseReceiptRepository,
            PurchaseReceiptItemRepository purchaseReceiptItemRepository,
            SaleRequestItemRepository saleRequestItemRepository,
            OrderItemRepository orderItemRepository,
            StockMovementRepository stockMovementRepository,
            ProductImageStorageService productImageStorageService,
            OperationRequestService operationRequestService,
            AuditLogService auditLogService,
            PlatformTransactionManager transactionManager
    ) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.supplierRepository = supplierRepository;
        this.purchaseReceiptRepository = purchaseReceiptRepository;
        this.purchaseReceiptItemRepository = purchaseReceiptItemRepository;
        this.saleRequestItemRepository = saleRequestItemRepository;
        this.orderItemRepository = orderItemRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.productImageStorageService = productImageStorageService;
        this.operationRequestService = operationRequestService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // ── Categories (UC-QL02.01..05) ─────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CategoryResponse> listCategories(String query, String status, Pageable pageable) {
        return PageResponse.from(
                categoryRepository.search(
                        ValidationRules.blankToNull(query),
                        ValidationRules.normalizeOptionalEntityStatus(status),
                        pageable
                ).map(this::toCategoryResponse)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> listActiveCategories() {
        return categoryRepository.findAllByStatusOrderByNameAscIdAsc(STATUS_ACTIVE).stream()
                .map(this::toCategoryResponse)
                .toList();
    }

    @Override
    public CategoryResponse createCategory(CategoryRequest request, Long actorId) {
        String name = ValidationRules.requireTrimmed(
                request.name(), 150,
                "Tên danh mục không được để trống.",
                "Tên danh mục tối đa 150 ký tự."
        );
        Map<String, Object> reqPayload = Map.of("name", name.toLowerCase(Locale.ROOT));
        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "CATEGORY_CREATE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), CategoryResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                ensureCategoryNameUnique(name, null);
                Instant now = VietnamTime.nowUtc();
                Category category = new Category();
                category.setName(name);
                category.setStatus(STATUS_ACTIVE);
                category.setRowVersion(0L);
                category.setCreatedAt(now);
                category.setUpdatedAt(now);

                Category saved = categoryRepository.save(category);
                CategoryResponse response = toCategoryResponse(saved);

                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "CATEGORY_CREATE", "CATEGORY",
                        String.valueOf(saved.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("name", saved.getName())
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "CATEGORY_CREATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public CategoryResponse updateCategory(Long id, CategoryRequest request, Long actorId) {
        String name = ValidationRules.requireTrimmed(
                request.name(), 150,
                "Tên danh mục không được để trống.",
                "Tên danh mục tối đa 150 ký tự."
        );
        if (request.rowVersion() == null) {
            throw new BusinessRuleException("Phiên bản dữ liệu (rowVersion) là bắt buộc.");
        }
        Map<String, Object> reqPayload = Map.of(
                "id", id,
                "name", name.toLowerCase(Locale.ROOT),
                "rowVersion", request.rowVersion()
        );
        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "CATEGORY_UPDATE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), CategoryResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Category category = categoryRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục."));
                verifyRowVersion(category.getRowVersion(), request.rowVersion(), "danh mục");

                boolean unchanged = Objects.equals(category.getName(), name);
                if (!unchanged) {
                    ensureCategoryNameUnique(name, id);
                    category.setName(name);
                    category.setRowVersion(category.getRowVersion() + 1L);
                    category.setUpdatedAt(VietnamTime.nowUtc());
                    category = categoryRepository.save(category);
                }

                CategoryResponse response = toCategoryResponse(category);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "CATEGORY_UPDATE", "CATEGORY",
                        String.valueOf(category.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("name", category.getName(), "unchanged", unchanged)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "CATEGORY_UPDATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public CategoryResponse updateCategoryStatus(Long id, StatusRequest request, Long actorId) {
        String targetStatus = ValidationRules.normalizeEntityStatus(request.status(), "Trạng thái danh mục");
        Map<String, Object> reqPayload = Map.of(
                "id", id,
                "status", targetStatus,
                "rowVersion", request.rowVersion()
        );
        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "CATEGORY_STATUS", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), CategoryResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Category category = categoryRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục."));
                verifyRowVersion(category.getRowVersion(), request.rowVersion(), "danh mục");

                if (!Objects.equals(category.getStatus(), targetStatus)) {
                    category.setStatus(targetStatus);
                    category.setRowVersion(category.getRowVersion() + 1L);
                    category.setUpdatedAt(VietnamTime.nowUtc());
                    category = categoryRepository.save(category);
                }

                CategoryResponse response = toCategoryResponse(category);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "CATEGORY_STATUS", "CATEGORY",
                        String.valueOf(category.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("status", category.getStatus())
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "CATEGORY_STATUS_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public MessageResponse deleteCategory(Long id, Long rowVersion, String operationRequestId, Long actorId) {
        Map<String, Object> reqPayload = new LinkedHashMap<>();
        reqPayload.put("id", id);
        reqPayload.put("rowVersion", rowVersion);
        var acquire = operationRequestService.acquire(
                operationRequestId, "CATEGORY_DELETE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), MessageResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Category category = categoryRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục."));
                if (rowVersion != null) {
                    verifyRowVersion(category.getRowVersion(), rowVersion, "danh mục");
                }
                if (productRepository.existsByCategory_Id(id)) {
                    throw new ConflictException(
                            "CATEGORY_HAS_PRODUCTS",
                            "Danh mục đang có sản phẩm tham chiếu (kể cả sản phẩm ngừng kinh doanh), không thể xóa. Bạn có thể chuyển danh mục sang Ngừng hoạt động.",
                            Map.of("suggestedAction", "DEACTIVATE", "currentStatus", category.getStatus())
                    );
                }
                String deletedName = category.getName();
                categoryRepository.delete(category);

                MessageResponse response = new MessageResponse("Xóa danh mục thành công.");
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "CATEGORY_DELETE", "CATEGORY",
                        String.valueOf(id), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("name", deletedName)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "CATEGORY_DELETE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    // ── Products (UC-QL03.01..04, UC-DC05) ──────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> listProducts(String query, Long categoryId, String status, Pageable pageable) {
        return PageResponse.from(
                productRepository.search(
                        ValidationRules.blankToNull(query),
                        categoryId,
                        ValidationRules.normalizeOptionalEntityStatus(status),
                        null,
                        pageable
                ).map(this::toProductResponse)
        );
    }

    @Override
    public ProductResponse createProduct(ProductRequest request, Long actorId) {
        if (request.stockQuantity() != null && request.stockQuantity() != 0) {
            throw new BusinessRuleException(
                    "Không được nhập số lượng tồn ban đầu từ chức năng quản lý sản phẩm. Sản phẩm mới luôn có tồn bằng 0; vui lòng dùng nghiệp vụ Nhập hàng hoặc Kiểm kê.");
        }
        String code = ValidationRules.requireTrimmed(
                request.code(), 50,
                "Mã sản phẩm không được để trống.",
                "Mã sản phẩm tối đa 50 ký tự."
        );
        String name = ValidationRules.requireTrimmed(
                request.name(), 255,
                "Tên sản phẩm không được để trống.",
                "Tên sản phẩm tối đa 255 ký tự."
        );
        String unit = ValidationRules.requireTrimmed(
                request.unit(), 50,
                "Đơn vị tính không được để trống.",
                "Đơn vị tính tối đa 50 ký tự."
        );
        BigDecimal salePrice = ValidationRules.validateVndAmount(request.salePrice(), "Giá bán");
        String imagePath = ValidationRules.blankToNull(request.imagePath());

        Map<String, Object> reqPayload = new LinkedHashMap<>();
        reqPayload.put("code", code.toUpperCase(Locale.ROOT));
        reqPayload.put("name", name);
        reqPayload.put("categoryId", request.categoryId());
        reqPayload.put("unit", unit);
        reqPayload.put("salePrice", salePrice);
        reqPayload.put("imagePath", imagePath);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "PRODUCT_CREATE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), ProductResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                ensureProductCodeUnique(code, null);
                Category category = requireActiveCategoryForUpdate(request.categoryId());

                Instant now = VietnamTime.nowUtc();
                Product product = new Product();
                product.setCategory(category);
                product.setCode(code);
                product.setName(name);
                product.setUnit(unit);
                product.setSalePrice(salePrice);
                product.setStockQuantity(0);
                product.setStockVersion(0L);
                product.setImagePath(imagePath);
                product.setStatus(STATUS_ACTIVE);
                product.setRowVersion(0L);
                product.setCreatedAt(now);
                product.setUpdatedAt(now);

                Product saved = productRepository.save(product);
                ProductResponse response = toProductResponse(saved);

                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "PRODUCT_CREATE", "PRODUCT",
                        String.valueOf(saved.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("code", saved.getCode(), "name", saved.getName(), "salePrice", saved.getSalePrice())
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "PRODUCT_CREATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public ProductResponse updateProduct(Long id, ProductRequest request, Long actorId) {
        if (request.rowVersion() == null) {
            throw new BusinessRuleException("Phiên bản dữ liệu (rowVersion) là bắt buộc.");
        }
        String code = ValidationRules.requireTrimmed(
                request.code(), 50,
                "Mã sản phẩm không được để trống.",
                "Mã sản phẩm tối đa 50 ký tự."
        );
        String name = ValidationRules.requireTrimmed(
                request.name(), 255,
                "Tên sản phẩm không được để trống.",
                "Tên sản phẩm tối đa 255 ký tự."
        );
        String unit = ValidationRules.requireTrimmed(
                request.unit(), 50,
                "Đơn vị tính không được để trống.",
                "Đơn vị tính tối đa 50 ký tự."
        );
        BigDecimal salePrice = ValidationRules.validateVndAmount(request.salePrice(), "Giá bán");
        String imagePath = ValidationRules.blankToNull(request.imagePath());

        Map<String, Object> reqPayload = new LinkedHashMap<>();
        reqPayload.put("id", id);
        reqPayload.put("code", code.toUpperCase(Locale.ROOT));
        reqPayload.put("name", name);
        reqPayload.put("categoryId", request.categoryId());
        reqPayload.put("unit", unit);
        reqPayload.put("salePrice", salePrice);
        reqPayload.put("imagePath", imagePath);
        reqPayload.put("rowVersion", request.rowVersion());

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "PRODUCT_UPDATE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), ProductResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Product product = productRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm."));
                verifyRowVersion(product.getRowVersion(), request.rowVersion(), "sản phẩm");

                // Never allow changing stockQuantity through product management
                if (request.stockQuantity() != null && !Objects.equals(request.stockQuantity(), product.getStockQuantity())) {
                    throw new BusinessRuleException(
                            "Không được sửa trực tiếp số lượng tồn kho qua chức năng quản lý sản phẩm. Vui lòng dùng Nhập hàng, Xuất kho hoặc Kiểm kê.");
                }

                ensureProductCodeUnique(code, id);

                Category category = product.getCategory();
                if (!Objects.equals(category.getId(), request.categoryId())) {
                    category = requireActiveCategoryForUpdate(request.categoryId());
                }

                if (!Objects.equals(product.getUnit(), unit) && hasProductStockOrTransactions(id, product)) {
                    throw new BusinessRuleException(
                            "Không thể đổi đơn vị tính của sản phẩm đã có tồn kho hoặc phát sinh chứng từ/biến động kho.");
                }

                boolean unchanged = Objects.equals(product.getCode(), code)
                        && Objects.equals(product.getName(), name)
                        && Objects.equals(product.getCategory().getId(), category.getId())
                        && Objects.equals(product.getUnit(), unit)
                        && product.getSalePrice().compareTo(salePrice) == 0
                        && Objects.equals(product.getImagePath(), imagePath);

                if (!unchanged) {
                    product.setCategory(category);
                    product.setCode(code);
                    product.setName(name);
                    product.setUnit(unit);
                    product.setSalePrice(salePrice);
                    product.setImagePath(imagePath);
                    product.setRowVersion(product.getRowVersion() + 1L);
                    product.setUpdatedAt(VietnamTime.nowUtc());
                    product = productRepository.save(product);
                }

                ProductResponse response = toProductResponse(product);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "PRODUCT_UPDATE", "PRODUCT",
                        String.valueOf(product.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("code", product.getCode(), "salePrice", product.getSalePrice(), "unchanged", unchanged)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "PRODUCT_UPDATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public ProductResponse updateProductStatus(Long id, StatusRequest request, Long actorId) {
        String targetStatus = ValidationRules.normalizeEntityStatus(request.status(), "Trạng thái sản phẩm");
        Map<String, Object> reqPayload = Map.of(
                "id", id,
                "status", targetStatus,
                "rowVersion", request.rowVersion()
        );
        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "PRODUCT_STATUS", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), ProductResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Product product = productRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm."));
                verifyRowVersion(product.getRowVersion(), request.rowVersion(), "sản phẩm");

                if (!Objects.equals(product.getStatus(), targetStatus)) {
                    if (STATUS_ACTIVE.equals(targetStatus)) {
                        Category category = categoryRepository.findByIdForUpdate(product.getCategory().getId())
                                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục."));
                        if (!STATUS_ACTIVE.equals(category.getStatus())) {
                            throw new BusinessRuleException(
                                    "Không thể khôi phục sản phẩm vì danh mục \"" + category.getName()
                                            + "\" đang ngừng hoạt động. Vui lòng khôi phục danh mục trước.");
                        }
                    }
                    product.setStatus(targetStatus);
                    product.setRowVersion(product.getRowVersion() + 1L);
                    product.setUpdatedAt(VietnamTime.nowUtc());
                    product = productRepository.save(product);
                }

                ProductResponse response = toProductResponse(product);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "PRODUCT_STATUS", "PRODUCT",
                        String.valueOf(product.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("status", product.getStatus(), "stockPreserved", product.getStockQuantity())
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "PRODUCT_STATUS_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public MessageResponse deleteProduct(Long id, Long rowVersion, String operationRequestId, Long actorId) {
        Map<String, Object> reqPayload = new LinkedHashMap<>();
        reqPayload.put("id", id);
        reqPayload.put("rowVersion", rowVersion);
        var acquire = operationRequestService.acquire(
                operationRequestId, "PRODUCT_DELETE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), MessageResponse.class);
        }

        try {
            String[] imagePathToDelete = new String[1];
            MessageResponse response = transactionTemplate.execute(status -> {
                Product product = productRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm."));
                if (rowVersion != null) {
                    verifyRowVersion(product.getRowVersion(), rowVersion, "sản phẩm");
                }
                if ((product.getStockQuantity() != null && product.getStockQuantity() != 0)
                        || hasProductTransactions(id)) {
                    throw new ConflictException(
                            "PRODUCT_CANNOT_DELETE",
                            "Sản phẩm còn tồn kho hoặc đã có dữ liệu chứng từ/biến động kho liên kết (kể cả phiếu chờ xác nhận), không thể xóa. Bạn có thể chuyển sản phẩm sang Ngừng kinh doanh.",
                            Map.of("suggestedAction", "DEACTIVATE", "currentStatus", product.getStatus())
                    );
                }

                String deletedCode = product.getCode();
                imagePathToDelete[0] = product.getImagePath();
                productRepository.delete(product);

                MessageResponse msg = new MessageResponse("Xóa sản phẩm thành công.");
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, msg);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "PRODUCT_DELETE", "PRODUCT",
                        String.valueOf(id), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("code", deletedCode)
                );
                return msg;
            });
            productImageStorageService.deleteProductImageIfExists(imagePathToDelete[0]);
            return response;
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "PRODUCT_DELETE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    // ── Suppliers (UC-QL04.01..04, UC-DC07) ─────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SupplierResponse> listSuppliers(String query, String status, Pageable pageable) {
        return PageResponse.from(
                supplierRepository.search(
                        ValidationRules.blankToNull(query),
                        ValidationRules.normalizeOptionalEntityStatus(status),
                        pageable
                ).map(this::toSupplierResponse)
        );
    }

    @Override
    public SupplierResponse createSupplier(SupplierRequest request, Long actorId) {
        String code = ValidationRules.requireTrimmed(
                request.code(), 50,
                "Mã nhà cung cấp không được để trống.",
                "Mã nhà cung cấp tối đa 50 ký tự."
        );
        String name = ValidationRules.requireTrimmed(
                request.name(), 255,
                "Tên nhà cung cấp không được để trống.",
                "Tên nhà cung cấp tối đa 255 ký tự."
        );
        String phone = ValidationRules.validateOptionalPhone(request.phone());
        String email = ValidationRules.validateOptionalEmail(request.email());

        Map<String, Object> reqPayload = new LinkedHashMap<>();
        reqPayload.put("code", code.toUpperCase(Locale.ROOT));
        reqPayload.put("name", name);
        reqPayload.put("phone", phone);
        reqPayload.put("email", email);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "SUPPLIER_CREATE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SupplierResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                ensureSupplierCodeUnique(code, null);
                Instant now = VietnamTime.nowUtc();
                Supplier supplier = new Supplier();
                supplier.setCode(code);
                supplier.setName(name);
                supplier.setPhone(phone);
                supplier.setEmail(email);
                supplier.setStatus(STATUS_ACTIVE);
                supplier.setRowVersion(0L);
                supplier.setCreatedAt(now);
                supplier.setUpdatedAt(now);

                Supplier saved = supplierRepository.save(supplier);
                SupplierResponse response = toSupplierResponse(saved);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "SUPPLIER_CREATE", "SUPPLIER",
                        String.valueOf(saved.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("code", saved.getCode(), "name", saved.getName())
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "SUPPLIER_CREATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public SupplierResponse updateSupplier(Long id, SupplierRequest request, Long actorId) {
        if (request.rowVersion() == null) {
            throw new BusinessRuleException("Phiên bản dữ liệu (rowVersion) là bắt buộc.");
        }
        String code = ValidationRules.requireTrimmed(
                request.code(), 50,
                "Mã nhà cung cấp không được để trống.",
                "Mã nhà cung cấp tối đa 50 ký tự."
        );
        String name = ValidationRules.requireTrimmed(
                request.name(), 255,
                "Tên nhà cung cấp không được để trống.",
                "Tên nhà cung cấp tối đa 255 ký tự."
        );
        String phone = ValidationRules.validateOptionalPhone(request.phone());
        String email = ValidationRules.validateOptionalEmail(request.email());

        Map<String, Object> reqPayload = new LinkedHashMap<>();
        reqPayload.put("id", id);
        reqPayload.put("code", code.toUpperCase(Locale.ROOT));
        reqPayload.put("name", name);
        reqPayload.put("phone", phone);
        reqPayload.put("email", email);
        reqPayload.put("rowVersion", request.rowVersion());

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "SUPPLIER_UPDATE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SupplierResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Supplier supplier = supplierRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhà cung cấp."));
                verifyRowVersion(supplier.getRowVersion(), request.rowVersion(), "nhà cung cấp");

                ensureSupplierCodeUnique(code, id);

                boolean unchanged = Objects.equals(supplier.getCode(), code)
                        && Objects.equals(supplier.getName(), name)
                        && Objects.equals(supplier.getPhone(), phone)
                        && Objects.equals(supplier.getEmail(), email);
                if (!unchanged) {
                    supplier.setCode(code);
                    supplier.setName(name);
                    supplier.setPhone(phone);
                    supplier.setEmail(email);
                    supplier.setRowVersion(supplier.getRowVersion() + 1L);
                    supplier.setUpdatedAt(VietnamTime.nowUtc());
                    supplier = supplierRepository.save(supplier);
                }

                SupplierResponse response = toSupplierResponse(supplier);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "SUPPLIER_UPDATE", "SUPPLIER",
                        String.valueOf(supplier.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("code", supplier.getCode(), "unchanged", unchanged)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "SUPPLIER_UPDATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public SupplierResponse updateSupplierStatus(Long id, StatusRequest request, Long actorId) {
        String targetStatus = ValidationRules.normalizeEntityStatus(request.status(), "Trạng thái nhà cung cấp");
        Map<String, Object> reqPayload = Map.of(
                "id", id,
                "status", targetStatus,
                "rowVersion", request.rowVersion()
        );
        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "SUPPLIER_STATUS", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SupplierResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Supplier supplier = supplierRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhà cung cấp."));
                verifyRowVersion(supplier.getRowVersion(), request.rowVersion(), "nhà cung cấp");

                if (!Objects.equals(supplier.getStatus(), targetStatus)) {
                    supplier.setStatus(targetStatus);
                    supplier.setRowVersion(supplier.getRowVersion() + 1L);
                    supplier.setUpdatedAt(VietnamTime.nowUtc());
                    supplier = supplierRepository.save(supplier);
                }

                SupplierResponse response = toSupplierResponse(supplier);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "SUPPLIER_STATUS", "SUPPLIER",
                        String.valueOf(supplier.getId()), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("status", supplier.getStatus())
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "SUPPLIER_STATUS_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public MessageResponse deleteSupplier(Long id, Long rowVersion, String operationRequestId, Long actorId) {
        Map<String, Object> reqPayload = new LinkedHashMap<>();
        reqPayload.put("id", id);
        reqPayload.put("rowVersion", rowVersion);
        var acquire = operationRequestService.acquire(
                operationRequestId, "SUPPLIER_DELETE", actorId, null, null, reqPayload);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), MessageResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Supplier supplier = supplierRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhà cung cấp."));
                if (rowVersion != null) {
                    verifyRowVersion(supplier.getRowVersion(), rowVersion, "nhà cung cấp");
                }
                if (purchaseReceiptRepository.existsBySupplier_Id(id)) {
                    throw new ConflictException(
                            "SUPPLIER_HAS_RECEIPTS",
                            "Nhà cung cấp đã có phiếu nhập hàng liên kết (kể cả phiếu chờ xác nhận), không thể xóa. Bạn có thể chuyển nhà cung cấp sang Ngừng hoạt động.",
                            Map.of("suggestedAction", "DEACTIVATE", "currentStatus", supplier.getStatus())
                    );
                }
                String deletedCode = supplier.getCode();
                supplierRepository.delete(supplier);

                MessageResponse response = new MessageResponse("Xóa nhà cung cấp thành công.");
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(), actorId, "SUPPLIER_DELETE", "SUPPLIER",
                        String.valueOf(id), OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("code", deletedCode)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "SUPPLIER_DELETE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InventoryItemResponse> listInventory(
            String query, String status, String alertLevel, Pageable pageable) {
        return PageResponse.from(
                productRepository.search(
                        ValidationRules.blankToNull(query),
                        null,
                        ValidationRules.normalizeOptionalEntityStatus(status),
                        StockAlertLevel.normalizeOptionalFilter(alertLevel),
                        pageable
                ).map(this::toInventoryItem)
        );
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private Category requireActiveCategoryForUpdate(Long categoryId) {
        Category category = categoryRepository.findByIdForUpdate(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục."));
        if (!STATUS_ACTIVE.equals(category.getStatus())) {
            throw new BusinessRuleException("Danh mục được gán cho sản phẩm phải đang hoạt động.");
        }
        return category;
    }

    private void ensureCategoryNameUnique(String name, Long currentId) {
        categoryRepository.findByNameIgnoreCase(name)
                .filter(found -> !found.getId().equals(currentId))
                .ifPresent(found -> {
                    throw new DuplicateResourceException("Tên danh mục đã tồn tại.");
                });
    }

    private void ensureProductCodeUnique(String code, Long currentId) {
        productRepository.findByCodeIgnoreCase(code)
                .filter(found -> !found.getId().equals(currentId))
                .ifPresent(found -> {
                    throw new DuplicateResourceException("Mã sản phẩm đã tồn tại.");
                });
    }

    private void ensureSupplierCodeUnique(String code, Long currentId) {
        supplierRepository.findByCodeIgnoreCase(code)
                .filter(found -> !found.getId().equals(currentId))
                .ifPresent(found -> {
                    throw new DuplicateResourceException("Mã nhà cung cấp đã tồn tại.");
                });
    }

    private boolean hasProductTransactions(Long productId) {
        return purchaseReceiptItemRepository.existsByProduct_Id(productId)
                || saleRequestItemRepository.existsByProduct_Id(productId)
                || orderItemRepository.existsByProduct_Id(productId)
                || stockMovementRepository.existsByProduct_Id(productId);
    }

    private boolean hasProductStockOrTransactions(Long productId, Product product) {
        return (product.getStockQuantity() != null && product.getStockQuantity() != 0)
                || (product.getStockVersion() != null && product.getStockVersion() > 0)
                || hasProductTransactions(productId);
    }

    private void verifyRowVersion(Long current, Long expected, String label) {
        if (!Objects.equals(current, expected)) {
            throw new ConflictException("ROW_VERSION_MISMATCH",
                    "Thông tin " + label + " đã thay đổi bởi phiên khác. Vui lòng tải lại dữ liệu mới nhất.");
        }
    }

    private CategoryResponse toCategoryResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getStatus(),
                productRepository.countByCategory_Id(category.getId()),
                category.getRowVersion(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }

    private ProductResponse toProductResponse(Product product) {
        StockAlertLevel alert = StockAlertLevel.fromQuantity(product.getStockQuantity());
        return new ProductResponse(
                product.getId(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getCategory().getStatus(),
                product.getCode(),
                product.getName(),
                product.getUnit(),
                product.getSalePrice(),
                product.getStockQuantity(),
                product.getStockVersion(),
                alert.name(),
                alert.getLabel(),
                product.getImagePath(),
                product.getStatus(),
                product.getRowVersion(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }

    private SupplierResponse toSupplierResponse(Supplier supplier) {
        return new SupplierResponse(
                supplier.getId(),
                supplier.getCode(),
                supplier.getName(),
                supplier.getPhone(),
                supplier.getEmail(),
                supplier.getStatus(),
                supplier.getRowVersion(),
                supplier.getCreatedAt(),
                supplier.getUpdatedAt()
        );
    }

    private InventoryItemResponse toInventoryItem(Product product) {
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
