package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.ValidationRules;
import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.response.InvoiceDetailResponse;
import com.ktpm.salesmanagement.dto.response.InvoiceLineResponse;
import com.ktpm.salesmanagement.dto.response.InvoiceSummaryResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.entity.Customer;
import com.ktpm.salesmanagement.entity.Invoice;
import com.ktpm.salesmanagement.entity.Order;
import com.ktpm.salesmanagement.entity.OrderItem;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.service.InvoiceQueryService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceQueryServiceImpl implements InvoiceQueryService {

    private final InvoiceRepository invoiceRepository;
    private final OrderItemRepository orderItemRepository;

    public InvoiceQueryServiceImpl(InvoiceRepository invoiceRepository, OrderItemRepository orderItemRepository) {
        this.invoiceRepository = invoiceRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InvoiceSummaryResponse> search(
            String invoiceCode,
            String orderCode,
            String query,
            Long customerId,
            String paymentMethod,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        VietnamTime.validateDateRange(fromDate, toDate);
        Instant from = VietnamTime.startOfDayUtc(fromDate);
        Instant toExclusive = VietnamTime.endExclusiveOfDayUtc(toDate);
        String normalizedMethod = paymentMethod == null || paymentMethod.isBlank()
                ? null : ValidationRules.normalizePaymentMethod(paymentMethod);

        return PageResponse.from(
                invoiceRepository.search(
                        ValidationRules.blankToNull(invoiceCode),
                        ValidationRules.blankToNull(orderCode),
                        ValidationRules.blankToNull(query),
                        customerId,
                        normalizedMethod,
                        from,
                        toExclusive,
                        pageable
                ).map(this::toSummary)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceDetailResponse getDetail(Long id) {
        Invoice invoice = invoiceRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn."));
        Order order = invoice.getOrder();
        List<InvoiceLineResponse> lines = orderItemRepository.findByOrder_IdOrderByIdAsc(order.getId()).stream()
                .map(this::toLine)
                .toList();
        Customer customer = order.getCustomer();
        return new InvoiceDetailResponse(
                invoice.getId(),
                invoice.getInvoiceCode(),
                invoice.getIssuedAt(),
                order.getId(),
                order.getOrderCode(),
                order.getCreatedAt(),
                customer != null ? customer.getId() : null,
                customer != null ? customer.getFullName() : "Khách mua lẻ",
                customer != null ? customer.getPhone() : null,
                order.getSeller().getFullName(),
                invoice.getTotalAmount(),
                invoice.getPaymentMethod(),
                invoice.getStatus(),
                lines
        );
    }

    private InvoiceSummaryResponse toSummary(Invoice invoice) {
        Order order = invoice.getOrder();
        Customer customer = order.getCustomer();
        return new InvoiceSummaryResponse(
                invoice.getId(),
                invoice.getInvoiceCode(),
                invoice.getIssuedAt(),
                order.getOrderCode(),
                customer != null ? customer.getId() : null,
                customer != null ? customer.getFullName() : "Khách mua lẻ",
                invoice.getTotalAmount(),
                invoice.getPaymentMethod(),
                invoice.getStatus()
        );
    }

    private InvoiceLineResponse toLine(OrderItem item) {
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
}
