package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.dto.request.CategoryRequest;
import com.ktpm.salesmanagement.dto.request.StatusRequest;
import com.ktpm.salesmanagement.dto.response.CategoryResponse;
import com.ktpm.salesmanagement.dto.response.MessageResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.service.AdminCatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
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
@RequestMapping("/api/admin/categories")
public class AdminCategoryController {

    private final AdminCatalogService service;

    public AdminCategoryController(AdminCatalogService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<CategoryResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.listCategories(query, status, PageRequest.of(page, size));
    }

    @GetMapping("/active")
    public List<CategoryResponse> listActive() {
        return service.listActiveCategories();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(
            @Valid @RequestBody CategoryRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.createCategory(request, principal.getUserId());
    }

    @PutMapping("/{id}")
    public CategoryResponse update(
            @PathVariable Long id,
            @Valid @RequestBody CategoryRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateCategory(id, request, principal.getUserId());
    }

    @PatchMapping("/{id}/status")
    public CategoryResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateCategoryStatus(id, request, principal.getUserId());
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
        return service.deleteCategory(id, rowVersion, opId, principal.getUserId());
    }
}
