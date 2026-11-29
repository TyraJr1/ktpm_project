package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.common.ValidationRules;
import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.request.ChangeOwnPasswordRequest;
import com.ktpm.salesmanagement.dto.request.LoginRequest;
import com.ktpm.salesmanagement.dto.response.LoginResponse;
import com.ktpm.salesmanagement.dto.response.MessageResponse;
import com.ktpm.salesmanagement.dto.response.UserProfileResponse;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.entity.UserSession;
import com.ktpm.salesmanagement.exception.AccountAccessDeniedException;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.InvalidCredentialsException;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.repository.UserSessionRepository;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.security.JwtService;
import com.ktpm.salesmanagement.service.AuthenticationService;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Service
public class AuthenticationServiceImpl implements AuthenticationService {
    private static final String OP_CHANGE_OWN_PASSWORD = "SELF_CHANGE_PASSWORD";

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OperationRequestService operationRequestService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    public AuthenticationServiceImpl(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            OperationRequestService operationRequestService,
            AuditLogService auditLogService,
            PlatformTransactionManager transactionManager
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.operationRequestService = operationRequestService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        String normalizedUsername = request.username().trim();
        User user = userRepository.findByUsernameIgnoreCase(normalizedUsername)
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new AccountAccessDeniedException("Tài khoản đã bị khóa hoặc ngừng hoạt động.");
        }

        final CustomUserPrincipal principal;
        try {
            principal = CustomUserPrincipal.from(user);
        } catch (IllegalArgumentException exception) {
            throw new AccountAccessDeniedException("Tài khoản không có vai trò hợp lệ.");
        }

        Instant now = jwtService.nowInstant();
        Instant expiresAt = now.plusMillis(jwtService.getExpirationMillis());
        String sessionId = UUID.randomUUID().toString();

        UserSession session = new UserSession();
        session.setId(sessionId);
        session.setUser(user);
        session.setAuthVersion(user.getAuthVersion());
        session.setCreatedAt(now);
        session.setExpiresAt(expiresAt);
        userSessionRepository.save(session);

        String token = jwtService.generateToken(principal, sessionId, expiresAt);
        return new LoginResponse(
                token,
                "Bearer",
                sessionId,
                expiresAt,
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                principal.getRole().name(),
                user.isMustChangePassword()
        );
    }

    @Override
    @Transactional
    public MessageResponse logout(CustomUserPrincipal principal) {
        if (principal != null && principal.getSessionId() != null) {
            userSessionRepository.findById(principal.getSessionId()).ifPresent(session -> {
                if (session.getRevokedAt() == null) {
                    session.setRevokedAt(VietnamTime.nowUtc());
                    userSessionRepository.save(session);
                }
            });
        }
        return new MessageResponse("Đăng xuất thành công. Phiên truy cập hiện tại đã bị thu hồi.");
    }

    @Override
    public MessageResponse changeOwnPassword(ChangeOwnPasswordRequest request, CustomUserPrincipal principal) {
        if (principal == null) {
            throw new AccountAccessDeniedException("Phiên đăng nhập không hợp lệ.");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessRuleException("Mật khẩu mới và xác nhận mật khẩu mới không khớp.");
        }
        ValidationRules.validatePassword(request.newPassword());
        if (request.newPassword().equals(request.currentPassword())) {
            throw new BusinessRuleException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }

        // Never store password plaintext or hashes in operation_requests / audit_logs
        var acquire = operationRequestService.acquire(
                request.operationRequestId(),
                OP_CHANGE_OWN_PASSWORD,
                principal.getUserId(),
                null,
                null,
                Map.of("userId", principal.getUserId())
        );
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), MessageResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User user = userRepository.findByIdForUpdate(principal.getUserId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản."));
                if (!"ACTIVE".equals(user.getStatus())) {
                    throw new AccountAccessDeniedException("Tài khoản đã bị khóa.");
                }
                Instant nowCheck = jwtService.nowInstant();
                UserSession currentSession = principal.getSessionId() == null
                        ? null
                        : userSessionRepository.findById(principal.getSessionId()).orElse(null);
                if (!java.util.Objects.equals(user.getAuthVersion(), principal.getAuthVersion())
                        || currentSession == null
                        || currentSession.getRevokedAt() != null
                        || !currentSession.getExpiresAt().isAfter(nowCheck)) {
                    throw new AccountAccessDeniedException("Phiên đăng nhập không còn hiệu lực. Vui lòng đăng nhập lại.");
                }
                if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
                    throw new BusinessRuleException("Mật khẩu hiện tại không chính xác.");
                }

                Instant now = VietnamTime.nowUtc();
                user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
                user.setMustChangePassword(false);
                user.setAuthVersion((user.getAuthVersion() == null ? 0L : user.getAuthVersion()) + 1L);
                user.setRowVersion((user.getRowVersion() == null ? 0L : user.getRowVersion()) + 1L);
                user.setUpdatedAt(now);
                userRepository.save(user);

                userSessionRepository.revokeAllActiveByUserId(user.getId(), now);

                MessageResponse response = new MessageResponse(
                        "Đổi mật khẩu thành công. Vui lòng đăng nhập lại bằng mật khẩu mới.");
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        user.getId(),
                        OP_CHANGE_OWN_PASSWORD,
                        "USER",
                        String.valueOf(user.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("mustChangePasswordCleared", true)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(),
                    principal.getUserId(),
                    "PASSWORD_CHANGE_FAILED",
                    exception.getMessage(),
                    null
            );
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(CustomUserPrincipal principal) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản."));
        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole(),
                user.getStatus(),
                user.isMustChangePassword(),
                principal.getSessionId()
        );
    }
}
