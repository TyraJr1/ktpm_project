package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.dto.request.CustomerCreateRequest;
import com.ktpm.salesmanagement.dto.request.CustomerUpdateRequest;
import com.ktpm.salesmanagement.dto.response.CustomerPurchaseHistoryItemResponse;
import com.ktpm.salesmanagement.dto.response.CustomerResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.service.SalesCustomerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/sales/customers")
public class SalesCustomerController {

    private final SalesCustomerService salesCustomerService;

    public SalesCustomerController(SalesCustomerService salesCustomerService) {
        this.salesCustomerService = salesCustomerService;
    }

    @GetMapping
    public PageResponse<CustomerResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return salesCustomerService.listCustomers(query, PageRequest.of(page, size));
    }

    @GetMapping("/{id}")
    public CustomerResponse get(@PathVariable Long id) {
        return salesCustomerService.getCustomer(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponse create(
            @Valid @RequestBody CustomerCreateRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        CustomerCreateRequest resolved = resolveCreateOpId(request, headerOpId);
        return salesCustomerService.createCustomer(resolved, principal.getUserId());
    }

    @PutMapping("/{id}")
    public CustomerResponse update(
            @PathVariable Long id,
            @Valid @RequestBody CustomerUpdateRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        CustomerUpdateRequest resolved = resolveUpdateOpId(request, headerOpId);
        return salesCustomerService.updateCustomer(id, resolved, principal.getUserId());
    }

    @GetMapping("/{id}/purchase-history")
    public PageResponse<CustomerPurchaseHistoryItemResponse> getPurchaseHistory(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return salesCustomerService.getPurchaseHistory(id, PageRequest.of(page, size));
    }

    private CustomerCreateRequest resolveCreateOpId(CustomerCreateRequest request, String headerOpId) {
        if ((request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()) {
            return new CustomerCreateRequest(request.fullName(), request.phone(), request.email(), headerOpId.trim());
        }
        return request;
    }

    private CustomerUpdateRequest resolveUpdateOpId(CustomerUpdateRequest request, String headerOpId) {
        if ((request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()) {
            return new CustomerUpdateRequest(
                    request.fullName(), request.phone(), request.email(), request.rowVersion(), headerOpId.trim());
        }
        return request;
    }
}
