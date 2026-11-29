package com.ktpm.salesmanagement.service;

import com.ktpm.salesmanagement.dto.request.PurchaseReceiptConfirmRequest;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptCreateRequest;
import com.ktpm.salesmanagement.dto.request.PurchaseReceiptUpdateRequest;
import com.ktpm.salesmanagement.dto.request.StockAdjustmentRequest;
import com.ktpm.salesmanagement.dto.request.StockAuditCheckRequest;
import com.ktpm.salesmanagement.dto.request.StockOutboundRequest;
import com.ktpm.salesmanagement.dto.response.CategoryResponse;
import com.ktpm.salesmanagement.dto.response.OperationLookupResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.ProductResponse;
import com.ktpm.salesmanagement.dto.response.PurchaseReceiptDetailResponse;
import com.ktpm.salesmanagement.dto.response.PurchaseReceiptSummaryResponse;
import com.ktpm.salesmanagement.dto.response.StockAdjustmentResponse;
import com.ktpm.salesmanagement.dto.response.StockAuditCheckResponse;
import com.ktpm.salesmanagement.dto.response.StockCheckpointResponse;
import com.ktpm.salesmanagement.dto.response.StockMovementResponse;
import com.ktpm.salesmanagement.dto.response.SupplierResponse;
import com.ktpm.salesmanagement.dto.response.WarehouseDashboardResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;

public interface WarehouseService {

    WarehouseDashboardResponse getDashboard();

    PageResponse<ProductResponse> listProducts(
            String query,
            Long categoryId,
            String status,
            String alertLevel,
            Pageable pageable
    );

    List<CategoryResponse> listCategories();

    PageResponse<SupplierResponse> listSuppliers(String query, String status, Pageable pageable);

    PurchaseReceiptDetailResponse createPurchaseReceipt(PurchaseReceiptCreateRequest request, Long actorId);

    PurchaseReceiptDetailResponse updatePurchaseReceipt(Long receiptId, PurchaseReceiptUpdateRequest request, Long actorId);

    PurchaseReceiptDetailResponse confirmPurchaseReceipt(Long receiptId, PurchaseReceiptConfirmRequest request, Long actorId);

    PageResponse<PurchaseReceiptSummaryResponse> listPurchaseReceipts(
            String query,
            Long supplierId,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    );

    PurchaseReceiptDetailResponse getPurchaseReceiptDetail(Long receiptId);

    StockMovementResponse createOutboundTransaction(StockOutboundRequest request, Long actorId);

    StockCheckpointResponse getAuditCheckpoint(Long productId);

    StockAuditCheckResponse checkAudit(StockAuditCheckRequest request);

    StockAdjustmentResponse confirmAdjustment(StockAdjustmentRequest request, Long actorId);

    PageResponse<StockMovementResponse> listMovements(
            String query,
            Long productId,
            String movementType,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    );

    PageResponse<OperationLookupResponse> listOperations(Pageable pageable);

    OperationLookupResponse lookupOperation(String operationRequestId);
}
