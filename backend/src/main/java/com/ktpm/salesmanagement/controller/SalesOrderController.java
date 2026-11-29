package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.dto.request.PaymentEventCreateRequest;
import com.ktpm.salesmanagement.dto.request.PaymentEventUpdateRequest;
import com.ktpm.salesmanagement.dto.request.SaleCancelRequest;
import com.ktpm.salesmanagement.dto.request.SaleHandoverChangeRequest;
import com.ktpm.salesmanagement.dto.request.SaleRefundRecordRequest;
import com.ktpm.salesmanagement.dto.request.SaleRequestConfirmRequest;
import com.ktpm.salesmanagement.dto.request.SaleRequestLockRequest;
import com.ktpm.salesmanagement.dto.response.InvoiceDetailResponse;
import com.ktpm.salesmanagement.dto.response.OperationStatusResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.SaleConfirmResponse;
import com.ktpm.salesmanagement.dto.response.SaleReconciliationResponse;
import com.ktpm.salesmanagement.dto.response.SaleRequestResponse;
import com.ktpm.salesmanagement.dto.response.SalesDashboardResponse;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.service.SalesOrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/sales")
public class SalesOrderController {

    private final SalesOrderService salesOrderService;

    public SalesOrderController(SalesOrderService salesOrderService) {
        this.salesOrderService = salesOrderService;
    }

    @GetMapping("/dashboard")
    public SalesDashboardResponse getDashboard() {
        return salesOrderService.getDashboard();
    }

    @GetMapping("/sale-requests")
    public PageResponse<SaleRequestResponse> searchSaleRequests(
            @RequestParam(required = false) String requestCode,
            @RequestParam(required = false) String invoiceCode,
            @RequestParam(required = false) String saleStatus,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return salesOrderService.searchSaleRequests(
                requestCode, invoiceCode, saleStatus, fromDate, toDate, PageRequest.of(page, size));
    }

    @PostMapping("/sale-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleRequestResponse lockSaleRequest(
            @Valid @RequestBody SaleRequestLockRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        SaleRequestLockRequest resolved = (request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()
                ? new SaleRequestLockRequest(headerOpId.trim(), request.customerId(), request.paymentMethod(), request.items())
                : request;
        return salesOrderService.lockSaleRequest(resolved, principal.getUserId());
    }

    @GetMapping("/sale-requests/{requestCode}")
    public SaleRequestResponse getSaleRequest(@PathVariable String requestCode) {
        return salesOrderService.getSaleRequest(requestCode);
    }

    @PostMapping("/sale-requests/{requestCode}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleRequestResponse recordPaymentEvent(
            @PathVariable String requestCode,
            @Valid @RequestBody PaymentEventCreateRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        PaymentEventCreateRequest resolved = (request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()
                ? new PaymentEventCreateRequest(headerOpId.trim(), request.eventType(), request.amount(),
                        request.verificationStatus(), request.externalReference(), request.evidenceNote())
                : request;
        return salesOrderService.recordPaymentEvent(requestCode, resolved, principal.getUserId());
    }

    @PatchMapping("/sale-requests/{requestCode}/payments/{eventId}")
    public SaleRequestResponse updatePaymentEvent(
            @PathVariable String requestCode,
            @PathVariable Long eventId,
            @Valid @RequestBody PaymentEventUpdateRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        PaymentEventUpdateRequest resolved = (request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()
                ? new PaymentEventUpdateRequest(headerOpId.trim(), request.amount(),
                        request.verificationStatus(), request.externalReference(), request.evidenceNote())
                : request;
        return salesOrderService.updatePaymentEvent(requestCode, eventId, resolved, principal.getUserId());
    }

    @PostMapping("/sale-requests/{requestCode}/confirm")
    public SaleConfirmResponse confirmSaleRequest(
            @PathVariable String requestCode,
            @RequestBody(required = false) SaleRequestConfirmRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        String opId = request != null && request.operationRequestId() != null && !request.operationRequestId().isBlank()
                ? request.operationRequestId().trim()
                : (headerOpId != null && !headerOpId.isBlank() ? headerOpId.trim() : null);
        return salesOrderService.confirmSaleRequest(
                requestCode, new SaleRequestConfirmRequest(opId), principal.getUserId());
    }

    @GetMapping("/sale-requests/{requestCode}/reconciliation")
    public SaleReconciliationResponse getReconciliation(@PathVariable String requestCode) {
        return salesOrderService.getReconciliation(requestCode);
    }

    @PostMapping("/sale-requests/{requestCode}/handover")
    public SaleRequestResponse recordHandoverAndChange(
            @PathVariable String requestCode,
            @Valid @RequestBody SaleHandoverChangeRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        SaleHandoverChangeRequest resolved = (request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()
                ? new SaleHandoverChangeRequest(headerOpId.trim(), request.handoverStatus(),
                        request.changeStatus(), request.changeReturnedAmount(), request.note())
                : request;
        return salesOrderService.recordHandoverAndChange(requestCode, resolved, principal.getUserId());
    }

    @PostMapping("/sale-requests/{requestCode}/refunds")
    public SaleRequestResponse recordRefund(
            @PathVariable String requestCode,
            @Valid @RequestBody SaleRefundRecordRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        SaleRefundRecordRequest resolved = (request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()
                ? new SaleRefundRecordRequest(headerOpId.trim(), request.amount(),
                        request.verificationStatus(), request.externalReference(), request.evidenceNote())
                : request;
        return salesOrderService.recordRefund(requestCode, resolved, principal.getUserId());
    }

    @PostMapping("/sale-requests/{requestCode}/cancel")
    public SaleRequestResponse cancelSaleRequest(
            @PathVariable String requestCode,
            @RequestBody(required = false) SaleCancelRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        String opId = request != null && request.operationRequestId() != null && !request.operationRequestId().isBlank()
                ? request.operationRequestId().trim()
                : (headerOpId != null && !headerOpId.isBlank() ? headerOpId.trim() : null);
        String note = request != null ? request.note() : null;
        return salesOrderService.cancelSaleRequest(
                requestCode, new SaleCancelRequest(opId, note), principal.getUserId());
    }

    @GetMapping("/orders/{id}")
    public InvoiceDetailResponse getOrderDetail(@PathVariable Long id) {
        return salesOrderService.getOrderDetail(id);
    }

    @GetMapping("/operations/{operationRequestId}")
    public OperationStatusResponse lookupOperation(@PathVariable String operationRequestId) {
        return salesOrderService.lookupOperation(operationRequestId);
    }
}
