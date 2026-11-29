package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.dto.request.ProductRequest;
import com.ktpm.salesmanagement.dto.request.StatusRequest;
import com.ktpm.salesmanagement.dto.response.ImageUploadResponse;
import com.ktpm.salesmanagement.dto.response.MessageResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.ProductResponse;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.service.AdminCatalogService;
import com.ktpm.salesmanagement.service.ProductImageStorageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.springframework.web.multipart.MultipartFile;

@Validated
@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {

    private final AdminCatalogService service;
    private final ProductImageStorageService imageStorageService;

    public AdminProductController(AdminCatalogService service, ProductImageStorageService imageStorageService) {
        this.service = service;
        this.imageStorageService = imageStorageService;
    }

    @GetMapping
    public PageResponse<ProductResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.listProducts(query, categoryId, status, PageRequest.of(page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(
            @Valid @RequestBody ProductRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.createProduct(request, principal.getUserId());
    }

    @PutMapping("/{id}")
    public ProductResponse update(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateProduct(id, request, principal.getUserId());
    }

    @PatchMapping("/{id}/status")
    public ProductResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateProductStatus(id, request, principal.getUserId());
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
        return service.deleteProduct(id, rowVersion, opId, principal.getUserId());
    }

    @PostMapping(value = "/upload-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImageUploadResponse uploadImage(@RequestParam("file") MultipartFile file) {
        return imageStorageService.storeProductImage(file);
    }
}
