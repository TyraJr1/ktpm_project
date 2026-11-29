package com.ktpm.salesmanagement;

import com.ktpm.salesmanagement.repository.AuditLogRepository;
import com.ktpm.salesmanagement.repository.CategoryRepository;
import com.ktpm.salesmanagement.repository.CustomerRepository;
import com.ktpm.salesmanagement.repository.InvoiceRepository;
import com.ktpm.salesmanagement.repository.OperationRequestRepository;
import com.ktpm.salesmanagement.repository.OrderItemRepository;
import com.ktpm.salesmanagement.repository.OrderRepository;
import com.ktpm.salesmanagement.repository.PaymentEventRepository;
import com.ktpm.salesmanagement.repository.ProductRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptItemRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptRepository;
import com.ktpm.salesmanagement.repository.SaleRequestItemRepository;
import com.ktpm.salesmanagement.repository.SaleRequestRepository;
import com.ktpm.salesmanagement.repository.StockMovementRepository;
import com.ktpm.salesmanagement.repository.SupplierRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.repository.UserSessionRepository;
import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootTest
@EnableAutoConfiguration(excludeName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
        "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
})
class SalesManagementApplicationTests {

    private static final String TEST_SECRET = randomSecret();

    @MockitoBean PlatformTransactionManager transactionManager;
    @MockitoBean UserRepository userRepository;
    @MockitoBean UserSessionRepository userSessionRepository;
    @MockitoBean CategoryRepository categoryRepository;
    @MockitoBean ProductRepository productRepository;
    @MockitoBean SupplierRepository supplierRepository;
    @MockitoBean CustomerRepository customerRepository;
    @MockitoBean SaleRequestRepository saleRequestRepository;
    @MockitoBean SaleRequestItemRepository saleRequestItemRepository;
    @MockitoBean PaymentEventRepository paymentEventRepository;
    @MockitoBean OrderRepository orderRepository;
    @MockitoBean OrderItemRepository orderItemRepository;
    @MockitoBean InvoiceRepository invoiceRepository;
    @MockitoBean PurchaseReceiptRepository purchaseReceiptRepository;
    @MockitoBean PurchaseReceiptItemRepository purchaseReceiptItemRepository;
    @MockitoBean StockMovementRepository stockMovementRepository;
    @MockitoBean OperationRequestRepository operationRequestRepository;
    @MockitoBean AuditLogRepository auditLogRepository;

    @DynamicPropertySource
    static void securityProperties(DynamicPropertyRegistry registry) {
        registry.add("security.jwt.secret", () -> TEST_SECRET);
    }

    @Test
    void contextLoads() {
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
