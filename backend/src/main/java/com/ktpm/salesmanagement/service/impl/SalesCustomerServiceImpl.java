package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.common.ValidationRules;
import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.request.CustomerCreateRequest;
import com.ktpm.salesmanagement.dto.request.CustomerUpdateRequest;
import com.ktpm.salesmanagement.dto.response.CustomerPurchaseHistoryItemResponse;
import com.ktpm.salesmanagement.dto.response.CustomerResponse;
import com.ktpm.salesmanagement.dto.response.InvoiceLineResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.entity.Customer;
import com.ktpm.salesmanagement.entity.Invoice;
import com.ktpm.salesmanagement.entity.Order;
import com.ktpm.salesmanagement.entity.OrderItem;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.exception.DuplicateResourceException;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
import com.ktpm.salesmanagement.repository.CustomerRepository;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.repository.OrderRepository;
import com.ktpm.salesmanagement.service.SalesCustomerService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SalesCustomerServiceImpl implements SalesCustomerService {

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final InvoiceRepository invoiceRepository;
    private final OperationRequestService operationRequestService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    public SalesCustomerServiceImpl(
            CustomerRepository customerRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            InvoiceRepository invoiceRepository,
            OperationRequestService operationRequestService,
            AuditLogService auditLogService,
            PlatformTransactionManager transactionManager
    ) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.invoiceRepository = invoiceRepository;
        this.operationRequestService = operationRequestService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> listCustomers(String query, Pageable pageable) {
        return PageResponse.from(
                customerRepository.search(ValidationRules.blankToNull(query), pageable)
                        .map(this::toResponse)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ khách hàng."));
        return toResponse(customer);
    }

    @Override
    public CustomerResponse createCustomer(CustomerCreateRequest request, Long actorId) {
        String fullName = ValidationRules.validateFullName(request.fullName());
        String phone = ValidationRules.validateOptionalPhone(request.phone());
        String normalizedPhone = ValidationRules.normalizePhone(phone);
        String email = ValidationRules.validateOptionalEmail(request.email());

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("fullName", fullName);
        sanitizedReq.put("phone", phone);
        sanitizedReq.put("normalizedPhone", normalizedPhone);
        sanitizedReq.put("email", email);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "CUSTOMER_CREATE", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), CustomerResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                if (normalizedPhone != null && customerRepository.existsByNormalizedPhone(normalizedPhone)) {
                    throw new DuplicateResourceException(
                            "Số điện thoại đã thuộc về một hồ sơ khách hàng khác. Vui lòng tra cứu và chọn đúng hồ sơ.");
                }
                Instant now = VietnamTime.nowUtc();
                Customer customer = new Customer();
                customer.setFullName(fullName);
                customer.setPhone(phone);
                customer.setNormalizedPhone(normalizedPhone);
                customer.setEmail(email);
                customer.setRowVersion(0L);
                customer.setCreatedAt(now);
                customer.setUpdatedAt(now);

                Customer saved = customerRepository.save(customer);
                CustomerResponse response = toResponse(saved);

                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "CUSTOMER_CREATE",
                        "CUSTOMER",
                        String.valueOf(saved.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("fullName", saved.getFullName(), "hasPhone", normalizedPhone != null)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "CUSTOMER_CREATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public CustomerResponse updateCustomer(Long id, CustomerUpdateRequest request, Long actorId) {
        String fullName = ValidationRules.validateFullName(request.fullName());
        String phone = ValidationRules.validateOptionalPhone(request.phone());
        String normalizedPhone = ValidationRules.normalizePhone(phone);
        String email = ValidationRules.validateOptionalEmail(request.email());

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("id", id);
        sanitizedReq.put("fullName", fullName);
        sanitizedReq.put("phone", phone);
        sanitizedReq.put("normalizedPhone", normalizedPhone);
        sanitizedReq.put("email", email);
        sanitizedReq.put("rowVersion", request.rowVersion());

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "CUSTOMER_UPDATE", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), CustomerResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                Customer customer = customerRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ khách hàng."));
                if (!Objects.equals(customer.getRowVersion(), request.rowVersion())) {
                    throw new ConflictException("ROW_VERSION_MISMATCH",
                            "Hồ sơ khách hàng đã được cập nhật bởi phiên khác. Vui lòng tải lại dữ liệu mới nhất.");
                }
                if (normalizedPhone != null && customerRepository.existsByNormalizedPhoneAndIdNot(normalizedPhone, id)) {
                    throw new DuplicateResourceException(
                            "Số điện thoại đã thuộc về một hồ sơ khách hàng khác.");
                }

                boolean unchanged = Objects.equals(customer.getFullName(), fullName)
                        && Objects.equals(customer.getPhone(), phone)
                        && Objects.equals(customer.getNormalizedPhone(), normalizedPhone)
                        && Objects.equals(customer.getEmail(), email);
                if (!unchanged) {
                    customer.setFullName(fullName);
                    customer.setPhone(phone);
                    customer.setNormalizedPhone(normalizedPhone);
                    customer.setEmail(email);
                    customer.setRowVersion(customer.getRowVersion() + 1L);
                    customer.setUpdatedAt(VietnamTime.nowUtc());
                    customer = customerRepository.save(customer);
                }

                CustomerResponse response = toResponse(customer);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "CUSTOMER_UPDATE",
                        "CUSTOMER",
                        String.valueOf(customer.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("unchanged", unchanged)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "CUSTOMER_UPDATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerPurchaseHistoryItemResponse> getPurchaseHistory(Long customerId, Pageable pageable) {
        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Không tìm thấy hồ sơ khách hàng.");
        }
        Page<Order> ordersPage = orderRepository.findByCustomer_IdOrderByCreatedAtDescIdDesc(customerId, pageable);
        return PageResponse.from(ordersPage.map(order -> {
            Invoice invoice = invoiceRepository.findByOrder_Id(order.getId()).orElse(null);
            List<InvoiceLineResponse> items = orderItemRepository.findByOrder_IdOrderByIdAsc(order.getId()).stream()
                    .map(this::toLineResponse)
                    .toList();
            return new CustomerPurchaseHistoryItemResponse(
                    order.getId(),
                    order.getOrderCode(),
                    invoice != null ? invoice.getId() : null,
                    invoice != null ? invoice.getInvoiceCode() : null,
                    order.getCreatedAt(),
                    invoice != null ? invoice.getPaymentMethod() : order.getSaleRequest().getPaymentMethod(),
                    order.getTotalAmount(),
                    invoice != null ? invoice.getStatus() : "COMPLETED",
                    order.getSeller().getFullName(),
                    items
            );
        }));
    }

    private InvoiceLineResponse toLineResponse(OrderItem item) {
        BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new InvoiceLineResponse(
                item.getProduct().getId(),
                item.getProductCode(),
                item.getProductName(),
                item.getUnit(),
                item.getProduct().getImagePath(),
                item.getQuantity(),
                item.getUnitPrice(),
                lineTotal
        );
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getFullName(),
                customer.getPhone(),
                customer.getEmail(),
                customer.getRowVersion(),
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }
}
