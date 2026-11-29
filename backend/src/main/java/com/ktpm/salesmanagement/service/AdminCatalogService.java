package com.ktpm.salesmanagement.service;

import com.ktpm.salesmanagement.dto.request.CategoryRequest;
import com.ktpm.salesmanagement.dto.request.ProductRequest;
import com.ktpm.salesmanagement.dto.request.StatusRequest;
import com.ktpm.salesmanagement.dto.request.SupplierRequest;
import com.ktpm.salesmanagement.dto.response.CategoryResponse;
import com.ktpm.salesmanagement.dto.response.InventoryItemResponse;
import com.ktpm.salesmanagement.dto.response.MessageResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.dto.response.ProductResponse;
import com.ktpm.salesmanagement.dto.response.SupplierResponse;
import java.util.List;
import org.springframework.data.domain.Pageable;

public interface AdminCatalogService {

    PageResponse<CategoryResponse> listCategories(String query, String status, Pageable pageable);

    List<CategoryResponse> listActiveCategories();

    CategoryResponse createCategory(CategoryRequest request, Long actorId);

    CategoryResponse updateCategory(Long id, CategoryRequest request, Long actorId);

    CategoryResponse updateCategoryStatus(Long id, StatusRequest request, Long actorId);

    MessageResponse deleteCategory(Long id, Long rowVersion, String operationRequestId, Long actorId);

    PageResponse<ProductResponse> listProducts(String query, Long categoryId, String status, Pageable pageable);

    ProductResponse createProduct(ProductRequest request, Long actorId);

    ProductResponse updateProduct(Long id, ProductRequest request, Long actorId);

    ProductResponse updateProductStatus(Long id, StatusRequest request, Long actorId);

    MessageResponse deleteProduct(Long id, Long rowVersion, String operationRequestId, Long actorId);

    PageResponse<SupplierResponse> listSuppliers(String query, String status, Pageable pageable);

    SupplierResponse createSupplier(SupplierRequest request, Long actorId);

    SupplierResponse updateSupplier(Long id, SupplierRequest request, Long actorId);

    SupplierResponse updateSupplierStatus(Long id, StatusRequest request, Long actorId);

    MessageResponse deleteSupplier(Long id, Long rowVersion, String operationRequestId, Long actorId);

    PageResponse<InventoryItemResponse> listInventory(String query, String status, String alertLevel, Pageable pageable);
}
