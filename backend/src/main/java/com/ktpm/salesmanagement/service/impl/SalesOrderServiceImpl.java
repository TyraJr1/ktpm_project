package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.common.StockAlertLevel;
import com.ktpm.salesmanagement.common.ValidationRules;
import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.request.PaymentEventCreateRequest;
import com.ktpm.salesmanagement.dto.request.PaymentEventUpdateRequest;
import com.ktpm.salesmanagement.dto.request.SaleCancelRequest;
import com.ktpm.salesmanagement.dto.request.SaleHandoverChangeRequest;
import com.ktpm.salesmanagement.dto.request.SaleRefundRecordRequest;
import com.ktpm.salesmanagement.dto.request.SaleRequestConfirmRequest;
import com.ktpm.salesmanagement.dto.request.SaleRequestItemInput;
import com.ktpm.salesmanagement.dto.request.SaleRequestLockRequest;
import com.ktpm.salesmanagement.dto.response.CategoryResponse;
import com.ktpm.salesmanagement.dto.response.InvoiceDetailResponse;
import com.ktpm.salesmanagement.dto.response.InvoiceSummaryResponse;
import com.ktpm.salesmanagement.dto.response.OperationStatusResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.PaymentEventResponse;
import com.ktpm.salesmanagement.dto.response.ProductResponse;
import com.ktpm.salesmanagement.dto.response.SaleConfirmResponse;
import com.ktpm.salesmanagement.dto.response.SaleReconciliationResponse;
import com.ktpm.salesmanagement.dto.response.SaleRequestItemResponse;
import com.ktpm.salesmanagement.dto.response.SaleRequestResponse;
import com.ktpm.salesmanagement.dto.response.SalesDashboardResponse;
import com.ktpm.salesmanagement.entity.Category;
import com.ktpm.salesmanagement.entity.Customer;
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
import com.ktpm.salesmanagement.exception.AccountAccessDeniedException;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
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
import com.ktpm.salesmanagement.service.SalesOrderService;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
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
public class SalesOrderServiceImpl implements SalesOrderService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String COMPLETED = "COMPLETED";
    private static final Set<String> SALE_STATUSES = Set.of("CHOT", "DANG_XU_LY", "HOAN_TAT", "HUY", "CHO_DOI_SOAT");
    private static final Set<String> EVENT_TYPES = Set.of("RECEIVE", "REFUND", "CHANGE_RETURN");
    private static final Set<String> VERIFICATION_STATUSES = Set.of("PENDING", "CONFIRMED", "NOT_OCCURRED", "UNKNOWN");
    private static final Set<String> HANDOVER_STATUSES = Set.of("NOT_DONE", "DONE", "UNKNOWN");
    private static final Set<String> CHANGE_STATUSES = Set.of("NOT_REQUIRED", "NOT_DONE", "DONE", "UNKNOWN");
    private static final DateTimeFormatter CODE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final SecureRandom CODE_RANDOM = new SecureRandom();

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final SaleRequestRepository saleRequestRepository;
    private final SaleRequestItemRepository saleRequestItemRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final InvoiceRepository invoiceRepository;
    private final StockMovementRepository stockMovementRepository;
    private final OperationRequestRepository operationRequestRepository;
    private final InvoiceQueryService invoiceQueryService;
    private final OperationRequestService operationRequestService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    public SalesOrderServiceImpl(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository,
            SaleRequestRepository saleRequestRepository,
            SaleRequestItemRepository saleRequestItemRepository,
            PaymentEventRepository paymentEventRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            InvoiceRepository invoiceRepository,
            StockMovementRepository stockMovementRepository,
            OperationRequestRepository operationRequestRepository,
            InvoiceQueryService invoiceQueryService,
            OperationRequestService operationRequestService,
            AuditLogService auditLogService,
            PlatformTransactionManager transactionManager
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.saleRequestRepository = saleRequestRepository;
        this.saleRequestItemRepository = saleRequestItemRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.invoiceRepository = invoiceRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.operationRequestRepository = operationRequestRepository;
        this.invoiceQueryService = invoiceQueryService;
        this.operationRequestService = operationRequestService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public SalesDashboardResponse getDashboard() {
        LocalDate today = VietnamTime.todayVn();
        Instant from = VietnamTime.startOfDayUtc(today);
        Instant toExclusive = VietnamTime.endExclusiveOfDayUtc(today);

        BigDecimal todayRevenue = invoiceRepository.sumTotalAmountByStatusAndDateRange(COMPLETED, from, toExclusive);
        long todayCount = invoiceRepository.countByStatusAndDateRange(COMPLETED, from, toExclusive);
        long activeProducts = productRepository.countByStatus(STATUS_ACTIVE);
        long totalCustomers = customerRepository.count();
        long pendingReconciliationCount = saleRequestRepository.countBySaleStatusIn(
                List.of("CHOT", "DANG_XU_LY", "CHO_DOI_SOAT"));
        List<InvoiceSummaryResponse> recentInvoices = invoiceQueryService
                .search(null, null, null, null, null, null, null, PageRequest.of(0, 10))
                .content();

        return new SalesDashboardResponse(
                VietnamTime.nowUtc(),
                todayRevenue == null ? BigDecimal.ZERO : todayRevenue,
                todayCount,
                activeProducts,
                totalCustomers,
                pendingReconciliationCount,
                recentInvoices
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> listProducts(String query, Long categoryId, Pageable pageable) {
        return PageResponse.from(
                productRepository.search(
                        ValidationRules.blankToNull(query),
                        categoryId,
                        STATUS_ACTIVE,
                        null,
                        pageable
                ).map(this::toProductResponse)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> listActiveCategories() {
        return categoryRepository.findAllByStatusOrderByNameAscIdAsc(STATUS_ACTIVE).stream()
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
    public SaleRequestResponse lockSaleRequest(SaleRequestLockRequest request, Long actorId) {
        String paymentMethod = ValidationRules.normalizePaymentMethod(request.paymentMethod());
        Map<Long, MergedCartLine> merged = mergeCartItems(request.items());

        List<Map<String, Object>> sanitizedItems = merged.values().stream()
                .map(line -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productId", line.productId);
                    m.put("quantity", line.quantity);
                    if (line.expectedUnitPrice != null) {
                        m.put("expectedUnitPrice", line.expectedUnitPrice);
                    }
                    return m;
                })
                .toList();
        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("customerId", request.customerId());
        sanitizedReq.put("paymentMethod", paymentMethod);
        sanitizedReq.put("items", sanitizedItems);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "SALE_REQUEST_LOCK", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SaleRequestResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveSalesActor(actorId);
                Customer customer = null;
                if (request.customerId() != null) {
                    customer = customerRepository.findById(request.customerId())
                            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ khách hàng."));
                }

                List<Long> sortedProductIds = new ArrayList<>(merged.keySet());
                List<Product> products = productRepository.findAllById(sortedProductIds);
                Map<Long, Product> productMap = products.stream()
                        .collect(Collectors.toMap(Product::getId, p -> p));

                List<SaleRequestItem> entities = new ArrayList<>();
                BigDecimal totalAmount = BigDecimal.ZERO;

                for (Long productId : sortedProductIds) {
                    MergedCartLine line = merged.get(productId);
                    Product product = productMap.get(productId);
                    if (product == null) {
                        throw new ResourceNotFoundException("Không tìm thấy sản phẩm có ID = " + productId);
                    }
                    if (!STATUS_ACTIVE.equals(product.getStatus())) {
                        throw new ConflictException("PRODUCT_INACTIVE",
                                "Sản phẩm \"" + product.getName() + "\" đã ngừng kinh doanh, không thể chốt bán.",
                                Map.of("productId", product.getId(), "productCode", product.getCode()));
                    }
                    if (line.expectedUnitPrice != null
                            && product.getSalePrice().compareTo(line.expectedUnitPrice) != 0) {
                        throw new ConflictException("PRICE_CHANGED",
                                "Giá bán sản phẩm \"" + product.getName()
                                        + "\" đã thay đổi. Vui lòng cập nhật giỏ hàng và thống nhất lại với khách.",
                                Map.of(
                                        "productId", product.getId(),
                                        "productCode", product.getCode(),
                                        "expectedUnitPrice", line.expectedUnitPrice,
                                        "currentUnitPrice", product.getSalePrice()
                                ));
                    }
                    if (product.getStockQuantity() < line.quantity) {
                        throw new ConflictException("INSUFFICIENT_STOCK",
                                "Sản phẩm \"" + product.getName() + "\" không đủ tồn kho (còn "
                                        + product.getStockQuantity() + ", cần " + line.quantity + ").",
                                Map.of(
                                        "productId", product.getId(),
                                        "productCode", product.getCode(),
                                        "availableStock", product.getStockQuantity(),
                                        "requestedQuantity", line.quantity
                                ));
                    }

                    BigDecimal unitPrice = ValidationRules.validateVndAmount(product.getSalePrice(), "Đơn giá bán");
                    BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(line.quantity));
                    totalAmount = totalAmount.add(lineTotal);

                    SaleRequestItem item = new SaleRequestItem();
                    item.setProduct(product);
                    item.setProductCode(product.getCode());
                    item.setProductName(product.getName());
                    item.setUnit(product.getUnit());
                    item.setQuantity(line.quantity);
                    item.setUnitPrice(unitPrice);
                    entities.add(item);
                }

                totalAmount = ValidationRules.validateVndAmount(totalAmount, "Tổng tiền yêu cầu bán");
                Instant now = VietnamTime.nowUtc();

                SaleRequest sr = new SaleRequest();
                sr.setRequestCode(UUID.randomUUID().toString());
                sr.setCreatedBy(actor);
                sr.setCustomer(customer);
                sr.setTotalAmount(totalAmount);
                sr.setPaymentMethod(paymentMethod);
                sr.setSaleStatus("CHOT");
                sr.setHandoverStatus("NOT_DONE");
                sr.setChangeStatus("NOT_REQUIRED");
                sr.setClosedAt(now);
                sr.setRowVersion(0L);
                sr.setUpdatedAt(now);
                SaleRequest savedSr = saleRequestRepository.saveAndFlush(sr);

                for (SaleRequestItem item : entities) {
                    item.setSaleRequest(savedSr);
                }
                saleRequestItemRepository.saveAllAndFlush(entities);

                SaleRequestResponse response = buildSaleRequestResponse(savedSr);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), savedSr.getId(), null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "SALE_REQUEST_LOCK",
                        "SALE_REQUEST",
                        savedSr.getRequestCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "requestCode", savedSr.getRequestCode(),
                                "paymentMethod", savedSr.getPaymentMethod(),
                                "totalAmount", savedSr.getTotalAmount(),
                                "itemCount", entities.size()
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
    public SaleRequestResponse getSaleRequest(String requestCode) {
        SaleRequest sr = saleRequestRepository.findByRequestCode(ValidationRules.blankToNull(requestCode))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu bán hàng."));
        return buildSaleRequestResponse(sr);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SaleRequestResponse> searchSaleRequests(
            String requestCode,
            String invoiceCode,
            String saleStatus,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        VietnamTime.validateDateRange(fromDate, toDate);
        String normalizedStatus = normalizeOptionalSaleStatus(saleStatus);
        Instant from = VietnamTime.startOfDayUtc(fromDate);
        Instant toExclusive = VietnamTime.endExclusiveOfDayUtc(toDate);
        return PageResponse.from(
                saleRequestRepository.search(
                        ValidationRules.blankToNull(requestCode),
                        ValidationRules.blankToNull(invoiceCode),
                        normalizedStatus,
                        from,
                        toExclusive,
                        pageable
                ).map(this::buildSaleRequestResponse)
        );
    }

    @Override
    public SaleRequestResponse recordPaymentEvent(String requestCode, PaymentEventCreateRequest request, Long actorId) {
        String eventType = normalizeEnum(request.eventType(), EVENT_TYPES, "Loại sự kiện thanh toán");
        if (!"RECEIVE".equals(eventType)) {
            throw new BusinessRuleException("Vui lòng dùng chức năng đối soát hoàn tiền/tiền thừa cho loại sự kiện này.");
        }
        String verificationStatus = normalizeEnum(
                request.verificationStatus(), VERIFICATION_STATUSES, "Trạng thái xác minh thanh toán");
        BigDecimal amount = request.amount() == null
                ? null : ValidationRules.validateVndAmount(request.amount(), "Số tiền thanh toán");
        if ("CONFIRMED".equals(verificationStatus) && amount == null) {
            throw new BusinessRuleException("Vui lòng nhập số tiền thực nhận khi xác nhận thanh toán.");
        }
        String externalRef = ValidationRules.blankToNull(request.externalReference());
        String evidenceNote = ValidationRules.blankToNull(request.evidenceNote());
        ValidationRules.rejectSensitiveCardData(externalRef, "Mã tham chiếu thanh toán");
        ValidationRules.rejectSensitiveCardData(evidenceNote, "Ghi chú đối soát thanh toán");

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("requestCode", requestCode);
        sanitizedReq.put("eventType", eventType);
        sanitizedReq.put("amount", amount);
        sanitizedReq.put("verificationStatus", verificationStatus);
        sanitizedReq.put("externalReference", externalRef);
        sanitizedReq.put("evidenceNote", evidenceNote);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "SALE_PAYMENT_RECORD", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SaleRequestResponse.class);
        }

        Long[] lockedSrId = new Long[1];
        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveSalesActor(actorId);
                SaleRequest sr = saleRequestRepository.findByRequestCodeForUpdate(requestCode)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu bán hàng."));
                lockedSrId[0] = sr.getId();

                if ("HOAN_TAT".equals(sr.getSaleStatus()) || "HUY".equals(sr.getSaleStatus())) {
                    throw new ConflictException("SALE_REQUEST_CLOSED",
                            "Yêu cầu bán hàng đã hoàn tất hoặc đã hủy, không thể ghi nhận thêm khoản thu.");
                }
                List<PaymentEvent> existingEvents = paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(sr.getId());
                if (existingEvents.stream().anyMatch(e -> "UNKNOWN".equals(e.getVerificationStatus()))) {
                    throw new ConflictException("PAYMENT_UNKNOWN_EXISTS",
                            "Đang có sự kiện thanh toán chưa xác định kết quả. Vui lòng xác minh sự kiện cũ trong Đối soát trước khi ghi thêm.");
                }

                if (sr.getTotalAmount().compareTo(BigDecimal.ZERO) == 0 && amount != null && amount.compareTo(BigDecimal.ZERO) > 0
                        && !"CASH".equals(sr.getPaymentMethod())) {
                    throw new BusinessRuleException("Giao dịch tổng tiền 0 đồng không thu thêm tiền.");
                }

                Instant now = VietnamTime.nowUtc();
                PaymentEvent event = new PaymentEvent();
                event.setSaleRequest(sr);
                event.setOperationRequest(operationRequestRepository.getReferenceById(acquire.operationRequestId()));
                event.setEventType("RECEIVE");
                event.setAmount(amount);
                event.setVerificationStatus(verificationStatus);
                event.setExternalReference(externalRef);
                event.setEvidenceNote(evidenceNote);
                event.setRecordedBy(actor);
                event.setCreatedAt(now);
                if (!"PENDING".equals(verificationStatus)) {
                    event.setVerifiedBy(actor);
                    event.setVerifiedAt(now);
                }
                paymentEventRepository.saveAndFlush(event);

                boolean mismatchNonCash = ("TRANSFER".equals(sr.getPaymentMethod()) || "CARD".equals(sr.getPaymentMethod()))
                        && "CONFIRMED".equals(verificationStatus)
                        && amount != null
                        && amount.compareTo(sr.getTotalAmount()) != 0;

                if ("UNKNOWN".equals(verificationStatus) || mismatchNonCash) {
                    sr.setSaleStatus("CHO_DOI_SOAT");
                    sr.setRowVersion(sr.getRowVersion() + 1L);
                    sr.setUpdatedAt(now);
                    saleRequestRepository.save(sr);
                }

                SaleRequestResponse response = buildSaleRequestResponse(sr);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), sr.getId(), null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "SALE_PAYMENT_RECORD",
                        "PAYMENT_EVENT",
                        String.valueOf(event.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "requestCode", sr.getRequestCode(),
                                "verificationStatus", verificationStatus,
                                "amount", amount == null ? BigDecimal.ZERO : amount,
                                "mismatchNonCash", mismatchNonCash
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
    public SaleRequestResponse updatePaymentEvent(
            String requestCode,
            Long eventId,
            PaymentEventUpdateRequest request,
            Long actorId
    ) {
        String verificationStatus = normalizeEnum(
                request.verificationStatus(), VERIFICATION_STATUSES, "Trạng thái xác minh thanh toán");
        BigDecimal amount = request.amount() == null
                ? null : ValidationRules.validateVndAmount(request.amount(), "Số tiền thanh toán");
        String externalRef = ValidationRules.blankToNull(request.externalReference());
        String evidenceNote = ValidationRules.blankToNull(request.evidenceNote());
        ValidationRules.rejectSensitiveCardData(externalRef, "Mã tham chiếu thanh toán");
        ValidationRules.rejectSensitiveCardData(evidenceNote, "Ghi chú đối soát thanh toán");

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("requestCode", requestCode);
        sanitizedReq.put("eventId", eventId);
        sanitizedReq.put("amount", amount);
        sanitizedReq.put("verificationStatus", verificationStatus);
        sanitizedReq.put("externalReference", externalRef);
        sanitizedReq.put("evidenceNote", evidenceNote);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "SALE_PAYMENT_VERIFY", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SaleRequestResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveSalesActor(actorId);
                SaleRequest sr = saleRequestRepository.findByRequestCodeForUpdate(requestCode)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu bán hàng."));
                PaymentEvent event = paymentEventRepository.findByIdAndSaleRequest_Id(eventId, sr.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sự kiện thanh toán."));

                if ("HOAN_TAT".equals(sr.getSaleStatus())) {
                    throw new ConflictException("SALE_REQUEST_COMPLETED",
                            "Giao dịch bán hàng đã hoàn tất, không được thay đổi chứng từ thanh toán.");
                }

                Instant now = VietnamTime.nowUtc();
                if (amount != null) {
                    event.setAmount(amount);
                } else if ("CONFIRMED".equals(verificationStatus) && event.getAmount() == null) {
                    throw new BusinessRuleException("Số tiền xác minh không được để trống.");
                }
                event.setVerificationStatus(verificationStatus);
                if (externalRef != null) {
                    event.setExternalReference(externalRef);
                }
                if (evidenceNote != null) {
                    event.setEvidenceNote(evidenceNote);
                }
                event.setVerifiedBy(actor);
                event.setVerifiedAt(now);
                paymentEventRepository.save(event);

                sr.setRowVersion(sr.getRowVersion() + 1L);
                sr.setUpdatedAt(now);
                saleRequestRepository.save(sr);

                SaleRequestResponse response = buildSaleRequestResponse(sr);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), sr.getId(), null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "SALE_PAYMENT_VERIFY",
                        "PAYMENT_EVENT",
                        String.valueOf(event.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "requestCode", sr.getRequestCode(),
                                "eventType", event.getEventType(),
                                "verificationStatus", verificationStatus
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
    public SaleConfirmResponse confirmSaleRequest(String requestCode, SaleRequestConfirmRequest request, Long actorId) {
        String rawOpId = request == null ? null : request.operationRequestId();
        var acquire = operationRequestService.acquire(
                rawOpId, "SALE_CONFIRM", actorId, null, null, Map.of("requestCode", requestCode));
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SaleConfirmResponse.class);
        }

        Long[] lockedSrId = new Long[1];
        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveSalesActor(actorId);
                SaleRequest sr = saleRequestRepository.findByRequestCodeForUpdate(requestCode)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu bán hàng."));
                lockedSrId[0] = sr.getId();

                if ("HOAN_TAT".equals(sr.getSaleStatus())) {
                    Order existingOrder = orderRepository.findBySaleRequest_Id(sr.getId())
                            .orElseThrow(() -> new IllegalStateException("Đơn hàng hoàn tất bị thiếu bản ghi order."));
                    Invoice existingInvoice = invoiceRepository.findByOrder_Id(existingOrder.getId())
                            .orElseThrow(() -> new IllegalStateException("Đơn hàng hoàn tất bị thiếu hóa đơn."));
                    PaymentSummary paymentSummary = summarizePayments(
                            sr, paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(sr.getId()));
                    InvoiceDetailResponse invoiceDetail = invoiceQueryService.getDetail(existingInvoice.getId());
                    SaleConfirmResponse replay = new SaleConfirmResponse(
                            acquire.operationRequestId(),
                            sr.getRequestCode(),
                            existingOrder.getId(),
                            existingOrder.getOrderCode(),
                            existingInvoice.getId(),
                            existingInvoice.getInvoiceCode(),
                            sr.getSaleStatus(),
                            sr.getHandoverStatus(),
                            sr.getChangeStatus(),
                            sr.getPaymentMethod(),
                            sr.getTotalAmount(),
                            paymentSummary.verifiedReceived,
                            paymentSummary.changeAmount,
                            existingOrder.getCreatedAt(),
                            invoiceDetail
                    );
                    operationRequestService.markSucceededInCurrentTransaction(
                            acquire.operationRequestId(), sr.getId(), null, replay);
                    return replay;
                }

                if ("HUY".equals(sr.getSaleStatus())) {
                    throw new ConflictException("SALE_REQUEST_CANCELLED",
                            "Yêu cầu bán hàng đã bị hủy, không thể xác nhận.");
                }
                if ("DANG_XU_LY".equals(sr.getSaleStatus())) {
                    throw new ConflictException("SALE_REQUEST_PROCESSING",
                            "Yêu cầu bán hàng đang được xử lý. Vui lòng đối soát kết quả.");
                }

                Customer customer = null;
                if (sr.getCustomer() != null) {
                    customer = customerRepository.findById(sr.getCustomer().getId())
                            .orElseThrow(() -> new ConflictException("CUSTOMER_NOT_FOUND",
                                    "Hồ sơ khách hàng liên kết không còn tồn tại."));
                }

                List<SaleRequestItem> reqItems = saleRequestItemRepository.findBySaleRequest_IdOrderByProduct_IdAsc(sr.getId());
                if (reqItems.isEmpty()) {
                    throw new ConflictException("EMPTY_SALE_REQUEST", "Yêu cầu bán hàng không có dòng sản phẩm.");
                }

                List<PaymentEvent> paymentEvents = paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(sr.getId());
                PaymentSummary paymentSummary = summarizePayments(sr, paymentEvents);
                if (!paymentSummary.paymentReady) {
                    throw new ConflictException("PAYMENT_NOT_VERIFIED",
                            "Khoản thanh toán chưa được xác minh hợp lệ hoặc đang có giao dịch chưa rõ kết quả.");
                }

                List<Long> sortedProductIds = reqItems.stream()
                        .map(item -> item.getProduct().getId())
                        .distinct()
                        .sorted()
                        .toList();
                Map<Long, Product> lockedProducts = productRepository.findAllByIdInOrderByIdAscForUpdate(sortedProductIds)
                        .stream()
                        .collect(Collectors.toMap(Product::getId, p -> p));

                BigDecimal recomputedTotal = BigDecimal.ZERO;
                for (SaleRequestItem item : reqItems) {
                    Product product = lockedProducts.get(item.getProduct().getId());
                    if (product == null) {
                        throw new ConflictException("PRODUCT_NOT_FOUND",
                                "Sản phẩm \"" + item.getProductName() + "\" không còn tồn tại.");
                    }
                    if (!STATUS_ACTIVE.equals(product.getStatus())) {
                        throw new ConflictException("PRODUCT_INACTIVE",
                                "Sản phẩm \"" + product.getName() + "\" đã ngừng kinh doanh.");
                    }
                    if (product.getSalePrice().compareTo(item.getUnitPrice()) != 0) {
                        throw new ConflictException("PRICE_CHANGED",
                                "Giá bán sản phẩm \"" + product.getName() + "\" đã thay đổi so với lúc chốt.",
                                Map.of("productId", product.getId(), "productCode", product.getCode(),
                                        "lockedPrice", item.getUnitPrice(), "currentPrice", product.getSalePrice()));
                    }
                    if (item.getQuantity() == null || item.getQuantity() <= 0) {
                        throw new ConflictException("INVALID_QUANTITY", "Số lượng bán phải là số nguyên dương.");
                    }
                    if (product.getStockQuantity() < item.getQuantity()) {
                        throw new ConflictException("INSUFFICIENT_STOCK",
                                "Sản phẩm \"" + product.getName() + "\" không đủ tồn kho (còn "
                                        + product.getStockQuantity() + ", cần " + item.getQuantity() + ").",
                                Map.of("productId", product.getId(), "productCode", product.getCode(),
                                        "availableStock", product.getStockQuantity(), "requestedQuantity", item.getQuantity()));
                    }
                    recomputedTotal = recomputedTotal.add(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
                }

                if (recomputedTotal.compareTo(sr.getTotalAmount()) != 0) {
                    throw new ConflictException("TOTAL_MISMATCH", "Tổng tiền yêu cầu bán không khớp chi tiết.");
                }

                Instant now = VietnamTime.nowUtc();
                OperationRequest opRef = operationRequestRepository.getReferenceById(acquire.operationRequestId());

                Order order = new Order();
                order.setOrderCode(generateUniqueOrderCode());
                order.setSaleRequest(sr);
                order.setCustomer(customer);
                order.setSeller(actor);
                order.setTotalAmount(sr.getTotalAmount());
                order.setCreatedAt(now);
                Order savedOrder = orderRepository.saveAndFlush(order);

                for (SaleRequestItem reqItem : reqItems) {
                    Product product = lockedProducts.get(reqItem.getProduct().getId());
                    int stockBefore = product.getStockQuantity();
                    int stockAfter = stockBefore - reqItem.getQuantity();
                    long nextStockVersion = product.getStockVersion() + 1L;

                    OrderItem oi = new OrderItem();
                    oi.setOrder(savedOrder);
                    oi.setProduct(product);
                    oi.setProductCode(reqItem.getProductCode());
                    oi.setProductName(reqItem.getProductName());
                    oi.setUnit(reqItem.getUnit());
                    oi.setQuantity(reqItem.getQuantity());
                    oi.setUnitPrice(reqItem.getUnitPrice());
                    OrderItem savedOi = orderItemRepository.saveAndFlush(oi);

                    product.setStockQuantity(stockAfter);
                    product.setStockVersion(nextStockVersion);
                    product.setUpdatedAt(now);
                    productRepository.save(product);

                    StockMovement movement = new StockMovement();
                    movement.setProduct(product);
                    movement.setOperationRequest(opRef);
                    movement.setMovementType("SALE");
                    movement.setStockBefore(stockBefore);
                    movement.setQuantityChange(-reqItem.getQuantity());
                    movement.setStockAfter(stockAfter);
                    movement.setStockVersionAfter(nextStockVersion);
                    movement.setOrderItem(savedOi);
                    movement.setPerformedBy(actor);
                    movement.setCreatedAt(now);
                    stockMovementRepository.save(movement);
                }

                Invoice invoice = new Invoice();
                invoice.setInvoiceCode(generateUniqueInvoiceCode());
                invoice.setOrder(savedOrder);
                invoice.setTotalAmount(savedOrder.getTotalAmount());
                invoice.setPaymentMethod(sr.getPaymentMethod());
                invoice.setStatus(COMPLETED);
                invoice.setIssuedAt(now);
                Invoice savedInvoice = invoiceRepository.saveAndFlush(invoice);

                sr.setSaleStatus("HOAN_TAT");
                sr.setChangeStatus(paymentSummary.changeAmount.compareTo(BigDecimal.ZERO) > 0
                        ? "NOT_DONE" : "NOT_REQUIRED");
                sr.setRowVersion(sr.getRowVersion() + 1L);
                sr.setUpdatedAt(now);
                saleRequestRepository.save(sr);

                InvoiceDetailResponse invoiceDetail = invoiceQueryService.getDetail(savedInvoice.getId());
                SaleConfirmResponse response = new SaleConfirmResponse(
                        acquire.operationRequestId(),
                        sr.getRequestCode(),
                        savedOrder.getId(),
                        savedOrder.getOrderCode(),
                        savedInvoice.getId(),
                        savedInvoice.getInvoiceCode(),
                        sr.getSaleStatus(),
                        sr.getHandoverStatus(),
                        sr.getChangeStatus(),
                        sr.getPaymentMethod(),
                        sr.getTotalAmount(),
                        paymentSummary.verifiedReceived,
                        paymentSummary.changeAmount,
                        savedOrder.getCreatedAt(),
                        invoiceDetail
                );

                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), sr.getId(), null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "SALE_CONFIRM",
                        "INVOICE",
                        savedInvoice.getInvoiceCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "requestCode", sr.getRequestCode(),
                                "orderCode", savedOrder.getOrderCode(),
                                "invoiceCode", savedInvoice.getInvoiceCode(),
                                "totalAmount", savedInvoice.getTotalAmount()
                        )
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(),
                    actorId,
                    extractErrorCode(exception),
                    exception.getMessage(),
                    lockedSrId[0]
            );
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SaleReconciliationResponse getReconciliation(String requestCode) {
        SaleRequest sr = saleRequestRepository.findByRequestCode(ValidationRules.blankToNull(requestCode))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu bán hàng."));
        SaleRequestResponse srResp = buildSaleRequestResponse(sr);
        List<OperationStatusResponse> operations = operationRequestRepository
                .findBySaleRequest_IdOrderByCreatedAtDesc(sr.getId()).stream()
                .map(this::toOperationStatusResponse)
                .toList();

        Order order = orderRepository.findBySaleRequest_Id(sr.getId()).orElse(null);
        Invoice invoice = order != null ? invoiceRepository.findByOrder_Id(order.getId()).orElse(null) : null;
        InvoiceDetailResponse invoiceDetail = invoice != null ? invoiceQueryService.getDetail(invoice.getId()) : null;

        boolean hasActiveOrUnknownConfirmOp = operations.stream()
                .filter(op -> "SALE_CONFIRM".equals(op.operationType()))
                .anyMatch(op -> OperationRequestService.STATUS_PROCESSING.equals(op.status())
                        || OperationRequestService.STATUS_UNKNOWN.equals(op.status()));

        String commitState;
        String guidance;
        if (order != null && invoice != null) {
            commitState = "RECORDED";
            guidance = "Giao dịch đã được ghi nhận thành công. Dùng đơn hàng và hóa đơn cũ; chỉ hoàn tất bàn giao hàng hoặc trả tiền thừa còn thiếu.";
        } else if (hasActiveOrUnknownConfirmOp || srResp.hasUnknownPaymentEvent() || "DANG_XU_LY".equals(sr.getSaleStatus())) {
            commitState = "UNKNOWN_OR_PROCESSING";
            guidance = "Kết quả ghi nhận hoặc thanh toán đang xử lý / chưa xác định. Giữ hàng, báo Quản lý, không thu, hoàn hoặc lập yêu cầu mới.";
        } else {
            commitState = "NOT_RECORDED_IDLE";
            guidance = "Chắc chắn chưa ghi nhận đơn hàng và không còn thao tác đang xử lý. Kiểm tra lại điều kiện để thử xác nhận tiếp hoặc hoàn khoản đã nhận (nếu có) và hủy yêu cầu.";
        }

        return new SaleReconciliationResponse(sr.getRequestCode(), commitState, guidance, srResp, invoiceDetail, operations);
    }

    @Override
    public SaleRequestResponse recordHandoverAndChange(
            String requestCode,
            SaleHandoverChangeRequest request,
            Long actorId
    ) {
        String targetHandover = request.handoverStatus() == null || request.handoverStatus().isBlank()
                ? null : normalizeEnum(request.handoverStatus(), HANDOVER_STATUSES, "Trạng thái bàn giao hàng");
        String targetChange = request.changeStatus() == null || request.changeStatus().isBlank()
                ? null : normalizeEnum(request.changeStatus(), CHANGE_STATUSES, "Trạng thái trả tiền thừa");
        String note = ValidationRules.blankToNull(request.note());
        ValidationRules.rejectSensitiveCardData(note, "Ghi chú bàn giao/trả tiền thừa");

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("requestCode", requestCode);
        sanitizedReq.put("handoverStatus", targetHandover);
        sanitizedReq.put("changeStatus", targetChange);
        sanitizedReq.put("changeReturnedAmount", request.changeReturnedAmount());
        sanitizedReq.put("note", note);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "SALE_HANDOVER", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SaleRequestResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveSalesActor(actorId);
                SaleRequest sr = saleRequestRepository.findByRequestCodeForUpdate(requestCode)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu bán hàng."));
                if (!"HOAN_TAT".equals(sr.getSaleStatus())) {
                    throw new ConflictException("SALE_NOT_COMPLETED",
                            "Chỉ được cập nhật bàn giao hàng hoặc trả tiền thừa sau khi giao dịch bán hàng đã xác nhận hoàn tất.");
                }

                List<PaymentEvent> events = paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(sr.getId());
                PaymentSummary summary = summarizePayments(sr, events);

                if (targetHandover != null) {
                    sr.setHandoverStatus(targetHandover);
                }
                Instant now = VietnamTime.nowUtc();

                if (targetChange != null) {
                    if (summary.changeAmount.compareTo(BigDecimal.ZERO) == 0 && !"NOT_REQUIRED".equals(targetChange)) {
                        throw new BusinessRuleException("Giao dịch không phát sinh tiền thừa.");
                    }
                    if ("DONE".equals(targetChange)) {
                        BigDecimal expectedChange = summary.changeAmount;
                        if (request.changeReturnedAmount() != null
                                && request.changeReturnedAmount().compareTo(expectedChange) != 0) {
                            throw new BusinessRuleException("Số tiền thừa đã trả không khớp số tiền thừa cần trả ("
                                    + expectedChange + " đồng).");
                        }
                        boolean alreadyRecorded = events.stream()
                                .anyMatch(e -> "CHANGE_RETURN".equals(e.getEventType())
                                        && "CONFIRMED".equals(e.getVerificationStatus()));
                        if (!alreadyRecorded && expectedChange.compareTo(BigDecimal.ZERO) > 0) {
                            PaymentEvent changeEvent = new PaymentEvent();
                            changeEvent.setSaleRequest(sr);
                            changeEvent.setOperationRequest(
                                    operationRequestRepository.getReferenceById(acquire.operationRequestId()));
                            changeEvent.setEventType("CHANGE_RETURN");
                            changeEvent.setAmount(expectedChange);
                            changeEvent.setVerificationStatus("CONFIRMED");
                            changeEvent.setEvidenceNote(note != null ? note : "Xác nhận đã trả đủ tiền thừa cho khách.");
                            changeEvent.setRecordedBy(actor);
                            changeEvent.setVerifiedBy(actor);
                            changeEvent.setCreatedAt(now);
                            changeEvent.setVerifiedAt(now);
                            paymentEventRepository.save(changeEvent);
                        }
                    }
                    sr.setChangeStatus(targetChange);
                }

                sr.setRowVersion(sr.getRowVersion() + 1L);
                sr.setUpdatedAt(now);
                saleRequestRepository.save(sr);

                SaleRequestResponse response = buildSaleRequestResponse(sr);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), sr.getId(), null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "SALE_HANDOVER",
                        "SALE_REQUEST",
                        sr.getRequestCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of(
                                "handoverStatus", sr.getHandoverStatus(),
                                "changeStatus", sr.getChangeStatus()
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
    public SaleRequestResponse recordRefund(String requestCode, SaleRefundRecordRequest request, Long actorId) {
        String verificationStatus = normalizeEnum(
                request.verificationStatus(), VERIFICATION_STATUSES, "Trạng thái xác minh hoàn tiền");
        BigDecimal amount = request.amount() == null
                ? null : ValidationRules.validateVndAmount(request.amount(), "Số tiền hoàn trả");
        if ("CONFIRMED".equals(verificationStatus) && (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0)) {
            throw new BusinessRuleException("Số tiền hoàn trả đã xác nhận phải lớn hơn 0.");
        }
        String externalRef = ValidationRules.blankToNull(request.externalReference());
        String evidenceNote = ValidationRules.blankToNull(request.evidenceNote());
        ValidationRules.rejectSensitiveCardData(externalRef, "Mã tham chiếu hoàn tiền");
        ValidationRules.rejectSensitiveCardData(evidenceNote, "Ghi chú hoàn tiền");

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("requestCode", requestCode);
        sanitizedReq.put("amount", amount);
        sanitizedReq.put("verificationStatus", verificationStatus);
        sanitizedReq.put("externalReference", externalRef);
        sanitizedReq.put("evidenceNote", evidenceNote);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "SALE_REFUND", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SaleRequestResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User actor = requireActiveSalesActor(actorId);
                SaleRequest sr = saleRequestRepository.findByRequestCodeForUpdate(requestCode)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu bán hàng."));
                if ("HOAN_TAT".equals(sr.getSaleStatus())) {
                    throw new ConflictException("SALE_REQUEST_COMPLETED",
                            "Giao dịch đã hoàn tất không hỗ trợ hoàn tiền/trả hàng sau bán.");
                }
                ensureNoUnknownOrActiveConfirm(sr);

                List<PaymentEvent> events = paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(sr.getId());
                if (events.stream().anyMatch(e -> "REFUND".equals(e.getEventType())
                        && ("UNKNOWN".equals(e.getVerificationStatus()) || "PENDING".equals(e.getVerificationStatus())))) {
                    throw new ConflictException("REFUND_PENDING_OR_UNKNOWN",
                            "Đang có giao dịch hoàn tiền chưa hoàn tất xác minh. Không hoàn tiền lặp; vui lòng cập nhật sự kiện hoàn tiền cũ.");
                }

                PaymentSummary summary = summarizePayments(sr, events);
                if (amount != null && "CONFIRMED".equals(verificationStatus)) {
                    BigDecimal remainingRefundable = summary.verifiedReceived.subtract(summary.verifiedRefunded);
                    if (amount.compareTo(remainingRefundable) > 0) {
                        throw new BusinessRuleException("Số tiền hoàn vượt quá số tiền đã thu còn lại (" + remainingRefundable + " đồng).");
                    }
                }

                Instant now = VietnamTime.nowUtc();
                PaymentEvent refundEvent = new PaymentEvent();
                refundEvent.setSaleRequest(sr);
                refundEvent.setOperationRequest(operationRequestRepository.getReferenceById(acquire.operationRequestId()));
                refundEvent.setEventType("REFUND");
                refundEvent.setAmount(amount);
                refundEvent.setVerificationStatus(verificationStatus);
                refundEvent.setExternalReference(externalRef);
                refundEvent.setEvidenceNote(evidenceNote);
                refundEvent.setRecordedBy(actor);
                refundEvent.setCreatedAt(now);
                if (!"PENDING".equals(verificationStatus)) {
                    refundEvent.setVerifiedBy(actor);
                    refundEvent.setVerifiedAt(now);
                }
                paymentEventRepository.save(refundEvent);

                if ("CHOT".equals(sr.getSaleStatus())) {
                    sr.setSaleStatus("CHO_DOI_SOAT");
                }
                sr.setRowVersion(sr.getRowVersion() + 1L);
                sr.setUpdatedAt(now);
                saleRequestRepository.save(sr);

                SaleRequestResponse response = buildSaleRequestResponse(sr);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), sr.getId(), null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "SALE_REFUND",
                        "PAYMENT_EVENT",
                        sr.getRequestCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("verificationStatus", verificationStatus, "amount", amount == null ? BigDecimal.ZERO : amount)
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
    public SaleRequestResponse cancelSaleRequest(String requestCode, SaleCancelRequest request, Long actorId) {
        String note = ValidationRules.blankToNull(request == null ? null : request.note());
        ValidationRules.rejectSensitiveCardData(note, "Ghi chú hủy yêu cầu");

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("requestCode", requestCode);
        sanitizedReq.put("note", note);

        String rawOpId = request == null ? null : request.operationRequestId();
        var acquire = operationRequestService.acquire(
                rawOpId, "SALE_CANCEL", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), SaleRequestResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                requireActiveSalesActor(actorId);
                SaleRequest sr = saleRequestRepository.findByRequestCodeForUpdate(requestCode)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu bán hàng."));
                if ("HOAN_TAT".equals(sr.getSaleStatus())) {
                    throw new ConflictException("SALE_REQUEST_COMPLETED",
                            "Giao dịch đã hoàn tất lập hóa đơn, không thể hủy.");
                }
                if ("HUY".equals(sr.getSaleStatus())) {
                    SaleRequestResponse response = buildSaleRequestResponse(sr);
                    operationRequestService.markSucceededInCurrentTransaction(
                            acquire.operationRequestId(), sr.getId(), null, response);
                    return response;
                }
                ensureNoUnknownOrActiveConfirm(sr);

                List<PaymentEvent> events = paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(sr.getId());
                if (events.stream().anyMatch(e -> "UNKNOWN".equals(e.getVerificationStatus())
                        || "PENDING".equals(e.getVerificationStatus()))) {
                    throw new ConflictException("PAYMENT_UNRESOLVED",
                            "Còn sự kiện thanh toán chưa xác minh rõ. Không thể hủy yêu cầu trước khi giải quyết xong khoản thu/hoàn.");
                }
                PaymentSummary summary = summarizePayments(sr, events);
                if (summary.verifiedReceived.compareTo(summary.verifiedRefunded) > 0) {
                    throw new ConflictException("UNREFUNDED_PAYMENT_EXISTS",
                            "Vẫn còn khoản tiền đã thu chưa hoàn đủ cho khách ("
                                    + summary.verifiedReceived.subtract(summary.verifiedRefunded)
                                    + " đồng). Vui lòng hoàn tiền và xác minh trước khi hủy.");
                }

                sr.setSaleStatus("HUY");
                sr.setRowVersion(sr.getRowVersion() + 1L);
                sr.setUpdatedAt(VietnamTime.nowUtc());
                saleRequestRepository.save(sr);

                SaleRequestResponse response = buildSaleRequestResponse(sr);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), sr.getId(), null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "SALE_CANCEL",
                        "SALE_REQUEST",
                        sr.getRequestCode(),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("note", note == null ? "" : note)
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
    public InvoiceDetailResponse getOrderDetail(Long orderId) {
        Invoice invoice = invoiceRepository.findByOrder_Id(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn cho đơn hàng."));
        return invoiceQueryService.getDetail(invoice.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public OperationStatusResponse lookupOperation(String operationRequestId) {
        OperationRequest op = operationRequestRepository.findDetailById(ValidationRules.blankToNull(operationRequestId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy mã yêu cầu thao tác."));
        return toOperationStatusResponse(op);
    }

    private User requireActiveSalesActor(Long actorId) {
        User user = userRepository.findById(actorId)
                .orElseThrow(() -> new AccountAccessDeniedException("Tài khoản thực hiện không tồn tại."));
        if (!STATUS_ACTIVE.equals(user.getStatus()) || !"SALES".equals(user.getRole())) {
            throw new AccountAccessDeniedException("Tài khoản không còn quyền Nhân viên bán hàng hoạt động.");
        }
        return user;
    }

    private void ensureNoUnknownOrActiveConfirm(SaleRequest sr) {
        if ("DANG_XU_LY".equals(sr.getSaleStatus())) {
            throw new ConflictException("SALE_REQUEST_PROCESSING",
                    "Giao dịch đang xử lý, không thể thay đổi trạng thái lúc này.");
        }
        boolean activeOp = operationRequestRepository.findBySaleRequest_IdOrderByCreatedAtDesc(sr.getId()).stream()
                .filter(op -> "SALE_CONFIRM".equals(op.getOperationType()))
                .anyMatch(op -> OperationRequestService.STATUS_PROCESSING.equals(op.getStatus())
                        || OperationRequestService.STATUS_UNKNOWN.equals(op.getStatus()));
        if (activeOp) {
            throw new ConflictException("OPERATION_IN_PROGRESS",
                    "Yêu cầu xác nhận bán hàng đang xử lý hoặc chưa rõ kết quả. Vui lòng giữ hàng và báo Quản lý.");
        }
    }

    private SaleRequestResponse buildSaleRequestResponse(SaleRequest sr) {
        List<SaleRequestItem> items = saleRequestItemRepository.findBySaleRequest_IdOrderByProduct_IdAsc(sr.getId());
        List<PaymentEvent> events = paymentEventRepository.findBySaleRequest_IdOrderByCreatedAtAscIdAsc(sr.getId());
        PaymentSummary summary = summarizePayments(sr, events);
        Order order = orderRepository.findBySaleRequest_Id(sr.getId()).orElse(null);
        Invoice invoice = order != null ? invoiceRepository.findByOrder_Id(order.getId()).orElse(null) : null;

        Customer customer = sr.getCustomer();
        List<SaleRequestItemResponse> itemDtos = items.stream()
                .map(i -> new SaleRequestItemResponse(
                        i.getId(),
                        i.getProduct().getId(),
                        i.getProductCode(),
                        i.getProductName(),
                        i.getUnit(),
                        i.getQuantity(),
                        i.getUnitPrice(),
                        i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity()))
                ))
                .toList();
        List<PaymentEventResponse> eventDtos = events.stream()
                .map(e -> new PaymentEventResponse(
                        e.getId(),
                        e.getEventType(),
                        e.getAmount(),
                        e.getVerificationStatus(),
                        e.getExternalReference(),
                        e.getEvidenceNote(),
                        e.getRecordedBy().getId(),
                        e.getRecordedBy().getFullName(),
                        e.getVerifiedBy() != null ? e.getVerifiedBy().getId() : null,
                        e.getVerifiedBy() != null ? e.getVerifiedBy().getFullName() : null,
                        e.getCreatedAt(),
                        e.getVerifiedAt()
                ))
                .toList();

        return new SaleRequestResponse(
                sr.getId(),
                sr.getRequestCode(),
                customer != null ? customer.getId() : null,
                customer != null ? customer.getFullName() : "Khách mua lẻ",
                customer != null ? customer.getPhone() : null,
                sr.getPaymentMethod(),
                sr.getTotalAmount(),
                sr.getSaleStatus(),
                sr.getHandoverStatus(),
                sr.getChangeStatus(),
                sr.getCreatedBy().getId(),
                sr.getCreatedBy().getFullName(),
                sr.getRowVersion(),
                sr.getClosedAt(),
                sr.getUpdatedAt(),
                itemDtos,
                eventDtos,
                summary.verifiedReceived,
                summary.verifiedRefunded,
                summary.changeAmount,
                summary.paymentReady,
                summary.hasUnknownEvent,
                order != null ? order.getId() : null,
                order != null ? order.getOrderCode() : null,
                invoice != null ? invoice.getId() : null,
                invoice != null ? invoice.getInvoiceCode() : null
        );
    }

    private PaymentSummary summarizePayments(SaleRequest sr, List<PaymentEvent> events) {
        BigDecimal verifiedReceived = BigDecimal.ZERO;
        BigDecimal verifiedRefunded = BigDecimal.ZERO;
        boolean hasConfirmedReceive = false;
        boolean hasUnknownOrPending = false;

        for (PaymentEvent e : events) {
            String vs = e.getVerificationStatus();
            if ("UNKNOWN".equals(vs) || "PENDING".equals(vs)) {
                if ("RECEIVE".equals(e.getEventType()) || "REFUND".equals(e.getEventType())) {
                    hasUnknownOrPending = true;
                }
            }
            if ("CONFIRMED".equals(vs)) {
                BigDecimal amt = e.getAmount() == null ? BigDecimal.ZERO : e.getAmount();
                if ("RECEIVE".equals(e.getEventType())) {
                    verifiedReceived = verifiedReceived.add(amt);
                    hasConfirmedReceive = true;
                } else if ("REFUND".equals(e.getEventType())) {
                    verifiedRefunded = verifiedRefunded.add(amt);
                }
            }
        }

        BigDecimal total = sr.getTotalAmount();
        boolean methodAmountOk;
        if ("CASH".equals(sr.getPaymentMethod())) {
            methodAmountOk = verifiedReceived.compareTo(total) >= 0;
        } else {
            methodAmountOk = verifiedReceived.compareTo(total) == 0;
        }
        boolean paymentReady = hasConfirmedReceive
                && !hasUnknownOrPending
                && verifiedRefunded.compareTo(BigDecimal.ZERO) == 0
                && methodAmountOk;

        BigDecimal changeAmount = "CASH".equals(sr.getPaymentMethod()) && verifiedReceived.compareTo(total) > 0
                ? verifiedReceived.subtract(total)
                : BigDecimal.ZERO;

        return new PaymentSummary(verifiedReceived, verifiedRefunded, changeAmount, paymentReady, hasUnknownOrPending);
    }

    private Map<Long, MergedCartLine> mergeCartItems(List<SaleRequestItemInput> items) {
        Map<Long, MergedCartLine> merged = new TreeMap<>();
        for (SaleRequestItemInput input : items) {
            Long productId = input.productId();
            int qty = input.quantity();
            MergedCartLine existing = merged.get(productId);
            if (existing == null) {
                merged.put(productId, new MergedCartLine(productId, qty, input.expectedUnitPrice()));
            } else {
                BigDecimal mergedExpected = existing.expectedUnitPrice != null
                        ? existing.expectedUnitPrice : input.expectedUnitPrice();
                if (existing.expectedUnitPrice != null && input.expectedUnitPrice() != null
                        && existing.expectedUnitPrice.compareTo(input.expectedUnitPrice()) != 0) {
                    throw new BusinessRuleException("Dòng sản phẩm trùng có đơn giá tham chiếu không đồng nhất.");
                }
                long sum = (long) existing.quantity + qty;
                if (sum > Integer.MAX_VALUE) {
                    throw new BusinessRuleException("Số lượng sản phẩm vượt quá giới hạn.");
                }
                merged.put(productId, new MergedCartLine(productId, (int) sum, mergedExpected));
            }
        }
        return merged;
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

    private OperationStatusResponse toOperationStatusResponse(OperationRequest op) {
        return new OperationStatusResponse(
                op.getId(),
                op.getOperationType(),
                op.getStatus(),
                op.getErrorCode(),
                op.getActor().getFullName(),
                op.getCreatedAt(),
                op.getUpdatedAt(),
                op.getCompletedAt(),
                op.getResultPayload()
        );
    }

    private String normalizeOptionalSaleStatus(String raw) {
        String cleaned = ValidationRules.blankToNull(raw);
        if (cleaned == null) {
            return null;
        }
        return normalizeEnum(cleaned, SALE_STATUSES, "Trạng thái yêu cầu bán hàng");
    }

    private String normalizeEnum(String raw, Set<String> allowed, String label) {
        String cleaned = ValidationRules.blankToNull(raw);
        if (cleaned == null) {
            throw new BusinessRuleException(label + " không được để trống.");
        }
        String upper = cleaned.toUpperCase(Locale.ROOT);
        if (!allowed.contains(upper)) {
            throw new BusinessRuleException(label + " không hợp lệ: " + raw);
        }
        return upper;
    }

    private String generateUniqueOrderCode() {
        String datePart = VietnamTime.todayVn().format(CODE_DATE_FMT);
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = "ORD-" + datePart + "-" + randomSuffix();
            if (!orderRepository.existsByOrderCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return "ORD-" + datePart + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private String generateUniqueInvoiceCode() {
        String datePart = VietnamTime.todayVn().format(CODE_DATE_FMT);
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = "INV-" + datePart + "-" + randomSuffix();
            if (!invoiceRepository.existsByInvoiceCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return "INV-" + datePart + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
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

    private record MergedCartLine(Long productId, int quantity, BigDecimal expectedUnitPrice) {
    }

    private record PaymentSummary(
            BigDecimal verifiedReceived,
            BigDecimal verifiedRefunded,
            BigDecimal changeAmount,
            boolean paymentReady,
            boolean hasUnknownEvent
    ) {
    }
}
