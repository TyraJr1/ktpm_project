package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.common.StockAlertLevel;
import com.ktpm.salesmanagement.common.ValidationRules;
import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptConfirmRequest;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptCreateRequest;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptItemRequest;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptUpdateRequest;
import com.ktpm.salesmanagement.dto.request.StockAdjustmentRequest;
import com.ktpm.salesmanagement.dto.request.StockAuditCheckRequest;
import com.ktpm.salesmanagement.dto.request.StockOutboundRequest;
import com.ktpm.salesmanagement.dto.response.CategoryResponse;
import com.ktpm.salesmanagement.dto.response.OperationLookupResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.ProductResponse;
import com.ktpm.salesmanagement.dto.response.PurchaseReceiptDetailResponse;
import com.ktpm.salesmanagement.dto.response.PurchaseReceiptLineResponse;
import com.ktpm.salesmanagement.dto.response.PurchaseReceiptSummaryResponse;
import com.ktpm.salesmanagement.dto.response.StockAdjustmentResponse;
import com.ktpm.salesmanagement.dto.response.StockAuditCheckResponse;
import com.ktpm.salesmanagement.dto.response.StockCheckpointResponse;
import com.ktpm.salesmanagement.dto.response.StockMovementResponse;
import com.ktpm.salesmanagement.dto.response.SupplierResponse;
import com.ktpm.salesmanagement.dto.response.WarehouseDashboardResponse;
import com.ktpm.salesmanagement.entity.Category;
import com.ktpm.salesmanagement.entity.OperationRequest;
import com.ktpm.salesmanagement.entity.OrderItem;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.entity.PurchaseReceipt;
import com.ktpm.salesmanagement.entity.PurchaseReceiptItem;
import com.ktpm.salesmanagement.entity.StockMovement;
import com.ktpm.salesmanagement.entity.Supplier;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.exception.AccountAccessDeniedException;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
import com.ktpm.salesmanagement.repository.CategoryRepository;
import com.ktpm.salesmanagement.repository.OperationRequestRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptItemRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptRepository;
import com.ktpm.salesmanagement.repository.StockMovementRepository;
import com.ktpm.salesmanagement.repository.SupplierRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.service.WarehouseService;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class WarehouseServiceImpl implements WarehouseService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String RECEIPT_PENDING = "PENDING";
    private static final String RECEIPT_CONFIRMED = "CONFIRMED";
    private static final Set<String> RECEIPT_STATUSES = Set.of(RECEIPT_PENDING, RECEIPT_CONFIRMED);
    private static final Set<String> MOVEMENT_TYPES = Set.of("IMPORT", "EXPORT", "SALE", "ADJUSTMENT");
    private static final List<String> WAREHOUSE_OP_TYPES = List.of(
            "RECEIPT_CREATE", "RECEIPT_UPDATE", "RECEIPT_CONFIRM", "STOCK_OUTBOUND", "STOCK_ADJUSTMENT");
    private static final DateTimeFormatter CODE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final SecureRandom CODE_RANDOM = new SecureRandom();

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final PurchaseReceiptRepository purchaseReceiptRepository;
    private final PurchaseReceiptItemRepository purchaseReceiptItemRepository;
    private final StockMovementRepository stockMovementRepository;
    private final UserRepository userRepository;
    private final OperationRequestRepository operationRequestRepository;
    private final OperationRequestService operationRequestService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    public WarehouseServiceImpl(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            SupplierRepository supplierRepository,
            PurchaseReceiptRepository purchaseReceiptRepository,
            PurchaseReceiptItemRepository purchaseReceiptItemRepository,
            StockMovementRepository stockMovementRepository,
            UserRepository userRepository,
            OperationRequestRepository operationRequestRepository,
            OperationRequestService operationRequestService,
            AuditLogService auditLogService,
            PlatformTransactionManager transactionManager
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.purchaseReceiptRepository = purchaseReceiptRepository;
        this.purchaseReceiptItemRepository = purchaseReceiptItemRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.userRepository = userRepository;
        this.operationRequestRepository = operationRequestRepository;
        this.operationRequestService = operationRequestService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public WarehouseDashboardResponse getDashboard() {
        long totalProducts = productRepository.count();
        long totalStockQuantity = productRepository.sumTotalStockQuantity();
        long outOfStock = productRepository.countOutOfStock();
        long lowStock = productRepository.countLowStock();
        long anomalyStock = productRepository.countNegativeStock();
        long pendingReceipts = purchaseReceiptRepository.countByStatus(RECEIPT_PENDING);
        List<StockMovementResponse> recentMovements = stockMovementRepository
                .search(null, null, null, null, null, PageRequest.of(0, 10))
                .map(this::toMovementResponse)
                .getContent();

        return new WarehouseDashboardResponse(
                VietnamTime.nowUtc(),
                totalProducts,
                totalStockQuantity,
                outOfStock,
                lowStock,
                anomalyStock,
                pendingReceipts,
                recentMovements
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> listProducts(
            String query,
            Long categoryId,
            String status,
            String alertLevel,
            Pageable pageable
    ) {
        return PageResponse.from(
                productRepository.search(
                        ValidationRules.blankToNull(query),
                        categoryId,
                        ValidationRules.normalizeOptionalEntityStatus(status),
                        StockAlertLevel.normalizeOptionalFilter(alertLevel),
                        pageable
                ).map(this::toProductResponse)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categoryRepository.search(null, null, PageRequest.of(0, 500)).getContent().stream()
                .map(c -> new CategoryResponse(
                        c.getId(),
                        c.getName(),
                        c.getStatus(),
                        productRepository.countByCategory_Id(c.getId()),
                        c.getRowVersion(),
                        c.getCreatedAt(),
                        c.getUpdatedAt()
                ))
                .toList();
    }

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
    public PurchaseReceiptDetailResponse createPurchaseReceipt(PurchaseReceiptCreateRequest request, Long actorId) {
        Map<Long, MergedReceiptLine> merged = mergeAndValidateReceiptItems(request.items());
        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("supplierId", request.supplierId());
        sanitizedReq.put("items", toSanitizedItems(merged));

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "RECEIPT_CREATE", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(
                    acquire.cachedResultJson(), PurchaseReceiptDetailResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveWarehouseActor(actorId);
                Supplier supplier = supplierRepository.findById(request.supplierId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhà cung cấp."));
                if (!STATUS_ACTIVE.equals(supplier.getStatus())) {
                    throw new BusinessRuleException(
                            "Nhà cung cấp \"" + supplier.getName() + "\" đã ngừng hợp tác, không thể lập phiếu nhập.");
                }

                List<Long> sortedProductIds = new ArrayList<>(merged.keySet());
                Map<Long, Product> productMap = productRepository.findAllById(sortedProductIds).stream()
                        .collect(Collectors.toMap(Product::getId, p -> p));

                List<PurchaseReceiptItem> itemEntities = new ArrayList<>();
                BigDecimal totalAmount = BigDecimal.ZERO;

                for (Long productId : sortedProductIds) {
                    MergedReceiptLine line = merged.get(productId);
                    Product product = productMap.get(productId);
                    if (product == null) {
                        throw new ResourceNotFoundException("Không tìm thấy sản phẩm có ID = " + productId);
                    }
                    if (!STATUS_ACTIVE.equals(product.getStatus())) {
                        throw new BusinessRuleException(
                                "Sản phẩm \"" + product.getName() + "\" đã ngừng kinh doanh, không thể đưa vào phiếu nhập.");
                    }
                    BigDecimal lineTotal = line.unitCost.multiply(BigDecimal.valueOf(line.quantity));
                    totalAmount = totalAmount.add(lineTotal);

                    PurchaseReceiptItem item = new PurchaseReceiptItem();
                    item.setProduct(product);
                    item.setProductCode(product.getCode());
                    item.setProductName(product.getName());
                    item.setUnit(product.getUnit());
                    item.setQuantity(line.quantity);
                    item.setUnitCost(line.unitCost);
                    itemEntities.add(item);
                }

                totalAmount = ValidationRules.validateVndAmount(totalAmount, "Tổng giá trị phiếu nhập");
                Instant now = VietnamTime.nowUtc();

                PurchaseReceipt receipt = new PurchaseReceipt();
                receipt.setReceiptCode(generateUniqueReceiptCode());
                receipt.setSupplier(supplier);
                receipt.setCreatedBy(actor);
                receipt.setConfirmedBy(null);
                receipt.setTotalAmount(totalAmount);
                receipt.setStatus(RECEIPT_PENDING);
                receipt.setRowVersion(0L);
                receipt.setCreatedAt(now);
                receipt.setUpdatedAt(now);
                receipt.setConfirmedAt(null);
                PurchaseReceipt savedReceipt = purchaseReceiptRepository.saveAndFlush(receipt);

                for (PurchaseReceiptItem item : itemEntities) {
                    item.setReceipt(savedReceipt);
                }
                purchaseReceiptItemRepository.saveAllAndFlush(itemEntities);

                PurchaseReceiptDetailResponse response = toReceiptDetail(savedReceipt);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, savedReceipt.getId(), response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "RECEIPT_CREATE",
                        "PURCHASE_RECEIPT",
                        savedReceipt.getReceiptCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "receiptCode", savedReceipt.getReceiptCode(),
                                "supplierId", supplier.getId(),
                                "totalAmount", savedReceipt.getTotalAmount(),
                                "itemCount", itemEntities.size()
                        )
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, extractErrorCode(exception), exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public PurchaseReceiptDetailResponse updatePurchaseReceipt(
            Long receiptId,
            PurchaseReceiptUpdateRequest request,
            Long actorId
    ) {
        Map<Long, MergedReceiptLine> merged = mergeAndValidateReceiptItems(request.items());
        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("receiptId", receiptId);
        sanitizedReq.put("rowVersion", request.rowVersion());
        sanitizedReq.put("items", toSanitizedItems(merged));

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "RECEIPT_UPDATE", actorId, null, receiptId, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(
                    acquire.cachedResultJson(), PurchaseReceiptDetailResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                requireActiveWarehouseActor(actorId);
                PurchaseReceipt receipt = purchaseReceiptRepository.findByIdForUpdate(receiptId)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập hàng."));
                if (!RECEIPT_PENDING.equals(receipt.getStatus())) {
                    throw new ConflictException("RECEIPT_ALREADY_CONFIRMED",
                            "Phiếu nhập đã xác nhận chỉ được xem, không thể chỉnh sửa.");
                }
                if (!Objects.equals(receipt.getRowVersion(), request.rowVersion())) {
                    throw new ConflictException("ROW_VERSION_MISMATCH",
                            "Phiếu nhập đã được cập nhật bởi phiên khác. Vui lòng tải lại chi tiết phiếu trước khi sửa.");
                }

                Supplier supplier = supplierRepository.findByIdForUpdate(receipt.getSupplier().getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhà cung cấp."));
                if (!STATUS_ACTIVE.equals(supplier.getStatus())) {
                    throw new ConflictException("SUPPLIER_INACTIVE",
                            "Nhà cung cấp của phiếu nhập đã ngừng hợp tác. Vui lòng báo Quản lý trước khi xử lý tiếp.");
                }

                List<Long> sortedProductIds = new ArrayList<>(merged.keySet());
                Map<Long, Product> productMap = productRepository.findAllById(sortedProductIds).stream()
                        .collect(Collectors.toMap(Product::getId, p -> p));

                List<PurchaseReceiptItem> itemEntities = new ArrayList<>();
                BigDecimal totalAmount = BigDecimal.ZERO;

                for (Long productId : sortedProductIds) {
                    MergedReceiptLine line = merged.get(productId);
                    Product product = productMap.get(productId);
                    if (product == null) {
                        throw new ResourceNotFoundException("Không tìm thấy sản phẩm có ID = " + productId);
                    }
                    if (!STATUS_ACTIVE.equals(product.getStatus())) {
                        throw new BusinessRuleException(
                                "Sản phẩm \"" + product.getName() + "\" đã ngừng kinh doanh.");
                    }
                    totalAmount = totalAmount.add(line.unitCost.multiply(BigDecimal.valueOf(line.quantity)));

                    PurchaseReceiptItem item = new PurchaseReceiptItem();
                    item.setReceipt(receipt);
                    item.setProduct(product);
                    item.setProductCode(product.getCode());
                    item.setProductName(product.getName());
                    item.setUnit(product.getUnit());
                    item.setQuantity(line.quantity);
                    item.setUnitCost(line.unitCost);
                    itemEntities.add(item);
                }

                totalAmount = ValidationRules.validateVndAmount(totalAmount, "Tổng giá trị phiếu nhập");

                // Flush delete BEFORE inserting replacement items to avoid unique (receipt_id, product_id) violation
                purchaseReceiptItemRepository.deleteByReceipt_Id(receipt.getId());
                purchaseReceiptItemRepository.flush();
                purchaseReceiptItemRepository.saveAllAndFlush(itemEntities);

                receipt.setTotalAmount(totalAmount);
                receipt.setRowVersion(receipt.getRowVersion() + 1L);
                receipt.setUpdatedAt(VietnamTime.nowUtc());
                PurchaseReceipt saved = purchaseReceiptRepository.saveAndFlush(receipt);

                PurchaseReceiptDetailResponse response = toReceiptDetail(saved);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, saved.getId(), response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "RECEIPT_UPDATE",
                        "PURCHASE_RECEIPT",
                        saved.getReceiptCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "receiptCode", saved.getReceiptCode(),
                                "totalAmount", saved.getTotalAmount(),
                                "rowVersion", saved.getRowVersion(),
                                "itemCount", itemEntities.size()
                        )
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, extractErrorCode(exception), exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public PurchaseReceiptDetailResponse confirmPurchaseReceipt(
            Long receiptId,
            PurchaseReceiptConfirmRequest request,
            Long actorId
    ) {
        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("receiptId", receiptId);
        sanitizedReq.put("rowVersion", request.rowVersion());

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "RECEIPT_CONFIRM", actorId, null, receiptId, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(
                    acquire.cachedResultJson(), PurchaseReceiptDetailResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveWarehouseActor(actorId);
                PurchaseReceipt receipt = purchaseReceiptRepository.findByIdForUpdate(receiptId)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập hàng."));

                // Idempotent/concurrent confirmation protection (NH-03)
                if (RECEIPT_CONFIRMED.equals(receipt.getStatus())) {
                    PurchaseReceiptDetailResponse existing = toReceiptDetail(receipt);
                    operationRequestService.markSucceededInCurrentTransaction(
                            acquire.operationRequestId(), null, receipt.getId(), existing);
                    return existing;
                }

                if (!Objects.equals(receipt.getRowVersion(), request.rowVersion())) {
                    throw new ConflictException("ROW_VERSION_MISMATCH",
                            "Phiếu nhập đã thay đổi trước khi xác nhận. Vui lòng tải lại phiếu và đối chiếu hàng thực tế.");
                }

                List<PurchaseReceiptItem> items = purchaseReceiptItemRepository
                        .findByReceipt_IdOrderByProduct_IdAsc(receipt.getId());
                if (items.isEmpty()) {
                    throw new ConflictException("EMPTY_RECEIPT",
                            "Phiếu nhập không có dòng hàng hợp lệ, không thể xác nhận.");
                }

                Supplier supplier = supplierRepository.findByIdForUpdate(receipt.getSupplier().getId())
                        .orElseThrow(() -> new ConflictException("SUPPLIER_NOT_FOUND",
                                "Nhà cung cấp của phiếu nhập không tồn tại."));
                if (!STATUS_ACTIVE.equals(supplier.getStatus())) {
                    throw new ConflictException("SUPPLIER_INACTIVE",
                            "Nhà cung cấp \"" + supplier.getName() + "\" đã ngừng hợp tác, không thể xác nhận nhập kho.");
                }

                List<Long> sortedProductIds = items.stream()
                        .map(i -> i.getProduct().getId())
                        .distinct()
                        .sorted()
                        .toList();
                Map<Long, Product> lockedProducts = productRepository.findAllByIdInOrderByIdAscForUpdate(sortedProductIds)
                        .stream()
                        .collect(Collectors.toMap(Product::getId, p -> p));

                BigDecimal recomputedTotal = BigDecimal.ZERO;
                for (PurchaseReceiptItem item : items) {
                    Product product = lockedProducts.get(item.getProduct().getId());
                    if (product == null) {
                        throw new ConflictException("PRODUCT_NOT_FOUND",
                                "Sản phẩm \"" + item.getProductName() + "\" không còn tồn tại.");
                    }
                    if (!STATUS_ACTIVE.equals(product.getStatus())) {
                        throw new ConflictException("PRODUCT_INACTIVE",
                                "Sản phẩm \"" + product.getName() + "\" đã ngừng kinh doanh, không thể xác nhận nhập.");
                    }
                    if (item.getQuantity() == null || item.getQuantity() <= 0) {
                        throw new ConflictException("INVALID_QUANTITY", "Số lượng nhập phải là số nguyên dương.");
                    }
                    if (item.getUnitCost() == null || item.getUnitCost().compareTo(BigDecimal.ZERO) < 0) {
                        throw new ConflictException("INVALID_COST", "Đơn giá nhập không được âm.");
                    }
                    recomputedTotal = recomputedTotal.add(
                            item.getUnitCost().multiply(BigDecimal.valueOf(item.getQuantity())));
                }

                if (recomputedTotal.compareTo(receipt.getTotalAmount()) != 0) {
                    throw new ConflictException("RECEIPT_TOTAL_MISMATCH",
                            "Tổng giá trị phiếu nhập không khớp tổng thành tiền các dòng hàng.");
                }

                Instant now = VietnamTime.nowUtc();
                OperationRequest opRef = operationRequestRepository.getReferenceById(acquire.operationRequestId());

                for (PurchaseReceiptItem item : items) {
                    Product product = lockedProducts.get(item.getProduct().getId());
                    int stockBefore = product.getStockQuantity();
                    long stockAfterLong = (long) stockBefore + item.getQuantity();
                    if (stockAfterLong > Integer.MAX_VALUE) {
                        throw new BusinessRuleException("Số lượng tồn kho sau khi nhập vượt quá giới hạn lưu trữ.");
                    }
                    int stockAfter = (int) stockAfterLong;
                    long nextStockVersion = product.getStockVersion() + 1L;

                    // Preserve salePrice when importing stock (NH-01)
                    product.setStockQuantity(stockAfter);
                    product.setStockVersion(nextStockVersion);
                    product.setUpdatedAt(now);
                    productRepository.save(product);

                    StockMovement movement = new StockMovement();
                    movement.setProduct(product);
                    movement.setOperationRequest(opRef);
                    movement.setMovementType("IMPORT");
                    movement.setStockBefore(stockBefore);
                    movement.setQuantityChange(item.getQuantity());
                    movement.setStockAfter(stockAfter);
                    movement.setStockVersionAfter(nextStockVersion);
                    movement.setReceiptItem(item);
                    movement.setPerformedBy(actor);
                    movement.setCreatedAt(now);
                    stockMovementRepository.save(movement);
                }

                receipt.setStatus(RECEIPT_CONFIRMED);
                receipt.setConfirmedBy(actor);
                receipt.setConfirmedAt(now);
                receipt.setRowVersion(receipt.getRowVersion() + 1L);
                receipt.setUpdatedAt(now);
                PurchaseReceipt saved = purchaseReceiptRepository.saveAndFlush(receipt);

                PurchaseReceiptDetailResponse response = toReceiptDetail(saved);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, saved.getId(), response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "RECEIPT_CONFIRM",
                        "PURCHASE_RECEIPT",
                        saved.getReceiptCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "receiptCode", saved.getReceiptCode(),
                                "totalAmount", saved.getTotalAmount(),
                                "itemCount", items.size()
                        )
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, extractErrorCode(exception), exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PurchaseReceiptSummaryResponse> listPurchaseReceipts(
            String query,
            Long supplierId,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        VietnamTime.validateDateRange(fromDate, toDate);
        String normalizedStatus = normalizeOptionalReceiptStatus(status);
        Instant from = VietnamTime.startOfDayUtc(fromDate);
        Instant toExclusive = VietnamTime.endExclusiveOfDayUtc(toDate);

        return PageResponse.from(
                purchaseReceiptRepository.search(
                        ValidationRules.blankToNull(query),
                        supplierId,
                        normalizedStatus,
                        from,
                        toExclusive,
                        pageable
                ).map(this::toReceiptSummary)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseReceiptDetailResponse getPurchaseReceiptDetail(Long receiptId) {
        PurchaseReceipt receipt = purchaseReceiptRepository.findDetailById(receiptId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập hàng."));
        return toReceiptDetail(receipt);
    }

    @Override
    public StockMovementResponse createOutboundTransaction(StockOutboundRequest request, Long actorId) {
        String reason = ValidationRules.validateReason(request.reason());
        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("productId", request.productId());
        sanitizedReq.put("quantity", request.quantity());
        sanitizedReq.put("reason", reason);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "STOCK_OUTBOUND", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(
                    acquire.cachedResultJson(), StockMovementResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveWarehouseActor(actorId);
                Product product = productRepository.findByIdForUpdate(request.productId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm."));
                // INACTIVE products with existing stock CAN be exported outside sales (UC-KHO04)
                if (product.getStockQuantity() < request.quantity()) {
                    throw new ConflictException("INSUFFICIENT_STOCK",
                            "Số lượng tồn kho hiện tại không đủ để xuất (tồn " + product.getStockQuantity()
                                    + ", yêu cầu xuất " + request.quantity() + ").",
                            Map.of(
                                    "productId", product.getId(),
                                    "productCode", product.getCode(),
                                    "availableStock", product.getStockQuantity(),
                                    "requestedQuantity", request.quantity()
                            ));
                }

                int stockBefore = product.getStockQuantity();
                int stockAfter = stockBefore - request.quantity();
                long nextStockVersion = product.getStockVersion() + 1L;
                Instant now = VietnamTime.nowUtc();

                product.setStockQuantity(stockAfter);
                product.setStockVersion(nextStockVersion);
                product.setUpdatedAt(now);
                productRepository.save(product);

                StockMovement movement = new StockMovement();
                movement.setProduct(product);
                movement.setOperationRequest(
                        operationRequestRepository.getReferenceById(acquire.operationRequestId()));
                movement.setMovementType("EXPORT");
                movement.setStockBefore(stockBefore);
                movement.setQuantityChange(-request.quantity());
                movement.setStockAfter(stockAfter);
                movement.setStockVersionAfter(nextStockVersion);
                movement.setReason(reason);
                movement.setPerformedBy(actor);
                movement.setCreatedAt(now);
                StockMovement savedMovement = stockMovementRepository.saveAndFlush(movement);

                StockMovementResponse response = toMovementResponse(savedMovement);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "STOCK_OUTBOUND",
                        "PRODUCT",
                        product.getCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "productId", product.getId(),
                                "quantityExported", request.quantity(),
                                "stockBefore", stockBefore,
                                "stockAfter", stockAfter,
                                "reason", reason
                        )
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, extractErrorCode(exception), exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public StockCheckpointResponse getAuditCheckpoint(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm."));
        return new StockCheckpointResponse(
                product.getId(),
                product.getCode(),
                product.getName(),
                product.getUnit(),
                product.getStatus(),
                product.getStockQuantity(),
                product.getStockVersion(),
                VietnamTime.nowUtc()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public StockAuditCheckResponse checkAudit(StockAuditCheckRequest request) {
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm."));
        boolean checkpointValid = Objects.equals(product.getStockVersion(), request.expectedStockVersion())
                && Objects.equals(product.getStockQuantity(), request.expectedStockQuantity());
        int difference = request.actualQuantity() - product.getStockQuantity();
        if (!checkpointValid) {
            return new StockAuditCheckResponse(
                    product.getId(),
                    product.getCode(),
                    product.getName(),
                    product.getUnit(),
                    request.expectedStockVersion(),
                    product.getStockVersion(),
                    request.expectedStockQuantity(),
                    product.getStockQuantity(),
                    request.actualQuantity(),
                    null,
                    false,
                    false,
                    "Mốc biến động tồn kho đã thay đổi kể từ lúc bắt đầu kiểm kê. Vui lòng lấy mốc mới và kiểm đếm lại."
            );
        }
        String message = difference == 0
                ? "Số lượng thực tế khớp với tồn kho tại mốc kiểm kê. Không cần ghi biến động điều chỉnh."
                : "Phát hiện chênh lệch " + (difference > 0 ? "+" : "") + difference
                        + ". Vui lòng kiểm đếm lại, đối chiếu chứng từ và nhập lý do để xác nhận điều chỉnh.";
        return new StockAuditCheckResponse(
                product.getId(),
                product.getCode(),
                product.getName(),
                product.getUnit(),
                request.expectedStockVersion(),
                product.getStockVersion(),
                request.expectedStockQuantity(),
                product.getStockQuantity(),
                request.actualQuantity(),
                difference,
                true,
                difference != 0,
                message
        );
    }

    @Override
    public StockAdjustmentResponse confirmAdjustment(StockAdjustmentRequest request, Long actorId) {
        String cleanReason = ValidationRules.blankToNull(request.reason());
        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("productId", request.productId());
        sanitizedReq.put("expectedStockVersion", request.expectedStockVersion());
        sanitizedReq.put("expectedStockQuantity", request.expectedStockQuantity());
        sanitizedReq.put("actualQuantity", request.actualQuantity());
        if (cleanReason != null) {
            sanitizedReq.put("reason", cleanReason);
        }

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "STOCK_ADJUSTMENT", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(
                    acquire.cachedResultJson(), StockAdjustmentResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveWarehouseActor(actorId);
                Product product = productRepository.findByIdForUpdate(request.productId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm."));

                // ABA checkpoint guard (KK-03 & KK-04)
                if (!Objects.equals(product.getStockVersion(), request.expectedStockVersion())
                        || !Objects.equals(product.getStockQuantity(), request.expectedStockQuantity())) {
                    throw new ConflictException("STOCK_CHECKPOINT_CHANGED",
                            "Mốc biến động tồn kho đã thay đổi sau khi bắt đầu kiểm kê. Vui lòng lấy mốc mới và kiểm đếm lại.",
                            Map.of(
                                    "productId", product.getId(),
                                    "productCode", product.getCode(),
                                    "expectedStockVersion", request.expectedStockVersion(),
                                    "currentStockVersion", product.getStockVersion(),
                                    "expectedStockQuantity", request.expectedStockQuantity(),
                                    "currentStockQuantity", product.getStockQuantity()
                            ));
                }

                int stockBefore = product.getStockQuantity();
                int actual = request.actualQuantity();
                int difference = actual - stockBefore;

                // KK-02: No stock change and no version increment when actual == stock
                if (difference == 0) {
                    StockAdjustmentResponse matchedResponse = new StockAdjustmentResponse(
                            acquire.operationRequestId(),
                            product.getId(),
                            product.getCode(),
                            product.getName(),
                            stockBefore,
                            actual,
                            0,
                            stockBefore,
                            product.getStockVersion(),
                            false,
                            "Số lượng thực tế khớp với tồn kho tại mốc (" + stockBefore + "). Không phát sinh biến động.",
                            null
                    );
                    operationRequestService.markSucceededInCurrentTransaction(
                            acquire.operationRequestId(), null, null, matchedResponse);
                    auditLogService.record(
                            acquire.operationRequestId(),
                            actorId,
                            "STOCK_ADJUSTMENT",
                            "PRODUCT",
                            product.getCode(),
                            OperationRequestService.STATUS_SUCCEEDED,
                            Map.of("adjusted", false, "stockVersion", product.getStockVersion())
                    );
                    return matchedResponse;
                }

                String validReason = ValidationRules.validateReason(cleanReason);
                long nextStockVersion = product.getStockVersion() + 1L;
                Instant now = VietnamTime.nowUtc();

                product.setStockQuantity(actual);
                product.setStockVersion(nextStockVersion);
                product.setUpdatedAt(now);
                productRepository.save(product);

                StockMovement movement = new StockMovement();
                movement.setProduct(product);
                movement.setOperationRequest(
                        operationRequestRepository.getReferenceById(acquire.operationRequestId()));
                movement.setMovementType("ADJUSTMENT");
                movement.setStockBefore(stockBefore);
                movement.setQuantityChange(difference);
                movement.setStockAfter(actual);
                movement.setStockVersionAfter(nextStockVersion);
                movement.setReason(validReason);
                movement.setPerformedBy(actor);
                movement.setCreatedAt(now);
                StockMovement savedMovement = stockMovementRepository.saveAndFlush(movement);

                StockMovementResponse movementResp = toMovementResponse(savedMovement);
                StockAdjustmentResponse response = new StockAdjustmentResponse(
                        acquire.operationRequestId(),
                        product.getId(),
                        product.getCode(),
                        product.getName(),
                        stockBefore,
                        actual,
                        difference,
                        actual,
                        nextStockVersion,
                        true,
                        "Đã xác nhận điều chỉnh tồn kho theo kết quả kiểm kê.",
                        movementResp
                );
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "STOCK_ADJUSTMENT",
                        "PRODUCT",
                        product.getCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "adjusted", true,
                                "stockBefore", stockBefore,
                                "actualQuantity", actual,
                                "difference", difference,
                                "stockVersionAfter", nextStockVersion,
                                "reason", validReason
                        )
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, extractErrorCode(exception), exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<StockMovementResponse> listMovements(
            String query,
            Long productId,
            String movementType,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        VietnamTime.validateDateRange(fromDate, toDate);
        String normalizedType = normalizeOptionalMovementType(movementType);
        Instant from = VietnamTime.startOfDayUtc(fromDate);
        Instant toExclusive = VietnamTime.endExclusiveOfDayUtc(toDate);

        return PageResponse.from(
                stockMovementRepository.search(
                        ValidationRules.blankToNull(query),
                        productId,
                        normalizedType,
                        from,
                        toExclusive,
                        pageable
                ).map(this::toMovementResponse)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OperationLookupResponse> listOperations(Pageable pageable) {
        return PageResponse.from(
                operationRequestRepository.findByOperationTypeInOrderByCreatedAtDesc(WAREHOUSE_OP_TYPES, pageable)
                        .map(this::toOperationLookupResponse)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public OperationLookupResponse lookupOperation(String operationRequestId) {
        OperationRequest op = operationRequestRepository.findDetailById(ValidationRules.blankToNull(operationRequestId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy mã yêu cầu thao tác. Nếu chưa xác định được giao dịch, vui lòng giữ hàng và báo Quản lý."));
        return toOperationLookupResponse(op);
    }

    private User requireActiveWarehouseActor(Long actorId) {
        User user = userRepository.findById(actorId)
                .orElseThrow(() -> new AccountAccessDeniedException("Tài khoản thực hiện không tồn tại."));
        if (!STATUS_ACTIVE.equals(user.getStatus()) || !"WAREHOUSE".equals(user.getRole())) {
            throw new AccountAccessDeniedException("Tài khoản không còn quyền Nhân viên kho hoạt động.");
        }
        return user;
    }

    private Map<Long, MergedReceiptLine> mergeAndValidateReceiptItems(List<PurchaseReceiptItemRequest> items) {
        Map<Long, MergedReceiptLine> merged = new TreeMap<>();
        for (PurchaseReceiptItemRequest input : items) {
            Long productId = input.productId();
            int qty = input.quantity();
            BigDecimal cost = ValidationRules.validateVndAmount(input.unitCost(), "Đơn giá nhập");

            MergedReceiptLine existing = merged.get(productId);
            if (existing == null) {
                merged.put(productId, new MergedReceiptLine(productId, qty, cost));
            } else {
                if (existing.unitCost.compareTo(cost) != 0) {
                    throw new BusinessRuleException(
                            "Cùng sản phẩm nhưng khác đơn giá nhập phải tách thành phiếu nhập riêng.");
                }
                long sum = (long) existing.quantity + qty;
                if (sum > Integer.MAX_VALUE) {
                    throw new BusinessRuleException("Số lượng nhập sản phẩm vượt quá giới hạn.");
                }
                merged.put(productId, new MergedReceiptLine(productId, (int) sum, cost));
            }
        }
        return merged;
    }

    private List<Map<String, Object>> toSanitizedItems(Map<Long, MergedReceiptLine> merged) {
        return merged.values().stream()
                .map(line -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productId", line.productId);
                    m.put("quantity", line.quantity);
                    m.put("unitCost", line.unitCost);
                    return m;
                })
                .toList();
    }

    private PurchaseReceiptSummaryResponse toReceiptSummary(PurchaseReceipt r) {
        return new PurchaseReceiptSummaryResponse(
                r.getId(),
                r.getReceiptCode(),
                r.getSupplier().getId(),
                r.getSupplier().getCode(),
                r.getSupplier().getName(),
                r.getStatus(),
                r.getTotalAmount(),
                r.getCreatedBy().getId(),
                r.getCreatedBy().getFullName(),
                r.getConfirmedBy() != null ? r.getConfirmedBy().getId() : null,
                r.getConfirmedBy() != null ? r.getConfirmedBy().getFullName() : null,
                r.getRowVersion(),
                r.getCreatedAt(),
                r.getConfirmedAt()
        );
    }

    private PurchaseReceiptDetailResponse toReceiptDetail(PurchaseReceipt r) {
        List<PurchaseReceiptLineResponse> lines = purchaseReceiptItemRepository
                .findByReceipt_IdOrderByProduct_IdAsc(r.getId()).stream()
                .map(i -> new PurchaseReceiptLineResponse(
                        i.getId(),
                        i.getProduct().getId(),
                        i.getProductCode(),
                        i.getProductName(),
                        i.getUnit(),
                        i.getQuantity(),
                        i.getUnitCost(),
                        i.getUnitCost().multiply(BigDecimal.valueOf(i.getQuantity()))
                ))
                .toList();
        return new PurchaseReceiptDetailResponse(
                r.getId(),
                r.getReceiptCode(),
                r.getSupplier().getId(),
                r.getSupplier().getCode(),
                r.getSupplier().getName(),
                r.getStatus(),
                r.getTotalAmount(),
                r.getCreatedBy().getId(),
                r.getCreatedBy().getFullName(),
                r.getConfirmedBy() != null ? r.getConfirmedBy().getId() : null,
                r.getConfirmedBy() != null ? r.getConfirmedBy().getFullName() : null,
                r.getRowVersion(),
                r.getCreatedAt(),
                r.getUpdatedAt(),
                r.getConfirmedAt(),
                lines
        );
    }

    private StockMovementResponse toMovementResponse(StockMovement m) {
        PurchaseReceiptItem pri = m.getReceiptItem();
        OrderItem oi = m.getOrderItem();
        boolean formulaAnomaly = m.getStockBefore() == null
                || m.getQuantityChange() == null
                || m.getStockAfter() == null
                || m.getStockAfter() != (m.getStockBefore() + m.getQuantityChange());
        return new StockMovementResponse(
                m.getId(),
                m.getProduct().getId(),
                m.getProduct().getCode(),
                m.getProduct().getName(),
                m.getProduct().getUnit(),
                m.getProduct().getStatus(),
                m.getMovementType(),
                m.getQuantityChange(),
                m.getStockBefore(),
                m.getStockAfter(),
                m.getStockVersionAfter(),
                pri != null ? pri.getReceipt().getId() : null,
                pri != null ? pri.getReceipt().getReceiptCode() : null,
                oi != null ? oi.getOrder().getId() : null,
                oi != null ? oi.getOrder().getOrderCode() : null,
                m.getOperationRequest().getId(),
                m.getReason(),
                m.getPerformedBy().getId(),
                m.getPerformedBy().getFullName(),
                m.getCreatedAt(),
                formulaAnomaly
        );
    }

    private OperationLookupResponse toOperationLookupResponse(OperationRequest op) {
        List<StockMovementResponse> movements = stockMovementRepository
                .findByOperationRequest_IdOrderByIdAsc(op.getId()).stream()
                .map(this::toMovementResponse)
                .toList();
        PurchaseReceiptSummaryResponse receiptSummary = op.getReceipt() != null
                ? purchaseReceiptRepository.findDetailById(op.getReceipt().getId())
                        .map(this::toReceiptSummary)
                        .orElse(null)
                : null;
        String guidance = switch (op.getStatus()) {
            case OperationRequestService.STATUS_SUCCEEDED ->
                    "Yêu cầu ĐÃ GHI NHẬN thành công. Sử dụng kết quả cũ bên dưới, tuyệt đối không gửi lặp lại.";
            case OperationRequestService.STATUS_FAILED_NO_COMMIT ->
                    "Yêu cầu CHẮC CHẮN CHƯA GHI NHẬN và không còn đang xử lý. Kiểm tra lại hàng hóa, tồn/mốc rồi mới thử lại nếu cần.";
            default ->
                    "Yêu cầu đang xử lý hoặc CHƯA XÁC ĐỊNH kết quả. Giữ hàng liên quan, báo Quản lý, không gửi lặp hay tạo mã mới.";
        };
        return new OperationLookupResponse(
                op.getId(),
                op.getOperationType(),
                op.getStatus(),
                op.getErrorCode(),
                op.getActor().getFullName(),
                op.getCreatedAt(),
                op.getUpdatedAt(),
                op.getCompletedAt(),
                op.getResultPayload(),
                guidance,
                receiptSummary,
                movements
        );
    }

    private ProductResponse toProductResponse(Product product) {
        StockAlertLevel alert = StockAlertLevel.fromQuantity(product.getStockQuantity());
        Category category = product.getCategory();
        return new ProductResponse(
                product.getId(),
                category.getId(),
                category.getName(),
                category.getStatus(),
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

    private String normalizeOptionalReceiptStatus(String raw) {
        String cleaned = ValidationRules.blankToNull(raw);
        if (cleaned == null) {
            return null;
        }
        String upper = cleaned.toUpperCase(Locale.ROOT);
        if (!RECEIPT_STATUSES.contains(upper)) {
            throw new BusinessRuleException("Trạng thái phiếu nhập chỉ chấp nhận PENDING hoặc CONFIRMED.");
        }
        return upper;
    }

    private String normalizeOptionalMovementType(String raw) {
        String cleaned = ValidationRules.blankToNull(raw);
        if (cleaned == null) {
            return null;
        }
        String upper = cleaned.toUpperCase(Locale.ROOT);
        if (!MOVEMENT_TYPES.contains(upper)) {
            throw new BusinessRuleException("Loại biến động kho chỉ chấp nhận IMPORT, EXPORT, SALE hoặc ADJUSTMENT.");
        }
        return upper;
    }

    private String generateUniqueReceiptCode() {
        String datePart = VietnamTime.todayVn().format(CODE_DATE_FMT);
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = "PNK-" + datePart + "-" + randomSuffix();
            if (!purchaseReceiptRepository.existsByReceiptCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return "PNK-" + datePart + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private static String randomSuffix() {
        final String chars = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ";
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(CODE_RANDOM.nextInt(chars.length())));
        }
        return sb.toString();
    }

    private static String extractErrorCode(RuntimeException ex) {
        if (ex instanceof ConflictException ce) {
            return ce.getErrorCode();
        }
        if (ex instanceof BusinessRuleException) {
            return "BUSINESS_RULE_VIOLATION";
        }
        if (ex instanceof ResourceNotFoundException) {
            return "NOT_FOUND";
        }
        if (ex instanceof AccountAccessDeniedException) {
            return "ACCOUNT_ACCESS_DENIED";
        }
        return "INTERNAL_ERROR";
    }

    private record MergedReceiptLine(Long productId, int quantity, BigDecimal unitCost) {
    }
}
