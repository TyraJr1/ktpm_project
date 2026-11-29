package com.ktpm.salesmanagement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.dto.request.AccountCreateRequest;
import com.ktpm.salesmanagement.dto.request.AccountResetPasswordRequest;
import com.ktpm.salesmanagement.dto.request.AccountRoleUpdateRequest;
import com.ktpm.salesmanagement.dto.request.AccountStatusUpdateRequest;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.repository.AuditLogRepository;
import com.ktpm.salesmanagement.repository.OperationRequestRepository;
import com.ktpm.salesmanagement.repository.OrderRepository;
import com.ktpm.salesmanagement.repository.PaymentEventRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptRepository;
import com.ktpm.salesmanagement.repository.SaleRequestRepository;
import com.ktpm.salesmanagement.repository.StockMovementRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.repository.UserSessionRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
class AdminAccountServiceImplTest {
    @Mock UserRepository userRepository;
    @Mock UserSessionRepository userSessionRepository;
    @Mock OrderRepository orderRepository;
    @Mock SaleRequestRepository saleRequestRepository;
    @Mock PaymentEventRepository paymentEventRepository;
    @Mock PurchaseReceiptRepository purchaseReceiptRepository;
    @Mock StockMovementRepository stockMovementRepository;
    @Mock OperationRequestRepository operationRequestRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock OperationRequestService operationRequestService;
    @Mock AuditLogService auditLogService;

    private AdminAccountServiceImpl service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager noopTx = new AbstractPlatformTransactionManager() {
            @Override protected Object doGetTransaction() { return new Object(); }
            @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
            @Override protected void doCommit(DefaultTransactionStatus status) {}
            @Override protected void doRollback(DefaultTransactionStatus status) {}
        };
        service = new AdminAccountServiceImpl(
                userRepository, userSessionRepository, orderRepository, saleRequestRepository,
                paymentEventRepository, purchaseReceiptRepository, stockMovementRepository,
                operationRequestRepository, auditLogRepository, new BCryptPasswordEncoder(4),
                operationRequestService, auditLogService, noopTx);
        lenient().when(operationRequestService.acquire(any(), any(), any(), any(), any(), any()))
                .thenReturn(new OperationRequestService.AcquireResult(UUID.randomUUID().toString(), false, null));
    }

    @Test
    void createGeneratesTemporaryPasswordForcesChangeAndHashesPassword() {
        when(userRepository.existsByUsernameIgnoreCase("staff02")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        var result = service.create(
                new AccountCreateRequest(" staff02 ", "Nhân viên mới", "0901234567", "staff@example.com", "SALES", null),
                1L);

        assertEquals("staff02", result.account().username());
        assertEquals("SALES", result.account().role());
        assertTrue(result.account().mustChangePassword());
        assertNotNull(result.temporaryPassword());
        assertTrue(result.temporaryPassword().length() >= 8);
    }

    @Test
    void updateRoleRevokesSessionsAndProtectsLastActiveManager() {
        User onlyManager = user(1L, "admin01", "MANAGER", "ACTIVE");
        when(userRepository.findActiveManagersForUpdate()).thenReturn(List.of(onlyManager));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(onlyManager));

        assertThrows(BusinessRuleException.class, () -> service.updateRole(
                1L, new AccountRoleUpdateRequest("SALES", 0L, null), 99L));

        User sales = user(2L, "sales01", "SALES", "ACTIVE");
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(sales));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var updated = service.updateRole(2L, new AccountRoleUpdateRequest("WAREHOUSE", 0L, null), 1L);
        assertEquals("WAREHOUSE", updated.role());
        assertEquals(1L, sales.getAuthVersion());
        verify(userSessionRepository).revokeAllActiveByUserId(any(), any());
    }

    @Test
    void resetPasswordBlocksSelfResetAndRevokesSessionsForTargetUser() {
        assertThrows(BusinessRuleException.class, () -> service.resetPassword(
                1L, new AccountResetPasswordRequest(0L, null), 1L));

        User sales = user(2L, "sales01", "SALES", "ACTIVE");
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(sales));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = service.resetPassword(2L, new AccountResetPasswordRequest(0L, null), 1L);
        assertNotNull(res.temporaryPassword());
        assertTrue(res.account().mustChangePassword());
        assertEquals(1L, sales.getAuthVersion());
        verify(userSessionRepository).revokeAllActiveByUserId(any(), any());
    }

    @Test
    void lockProtectsSelfAndDeleteRejectsLinkedAccountWithConflict() {
        User self = user(1L, "admin01", "MANAGER", "ACTIVE");
        when(userRepository.findActiveManagersForUpdate()).thenReturn(List.of(self));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(self));
        assertThrows(BusinessRuleException.class, () -> service.updateStatus(
                1L, new AccountStatusUpdateRequest("INACTIVE", 0L, null), 1L));

        User sales = user(2L, "sales01", "SALES", "ACTIVE");
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(sales));
        when(orderRepository.existsBySeller_Id(2L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(2L, 0L, null, 1L));
        verify(userRepository, never()).delete(sales);
    }

    private User user(Long id, String username, String role, String status) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash("hash");
        user.setFullName("Demo " + username);
        user.setRole(role);
        user.setStatus(status);
        user.setAuthVersion(0L);
        user.setRowVersion(0L);
        return user;
    }
}
