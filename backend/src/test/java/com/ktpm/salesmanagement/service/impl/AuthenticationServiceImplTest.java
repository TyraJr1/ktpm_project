package com.ktpm.salesmanagement.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.dto.request.ChangeOwnPasswordRequest;
import com.ktpm.salesmanagement.dto.request.LoginRequest;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.entity.UserSession;
import com.ktpm.salesmanagement.exception.AccountAccessDeniedException;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.InvalidCredentialsException;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.repository.UserSessionRepository;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.security.JwtService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceImplTest {
    @Mock UserRepository userRepository;
    @Mock UserSessionRepository userSessionRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock OperationRequestService operationRequestService;
    @Mock AuditLogService auditLogService;

    private AuthenticationServiceImpl service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager noopTx = new AbstractPlatformTransactionManager() {
            @Override protected Object doGetTransaction() { return new Object(); }
            @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
            @Override protected void doCommit(DefaultTransactionStatus status) {}
            @Override protected void doRollback(DefaultTransactionStatus status) {}
        };
        service = new AuthenticationServiceImpl(
                userRepository, userSessionRepository, passwordEncoder, jwtService,
                operationRequestService, auditLogService, noopTx);
    }

    @Test
    void loginCreatesSessionAndReturnsBearerToken() {
        User user = user("admin01", "MANAGER", "ACTIVE", true);
        Instant now = Instant.parse("2026-11-29T00:00:00Z");
        when(userRepository.findByUsernameIgnoreCase("admin01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Demo@123", user.getPasswordHash())).thenReturn(true);
        when(jwtService.nowInstant()).thenReturn(now);
        when(jwtService.getExpirationMillis()).thenReturn(3_600_000L);
        when(jwtService.generateToken(any(CustomUserPrincipal.class), any(), any())).thenReturn("signed.jwt");

        var response = service.login(new LoginRequest(" admin01 ", "Demo@123"));

        assertThat(response.accessToken()).isEqualTo("signed.jwt");
        assertThat(response.sessionId()).isNotBlank();
        assertThat(response.role()).isEqualTo("MANAGER");
        assertThat(response.mustChangePassword()).isTrue();
        verify(userSessionRepository).save(any(UserSession.class));
    }

    @Test
    void loginRejectsWrongPasswordWithGenericErrorEvenIfInactive() {
        User inactive = user("sales01", "SALES", "INACTIVE", false);
        when(userRepository.findByUsernameIgnoreCase("sales01")).thenReturn(Optional.of(inactive));
        when(passwordEncoder.matches("wrong", inactive.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("sales01", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginRejectsInactiveAccountAfterPasswordMatches() {
        User inactive = user("sales01", "SALES", "INACTIVE", false);
        when(userRepository.findByUsernameIgnoreCase("sales01")).thenReturn(Optional.of(inactive));
        when(passwordEncoder.matches("Demo@123", inactive.getPasswordHash())).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginRequest("sales01", "Demo@123")))
                .isInstanceOf(AccountAccessDeniedException.class);
    }

    @Test
    void changeOwnPasswordClearsMustChangeFlagBumpsAuthVersionAndRevokesSessions() {
        User user = user("sales01", "SALES", "ACTIVE", true);
        String sid = UUID.randomUUID().toString();
        String opId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        UserSession activeSession = new UserSession();
        activeSession.setId(sid);
        activeSession.setUser(user);
        activeSession.setAuthVersion(0L);
        activeSession.setCreatedAt(now);
        activeSession.setExpiresAt(now.plusSeconds(3600));

        when(operationRequestService.acquire(any(), any(), any(), any(), any(), any()))
                .thenReturn(new OperationRequestService.AcquireResult(opId, false, null));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(jwtService.nowInstant()).thenReturn(now);
        when(userSessionRepository.findById(sid)).thenReturn(Optional.of(activeSession));
        when(passwordEncoder.matches("OldPass@1", "bcrypt-hash")).thenReturn(true);
        when(passwordEncoder.encode("NewPass@2")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var principal = CustomUserPrincipal.from(user, sid);
        var res = service.changeOwnPassword(new ChangeOwnPasswordRequest("OldPass@1", "NewPass@2", "NewPass@2", opId), principal);

        assertThat(res.message()).contains("đăng nhập lại");
        assertThat(user.isMustChangePassword()).isFalse();
        assertThat(user.getAuthVersion()).isEqualTo(1L);
        verify(userSessionRepository).revokeAllActiveByUserId(any(), any());
    }

    @Test
    void changeOwnPasswordRejectsWeakPassword() {
        User user = user("sales01", "SALES", "ACTIVE", false);
        var principal = CustomUserPrincipal.from(user, "sid-1");
        assertThatThrownBy(() -> service.changeOwnPassword(
                new ChangeOwnPasswordRequest("OldPass@1", "weak", "weak", null), principal))
                .isInstanceOf(BusinessRuleException.class);
    }

    private static User user(String username, String role, String status, boolean mustChange) {
        User user = new User();
        user.setId(1L);
        user.setUsername(username);
        user.setPasswordHash("bcrypt-hash");
        user.setFullName("Demo User");
        user.setRole(role);
        user.setStatus(status);
        user.setMustChangePassword(mustChange);
        user.setAuthVersion(0L);
        user.setRowVersion(0L);
        return user;
    }
}
