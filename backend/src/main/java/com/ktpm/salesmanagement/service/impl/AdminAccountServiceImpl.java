package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.common.AuditLogService;
import com.ktpm.salesmanagement.common.OperationRequestService;
import com.ktpm.salesmanagement.common.TemporaryPasswordGenerator;
import com.ktpm.salesmanagement.common.ValidationRules;
import com.ktpm.salesmanagement.common.VietnamTime;
import com.ktpm.salesmanagement.dto.request.AccountCreateRequest;
import com.ktpm.salesmanagement.dto.request.AccountResetPasswordRequest;
import com.ktpm.salesmanagement.dto.request.AccountRoleUpdateRequest;
import com.ktpm.salesmanagement.dto.request.AccountStatusUpdateRequest;
import com.ktpm.salesmanagement.dto.request.AccountUpdateInfoRequest;
import com.ktpm.salesmanagement.dto.response.AccountCreationResponse;
import com.ktpm.salesmanagement.dto.response.AccountResetPasswordResponse;
import com.ktpm.salesmanagement.dto.response.AccountResponse;
import com.ktpm.salesmanagement.dto.response.MessageResponse;
import com.ktpm.salesmanagement.dto.response.PageResponse;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ConflictException;
import com.ktpm.salesmanagement.exception.DuplicateResourceException;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
import com.ktpm.salesmanagement.repository.AuditLogRepository;
import com.ktpm.salesmanagement.repository.OperationRequestRepository;
import com.ktpm.salesmanagement.repository.OrderRepository;
import com.ktpm.salesmanagement.repository.PaymentEventRepository;
import com.ktpm.salesmanagement.repository.PurchaseReceiptRepository;
import com.ktpm.salesmanagement.repository.SaleRequestRepository;
import com.ktpm.salesmanagement.repository.StockMovementRepository;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.repository.UserSessionRepository;
import com.ktpm.salesmanagement.security.SystemRole;
import com.ktpm.salesmanagement.service.AdminAccountService;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AdminAccountServiceImpl implements AdminAccountService {

    private static final String ROLE_MANAGER = "MANAGER";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final OrderRepository orderRepository;
    private final SaleRequestRepository saleRequestRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final PurchaseReceiptRepository purchaseReceiptRepository;
    private final StockMovementRepository stockMovementRepository;
    private final OperationRequestRepository operationRequestRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final OperationRequestService operationRequestService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    public AdminAccountServiceImpl(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            OrderRepository orderRepository,
            SaleRequestRepository saleRequestRepository,
            PaymentEventRepository paymentEventRepository,
            PurchaseReceiptRepository purchaseReceiptRepository,
            StockMovementRepository stockMovementRepository,
            OperationRequestRepository operationRequestRepository,
            AuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder,
            OperationRequestService operationRequestService,
            AuditLogService auditLogService,
            PlatformTransactionManager transactionManager
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.orderRepository = orderRepository;
        this.saleRequestRepository = saleRequestRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.purchaseReceiptRepository = purchaseReceiptRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.operationRequestRepository = operationRequestRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.operationRequestService = operationRequestService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> list(String query, String role, String status, Pageable pageable) {
        return PageResponse.from(
                userRepository.search(
                        ValidationRules.blankToNull(query),
                        optionalRole(role),
                        ValidationRules.normalizeOptionalEntityStatus(status),
                        pageable
                ).map(this::toResponse)
        );
    }

    @Override
    public AccountCreationResponse create(AccountCreateRequest request, Long actorId) {
        String username = ValidationRules.validateUsername(request.username());
        String fullName = ValidationRules.validateFullName(request.fullName());
        String phone = ValidationRules.validateOptionalPhone(request.phone());
        String email = ValidationRules.validateOptionalEmail(request.email());
        String role = normalizeRole(request.role());

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("username", username.toLowerCase(Locale.ROOT));
        sanitizedReq.put("fullName", fullName);
        sanitizedReq.put("phone", phone);
        sanitizedReq.put("email", email);
        sanitizedReq.put("role", role);

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "ACCOUNT_CREATE", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            // Do not replay plaintext temporary password from stored JSON; guide to UC-QL01.06 if missed
            AccountResponse account = operationRequestService.deserializeResult(
                    acquire.cachedResultJson(), AccountResponse.class);
            return new AccountCreationResponse(account, null,
                    "Tài khoản đã được tạo trước đó. Nếu chưa nhận được mật khẩu tạm, vui lòng dùng chức năng Đặt lại mật khẩu tạm.");
        }

        try {
            return transactionTemplate.execute(status -> {
                if (userRepository.existsByUsernameIgnoreCase(username)) {
                    throw new DuplicateResourceException("Tên đăng nhập đã tồn tại.");
                }
                String temporaryPassword = TemporaryPasswordGenerator.generate();
                Instant now = VietnamTime.nowUtc();

                User user = new User();
                user.setUsername(username);
                user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
                user.setFullName(fullName);
                user.setPhone(phone);
                user.setEmail(email);
                user.setRole(role);
                user.setStatus(STATUS_ACTIVE);
                user.setMustChangePassword(true);
                user.setAuthVersion(0L);
                user.setRowVersion(0L);
                user.setCreatedAt(now);
                user.setUpdatedAt(now);

                User saved = userRepository.save(user);
                AccountResponse response = toResponse(saved);

                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "ACCOUNT_CREATE",
                        "USER",
                        String.valueOf(saved.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("username", saved.getUsername(), "role", saved.getRole())
                );
                return new AccountCreationResponse(
                        response,
                        temporaryPassword,
                        "Tạo tài khoản thành công. Vui lòng bàn giao mật khẩu tạm qua kênh riêng; người dùng phải đổi mật khẩu ở lần đăng nhập đầu."
                );
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "ACCOUNT_CREATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public AccountResponse updateInfo(Long id, AccountUpdateInfoRequest request, Long actorId) {
        String fullName = ValidationRules.validateFullName(request.fullName());
        String phone = ValidationRules.validateOptionalPhone(request.phone());
        String email = ValidationRules.validateOptionalEmail(request.email());

        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("id", id);
        sanitizedReq.put("fullName", fullName);
        sanitizedReq.put("phone", phone);
        sanitizedReq.put("email", email);
        sanitizedReq.put("rowVersion", request.rowVersion());

        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "ACCOUNT_UPDATE_INFO", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), AccountResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                User user = findForUpdate(id);
                verifyRowVersion(user.getRowVersion(), request.rowVersion());

                boolean unchanged = Objects.equals(user.getFullName(), fullName)
                        && Objects.equals(user.getPhone(), phone)
                        && Objects.equals(user.getEmail(), email);
                if (!unchanged) {
                    user.setFullName(fullName);
                    user.setPhone(phone);
                    user.setEmail(email);
                    user.setRowVersion(user.getRowVersion() + 1L);
                    user.setUpdatedAt(VietnamTime.nowUtc());
                    user = userRepository.save(user);
                }

                AccountResponse response = toResponse(user);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "ACCOUNT_UPDATE_INFO",
                        "USER",
                        String.valueOf(user.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("unchanged", unchanged)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "ACCOUNT_UPDATE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public AccountResponse updateRole(Long id, AccountRoleUpdateRequest request, Long actorId) {
        String targetRole = normalizeRole(request.role());
        Map<String, Object> sanitizedReq = Map.of(
                "id", id,
                "role", targetRole,
                "rowVersion", request.rowVersion()
        );
        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "ACCOUNT_UPDATE_ROLE", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), AccountResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                List<User> activeManagers = userRepository.findActiveManagersForUpdate();
                User user = findForUpdate(id);
                verifyRowVersion(user.getRowVersion(), request.rowVersion());

                if (Objects.equals(user.getRole(), targetRole)) {
                    AccountResponse response = toResponse(user);
                    operationRequestService.markSucceededInCurrentTransaction(
                            acquire.operationRequestId(), null, null, response);
                    return response;
                }

                if (Objects.equals(id, actorId) && ROLE_MANAGER.equals(user.getRole()) && !ROLE_MANAGER.equals(targetRole)) {
                    throw new BusinessRuleException("Quản lý không được tự hạ vai trò của tài khoản đang đăng nhập.");
                }
                if (ROLE_MANAGER.equals(user.getRole()) && !ROLE_MANAGER.equals(targetRole)
                        && STATUS_ACTIVE.equals(user.getStatus())) {
                    ensureNotLastActiveManager(activeManagers, id,
                            "Không thể hạ quyền tài khoản Quản lý đang hoạt động cuối cùng.");
                }

                Instant now = VietnamTime.nowUtc();
                String previousRole = user.getRole();
                user.setRole(targetRole);
                user.setAuthVersion(user.getAuthVersion() + 1L);
                user.setRowVersion(user.getRowVersion() + 1L);
                user.setUpdatedAt(now);
                user = userRepository.save(user);

                userSessionRepository.revokeAllActiveByUserId(user.getId(), now);

                AccountResponse response = toResponse(user);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "ACCOUNT_UPDATE_ROLE",
                        "USER",
                        String.valueOf(user.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("previousRole", previousRole, "newRole", targetRole)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "ACCOUNT_ROLE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public AccountResponse updateStatus(Long id, AccountStatusUpdateRequest request, Long actorId) {
        String targetStatus = ValidationRules.normalizeEntityStatus(request.status(), "Trạng thái tài khoản");
        Map<String, Object> sanitizedReq = Map.of(
                "id", id,
                "status", targetStatus,
                "rowVersion", request.rowVersion()
        );
        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "ACCOUNT_UPDATE_STATUS", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), AccountResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                List<User> activeManagers = userRepository.findActiveManagersForUpdate();
                User user = findForUpdate(id);
                verifyRowVersion(user.getRowVersion(), request.rowVersion());

                if (Objects.equals(user.getStatus(), targetStatus)) {
                    AccountResponse response = toResponse(user);
                    operationRequestService.markSucceededInCurrentTransaction(
                            acquire.operationRequestId(), null, null, response);
                    return response;
                }

                if (STATUS_INACTIVE.equals(targetStatus)) {
                    if (Objects.equals(id, actorId)) {
                        throw new BusinessRuleException("Không thể tự khóa tài khoản đang đăng nhập.");
                    }
                    if (ROLE_MANAGER.equals(user.getRole())) {
                        ensureNotLastActiveManager(activeManagers, id,
                                "Không thể khóa tài khoản Quản lý đang hoạt động cuối cùng.");
                    }
                }

                Instant now = VietnamTime.nowUtc();
                String previousStatus = user.getStatus();
                user.setStatus(targetStatus);
                if (STATUS_INACTIVE.equals(targetStatus)) {
                    user.setAuthVersion(user.getAuthVersion() + 1L);
                    userSessionRepository.revokeAllActiveByUserId(user.getId(), now);
                }
                user.setRowVersion(user.getRowVersion() + 1L);
                user.setUpdatedAt(now);
                user = userRepository.save(user);

                AccountResponse response = toResponse(user);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "ACCOUNT_UPDATE_STATUS",
                        "USER",
                        String.valueOf(user.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("previousStatus", previousStatus, "newStatus", targetStatus)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "ACCOUNT_STATUS_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public AccountResetPasswordResponse resetPassword(Long id, AccountResetPasswordRequest request, Long actorId) {
        if (Objects.equals(id, actorId)) {
            throw new BusinessRuleException(
                    "Không thể tự đặt lại mật khẩu tạm bằng quyền quản trị. Vui lòng sử dụng chức năng Đổi mật khẩu cá nhân.");
        }
        Map<String, Object> sanitizedReq = Map.of("id", id, "rowVersion", request.rowVersion());
        var acquire = operationRequestService.acquire(
                request.operationRequestId(), "ACCOUNT_RESET_PASSWORD", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            AccountResponse account = operationRequestService.deserializeResult(
                    acquire.cachedResultJson(), AccountResponse.class);
            return new AccountResetPasswordResponse(account, null,
                    "Yêu cầu đặt lại mật khẩu tạm đã được ghi nhận trước đó. Nếu chưa nhận được mật khẩu, hãy thực hiện một lần đặt lại mới có xác nhận.");
        }

        try {
            return transactionTemplate.execute(status -> {
                User user = findForUpdate(id);
                verifyRowVersion(user.getRowVersion(), request.rowVersion());

                String temporaryPassword = TemporaryPasswordGenerator.generate();
                Instant now = VietnamTime.nowUtc();
                user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
                user.setMustChangePassword(true);
                user.setAuthVersion(user.getAuthVersion() + 1L);
                user.setRowVersion(user.getRowVersion() + 1L);
                user.setUpdatedAt(now);
                user = userRepository.save(user);

                userSessionRepository.revokeAllActiveByUserId(user.getId(), now);

                AccountResponse response = toResponse(user);
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "ACCOUNT_RESET_PASSWORD",
                        "USER",
                        String.valueOf(user.getId()),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("mustChangePassword", true, "statusPreserved", user.getStatus())
                );
                return new AccountResetPasswordResponse(
                        response,
                        temporaryPassword,
                        "Đặt lại mật khẩu tạm thành công. Phiên và mật khẩu cũ đã bị vô hiệu; bàn giao mật khẩu tạm qua kênh riêng."
                );
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "ACCOUNT_RESET_PASSWORD_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    @Override
    public MessageResponse delete(Long id, Long rowVersion, String operationRequestId, Long actorId) {
        if (Objects.equals(id, actorId)) {
            throw new BusinessRuleException("Không thể xóa tài khoản đang đăng nhập.");
        }
        Map<String, Object> sanitizedReq = new LinkedHashMap<>();
        sanitizedReq.put("id", id);
        sanitizedReq.put("rowVersion", rowVersion);
        var acquire = operationRequestService.acquire(
                operationRequestId, "ACCOUNT_DELETE", actorId, null, null, sanitizedReq);
        if (acquire.alreadySucceeded()) {
            return operationRequestService.deserializeResult(acquire.cachedResultJson(), MessageResponse.class);
        }

        try {
            return transactionTemplate.execute(status -> {
                List<User> activeManagers = userRepository.findActiveManagersForUpdate();
                User user = findForUpdate(id);
                if (rowVersion != null) {
                    verifyRowVersion(user.getRowVersion(), rowVersion);
                }
                if (ROLE_MANAGER.equals(user.getRole()) && STATUS_ACTIVE.equals(user.getStatus())) {
                    ensureNotLastActiveManager(activeManagers, id,
                            "Không thể xóa tài khoản Quản lý đang hoạt động cuối cùng.");
                }
                if (hasLinkedData(id)) {
                    throw new ConflictException(
                            "ACCOUNT_HAS_LINKED_DATA",
                            "Tài khoản đã phát sinh dữ liệu chứng từ hoặc nhật ký, không thể xóa vật lý. Bạn có thể chuyển tài khoản sang Ngừng hoạt động (khóa).",
                            Map.of("suggestedAction", "DEACTIVATE", "currentStatus", user.getStatus())
                    );
                }

                String deletedUsername = user.getUsername();
                userSessionRepository.deleteByUser_Id(id);
                userRepository.delete(user);

                MessageResponse response = new MessageResponse("Xóa tài khoản thành công.");
                operationRequestService.markSucceededInCurrentTransaction(
                        acquire.operationRequestId(), null, null, response);
                auditLogService.record(
                        acquire.operationRequestId(),
                        actorId,
                        "ACCOUNT_DELETE",
                        "USER",
                        String.valueOf(id),
                        OperationRequestService.STATUS_SUCCEEDED,
                        Map.of("deletedUsername", deletedUsername)
                );
                return response;
            });
        } catch (RuntimeException exception) {
            operationRequestService.markFailedNoCommit(
                    acquire.operationRequestId(), actorId, "ACCOUNT_DELETE_FAILED", exception.getMessage(), null);
            throw exception;
        }
    }

    private User findForUpdate(Long id) {
        return userRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản."));
    }

    private void ensureNotLastActiveManager(List<User> activeManagers, Long targetUserId, String message) {
        boolean anotherActiveManagerExists = activeManagers.stream()
                .anyMatch(m -> !Objects.equals(m.getId(), targetUserId));
        if (!anotherActiveManagerExists) {
            throw new BusinessRuleException(message);
        }
    }

    private boolean hasLinkedData(Long userId) {
        return orderRepository.existsBySeller_Id(userId)
                || saleRequestRepository.existsByCreatedBy_Id(userId)
                || paymentEventRepository.existsByRecordedBy_IdOrVerifiedBy_Id(userId, userId)
                || purchaseReceiptRepository.existsByCreatedBy_IdOrConfirmedBy_Id(userId, userId)
                || stockMovementRepository.existsByPerformedBy_Id(userId)
                || operationRequestRepository.existsByActor_Id(userId)
                || auditLogRepository.existsByActor_Id(userId);
    }

    private void verifyRowVersion(Long current, Long expected) {
        if (expected == null || !Objects.equals(current, expected)) {
            throw new ConflictException("ROW_VERSION_MISMATCH",
                    "Thông tin tài khoản đã được cập nhật bởi phiên khác. Vui lòng tải lại dữ liệu mới nhất.");
        }
    }

    private String normalizeRole(String value) {
        String normalized = ValidationRules.requireTrimmed(value, 30,
                "Vai trò không được để trống.", "Vai trò không hợp lệ.").toUpperCase(Locale.ROOT);
        try {
            return SystemRole.valueOf(normalized).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessRuleException("Vai trò chỉ chấp nhận MANAGER, SALES hoặc WAREHOUSE.");
        }
    }

    private String optionalRole(String value) {
        String cleaned = ValidationRules.blankToNull(value);
        return cleaned == null ? null : normalizeRole(cleaned);
    }

    private AccountResponse toResponse(User user) {
        return new AccountResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getPhone(),
                user.getEmail(),
                user.getRole(),
                user.getStatus(),
                user.isMustChangePassword(),
                user.getRowVersion(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
