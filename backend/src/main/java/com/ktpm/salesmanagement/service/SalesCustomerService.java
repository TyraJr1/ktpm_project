package com.ktpm.salesmanagement.service;

import com.ktpm.salesmanagement.dto.request.CustomerCreateRequest;
import com.ktpm.salesmanagement.dto.request.CustomerUpdateRequest;
import com.ktpm.salesmanagement.dto.response.CustomerPurchaseHistoryItemResponse;
import com.ktpm.salesmanagement.dto.response.CustomerResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface SalesCustomerService {

    PageResponse<CustomerResponse> listCustomers(String query, Pageable pageable);

    CustomerResponse getCustomer(Long id);

    CustomerResponse createCustomer(CustomerCreateRequest request, Long actorId);

    CustomerResponse updateCustomer(Long id, CustomerUpdateRequest request, Long actorId);

    PageResponse<CustomerPurchaseHistoryItemResponse> getPurchaseHistory(Long customerId, Pageable pageable);
}
