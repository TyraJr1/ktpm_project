package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.dto.request.StockAdjustmentRequest;
import com.ktpm.salesmanagement.dto.request.StockAuditCheckRequest;
import com.ktpm.salesmanagement.dto.request.StockOutboundRequest;
import com.ktpm.salesmanagement.dto.response.CategoryResponse;
import com.ktpm.salesmanagement.dto.response.OperationLookupResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.ProductResponse;
import com.ktpm.salesmanagement.dto.response.StockAdjustmentResponse;
import com.ktpm.salesmanagement.dto.response.StockAuditCheckResponse;
import com.ktpm.salesmanagement.dto.response.StockCheckpointResponse;
import com.ktpm.salesmanagement.dto.response.StockMovementResponse;
import com.ktpm.salesmanagement.dto.response.SupplierResponse;
import com.ktpm.salesmanagement.dto.response.WarehouseDashboardResponse;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.service.WarehouseService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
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
@RequestMapping("/api/warehouse")
public class WarehouseInventoryController {

    private final WarehouseService warehouseService;

    public WarehouseInventoryController(WarehouseService warehouseService) {
        this.warehouseService = warehouseService;
    }

    @GetMapping("/dashboard")
    public WarehouseDashboardResponse getDashboard() {
        return warehouseService.getDashboard();
    }

    @GetMapping("/products")
    public PageResponse<ProductResponse> listProducts(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String alertLevel,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return warehouseService.listProducts(query, categoryId, status, alertLevel, PageRequest.of(page, size));
    }

    @GetMapping("/categories")
    public List<CategoryResponse> listCategories() {
        return warehouseService.listCategories();
    }

    @GetMapping("/suppliers")
    public PageResponse<SupplierResponse> listSuppliers(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return warehouseService.listSuppliers(query, status, PageRequest.of(page, size));
    }

    @PostMapping("/outbound")
    @ResponseStatus(HttpStatus.CREATED)
    public StockMovementResponse createOutbound(
            @Valid @RequestBody StockOutboundRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        StockOutboundRequest resolved = (request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()
                ? new StockOutboundRequest(request.productId(), request.quantity(), request.reason(), headerOpId.trim())
                : request;
        return warehouseService.createOutboundTransaction(resolved, principal.getUserId());
    }

    @GetMapping({"/audit/checkpoint/{productId}", "/products/{productId}/checkpoint"})
    public StockCheckpointResponse getAuditCheckpoint(@PathVariable Long productId) {
        return warehouseService.getAuditCheckpoint(productId);
    }

    @PostMapping({"/audit/check", "/adjustments/check"})
    public StockAuditCheckResponse checkAudit(@Valid @RequestBody StockAuditCheckRequest request) {
        return warehouseService.checkAudit(request);
    }

    @PostMapping("/adjustments")
    public StockAdjustmentResponse confirmAdjustment(
            @Valid @RequestBody StockAdjustmentRequest request,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        StockAdjustmentRequest resolved = (request.operationRequestId() == null || request.operationRequestId().isBlank())
                && headerOpId != null && !headerOpId.isBlank()
                ? new StockAdjustmentRequest(
                        request.productId(),
                        request.expectedStockVersion(),
                        request.expectedStockQuantity(),
                        request.actualQuantity(),
                        request.reason(),
                        headerOpId.trim())
                : request;
        return warehouseService.confirmAdjustment(resolved, principal.getUserId());
    }

    @GetMapping({"/movements", "/transactions"})
    public PageResponse<StockMovementResponse> listMovements(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String movementType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return warehouseService.listMovements(
                query, productId, movementType, fromDate, toDate, PageRequest.of(page, size));
    }

    @GetMapping("/operations")
    public PageResponse<OperationLookupResponse> listOperations(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return warehouseService.listOperations(PageRequest.of(page, size));
    }

    @GetMapping("/operations/{operationRequestId}")
    public OperationLookupResponse lookupOperation(@PathVariable String operationRequestId) {
        return warehouseService.lookupOperation(operationRequestId);
    }
}
