package com.ktpm.salesmanagement.service;

import com.ktpm.salesmanagement.dto.request.PaymentEventCreateRequest;
import com.ktpm.salesmanagement.dto.request.PaymentEventUpdateRequest;
import com.ktpm.salesmanagement.dto.request.SaleCancelRequest;
import com.ktpm.salesmanagement.dto.request.SaleHandoverChangeRequest;
import com.ktpm.salesmanagement.dto.request.SaleRefundRecordRequest;
import com.ktpm.salesmanagement.dto.request.SaleRequestConfirmRequest;
import com.ktpm.salesmanagement.dto.request.SaleRequestLockRequest;
import com.ktpm.salesmanagement.dto.response.CategoryResponse;
import com.ktpm.salesmanagement.dto.response.InvoiceDetailResponse;
import com.ktpm.salesmanagement.dto.response.OperationStatusResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.ProductResponse;
import com.ktpm.salesmanagement.dto.response.SaleConfirmResponse;
import com.ktpm.salesmanagement.dto.response.SaleReconciliationResponse;
import com.ktpm.salesmanagement.dto.response.SaleRequestResponse;
import com.ktpm.salesmanagement.dto.response.SalesDashboardResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;

public interface SalesOrderService {

    SalesDashboardResponse getDashboard();

    PageResponse<ProductResponse> listProducts(String query, Long categoryId, Pageable pageable);

    List<CategoryResponse> listActiveCategories();

    SaleRequestResponse lockSaleRequest(SaleRequestLockRequest request, Long actorId);

    SaleRequestResponse getSaleRequest(String requestCode);

    PageResponse<SaleRequestResponse> searchSaleRequests(
            String requestCode,
            String invoiceCode,
            String saleStatus,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    );

    SaleRequestResponse recordPaymentEvent(String requestCode, PaymentEventCreateRequest request, Long actorId);

    SaleRequestResponse updatePaymentEvent(String requestCode, Long eventId, PaymentEventUpdateRequest request, Long actorId);

    SaleConfirmResponse confirmSaleRequest(String requestCode, SaleRequestConfirmRequest request, Long actorId);

    SaleReconciliationResponse getReconciliation(String requestCode);

    SaleRequestResponse recordHandoverAndChange(String requestCode, SaleHandoverChangeRequest request, Long actorId);

    SaleRequestResponse recordRefund(String requestCode, SaleRefundRecordRequest request, Long actorId);

    SaleRequestResponse cancelSaleRequest(String requestCode, SaleCancelRequest request, Long actorId);

    InvoiceDetailResponse getOrderDetail(Long orderId);

    OperationStatusResponse lookupOperation(String operationRequestId);
}
