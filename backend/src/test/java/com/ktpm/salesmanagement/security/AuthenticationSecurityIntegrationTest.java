package com.ktpm.salesmanagement.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ktpm.salesmanagement.SalesManagementApplication;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.entity.UserSession;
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
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(classes = SalesManagementApplication.class)
@EnableAutoConfiguration(excludeName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
        "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
})
@Import(AuthenticationSecurityIntegrationTest.NoopTxConfig.class)
class AuthenticationSecurityIntegrationTest {
    private static final String TEST_PASSWORD = "Integration@123";
    private static final String TEST_SECRET = randomSecret();

    @TestConfiguration
    static class NoopTxConfig {
        @Bean
        PlatformTransactionManager transactionManager() {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() { return new Object(); }
                @Override
                protected void doBegin(Object transaction, TransactionDefinition definition) {}
                @Override
                protected void doCommit(DefaultTransactionStatus status) {}
                @Override
                protected void doRollback(DefaultTransactionStatus status) {}
            };
        }
    }

    @DynamicPropertySource
    static void securityProperties(DynamicPropertyRegistry registry) {
        registry.add("security.jwt.secret", () -> TEST_SECRET);
    }

    @Autowired WebApplicationContext context;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtService jwtService;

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

    private MockMvc mockMvc;
    private Map<Long, User> usersById;
    private Map<String, User> usersByUsername;
    private Map<String, UserSession> sessions;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        sessions = new ConcurrentHashMap<>();

        User manager = user(1L, "admin01", "MANAGER", "ACTIVE", false, 0L);
        User sales = user(2L, "sales01", "SALES", "ACTIVE", false, 0L);
        User warehouse = user(3L, "warehouse01", "WAREHOUSE", "ACTIVE", false, 0L);
        User inactive = user(4L, "inactive01", "SALES", "INACTIVE", false, 0L);
        User tempUser = user(5L, "temp01", "SALES", "ACTIVE", true, 0L);

        usersById = Map.of(1L, manager, 2L, sales, 3L, warehouse, 4L, inactive, 5L, tempUser);
        usersByUsername = Map.of(
                "admin01", manager,
                "sales01", sales,
                "warehouse01", warehouse,
                "inactive01", inactive,
                "temp01", tempUser
        );

        when(userRepository.findByUsernameIgnoreCase(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(usersByUsername.get(inv.<String>getArgument(0).toLowerCase())));
        when(userRepository.findById(any()))
                .thenAnswer(inv -> Optional.ofNullable(usersById.get(inv.<Long>getArgument(0))));
        when(userRepository.search(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(usersById.values().stream().toList()));

        when(userSessionRepository.save(any(UserSession.class))).thenAnswer(inv -> {
            UserSession s = inv.getArgument(0);
            sessions.put(s.getId(), s);
            return s;
        });
        when(userSessionRepository.findById(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(sessions.get(inv.<String>getArgument(0))));

        when(invoiceRepository.sumTotalAmountByStatusAndDateRange(any(), any(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(productRepository.search(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(java.util.List.of()));
        when(purchaseReceiptRepository.search(any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(java.util.List.of()));
    }

    @Test
    void loginSucceedsWithValidCredentialsAndCaseInsensitiveUsername() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("ADMIN01", TEST_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.sessionId").isNotEmpty())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void loginRejectsWrongPasswordEvenWhenAccountInactive() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("inactive01", "wrong-pass")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginRejectsInactiveAccountWhenPasswordCorrect() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("inactive01", TEST_PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleBasedAuthorizationIsEnforcedAcrossAllThreeRoles() throws Exception {
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer("admin01"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer("sales01"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer("warehouse01"))).andExpect(status().isForbidden());

        mockMvc.perform(get("/api/sales/ping").header("Authorization", bearer("sales01"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/sales/products").header("Authorization", bearer("warehouse01"))).andExpect(status().isForbidden());

        mockMvc.perform(get("/api/warehouse/ping").header("Authorization", bearer("warehouse01"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/warehouse/products").header("Authorization", bearer("admin01"))).andExpect(status().isForbidden());
    }

    @Test
    void logoutImmediatelyRevokesSessionToken() throws Exception {
        String token = bearer("admin01");
        mockMvc.perform(get("/api/admin/ping").header("Authorization", token)).andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/logout").header("Authorization", token))
                .andExpect(status().isOk());

        // Same JWT must be rejected immediately after logout (UC-DC02)
        mockMvc.perform(get("/api/admin/ping").header("Authorization", token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authVersionBumpRevokesActiveSession() throws Exception {
        String token = bearer("sales01");
        mockMvc.perform(get("/api/sales/ping").header("Authorization", token)).andExpect(status().isOk());

        // Simulate role change / password reset bumping authVersion
        usersById.get(2L).setAuthVersion(1L);

        mockMvc.perform(get("/api/sales/ping").header("Authorization", token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void mustChangePasswordUserIsBlockedFromBusinessApis() throws Exception {
        String tempToken = bearer("temp01");
        mockMvc.perform(get("/api/auth/me").header("Authorization", tempToken)).andExpect(status().isOk());

        mockMvc.perform(get("/api/sales/ping").header("Authorization", tempToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void protectedEndpointWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/admin/ping")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminReportRejectsReversedDateRange() throws Exception {
        mockMvc.perform(get("/api/admin/reports/summary?fromDate=2026-11-02&toDate=2026-11-01")
                        .header("Authorization", bearer("admin01")))
                .andExpect(status().isBadRequest());
    }

    private String bearer(String username) {
        User u = usersByUsername.get(username);
        String sid = java.util.UUID.randomUUID().toString();
        Instant now = Instant.now();
        UserSession s = new UserSession();
        s.setId(sid);
        s.setUser(u);
        s.setAuthVersion(u.getAuthVersion());
        s.setCreatedAt(now);
        s.setExpiresAt(now.plusSeconds(3600));
        sessions.put(sid, s);
        return "Bearer " + jwtService.generateToken(CustomUserPrincipal.from(u, sid), sid, now.plusSeconds(3600));
    }

    private User user(Long id, String username, String role, String status, boolean mustChangePw, long authVer) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(TEST_PASSWORD));
        user.setFullName("Demo " + username);
        user.setRole(role);
        user.setStatus(status);
        user.setMustChangePassword(mustChangePw);
        user.setAuthVersion(authVer);
        return user;
    }

    private static String loginJson(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
