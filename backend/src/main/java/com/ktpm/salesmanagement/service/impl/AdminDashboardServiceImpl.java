package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.response.AdminDashboardResponse;
import com.ktpm.salesmanagement.repository.CategoryRepository;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.SupplierRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.service.AdminDashboardService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminDashboardServiceImpl implements AdminDashboardService {

    private static final String COMPLETED = "COMPLETED";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;

    public AdminDashboardServiceImpl(
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            SupplierRepository supplierRepository,
            UserRepository userRepository,
            InvoiceRepository invoiceRepository
    ) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.supplierRepository = supplierRepository;
        this.userRepository = userRepository;
        this.invoiceRepository = invoiceRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {
        return new AdminDashboardResponse(
                VietnamTime.nowUtc(),
                categoryRepository.count(),
                productRepository.count(),
                supplierRepository.count(),
                userRepository.count(),
                productRepository.sumTotalStockQuantity(),
                invoiceRepository.countByStatus(COMPLETED),
                productRepository.countNegativeStock()
        );
    }
}
