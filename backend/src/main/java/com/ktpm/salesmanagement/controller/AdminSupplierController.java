package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.dto.request.StatusRequest;
import com.ktpm.salesmanagement.dto.request.SupplierRequest;
import com.ktpm.salesmanagement.dto.response.MessageResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.SupplierResponse;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.service.AdminCatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
@RequestMapping("/api/admin/suppliers")
public class AdminSupplierController {

    private final AdminCatalogService service;

    public AdminSupplierController(AdminCatalogService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<SupplierResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.listSuppliers(query, status, PageRequest.of(page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierResponse create(
            @Valid @RequestBody SupplierRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.createSupplier(request, principal.getUserId());
    }

    @PutMapping("/{id}")
    public SupplierResponse update(
            @PathVariable Long id,
            @Valid @RequestBody SupplierRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateSupplier(id, request, principal.getUserId());
    }

    @PatchMapping("/{id}/status")
    public SupplierResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateSupplierStatus(id, request, principal.getUserId());
    }

    @DeleteMapping("/{id}")
    public MessageResponse delete(
            @PathVariable Long id,
            @RequestParam(required = false) Long rowVersion,
            @RequestParam(required = false) String operationRequestId,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        String opId = operationRequestId != null ? operationRequestId : headerOpId;
        return service.deleteSupplier(id, rowVersion, opId, principal.getUserId());
    }
}
