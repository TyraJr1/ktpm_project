package com.ktpm.salesmanagement.controller;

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
import com.ktpm.salesmanagement.security.CustomUserPrincipal;
import com.ktpm.salesmanagement.service.AdminAccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/accounts")
public class AdminAccountController {

    private final AdminAccountService service;

    public AdminAccountController(AdminAccountService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<AccountResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.list(query, role, status, PageRequest.of(page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountCreationResponse create(
            @Valid @RequestBody AccountCreateRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.create(request, principal.getUserId());
    }

    @PutMapping("/{id}")
    public AccountResponse updateInfo(
            @PathVariable Long id,
            @Valid @RequestBody AccountUpdateInfoRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateInfo(id, request, principal.getUserId());
    }

    @PatchMapping("/{id}/role")
    public AccountResponse updateRole(
            @PathVariable Long id,
            @Valid @RequestBody AccountRoleUpdateRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateRole(id, request, principal.getUserId());
    }

    @PatchMapping("/{id}/status")
    public AccountResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody AccountStatusUpdateRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.updateStatus(id, request, principal.getUserId());
    }

    @PostMapping("/{id}/reset-password")
    public AccountResetPasswordResponse resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody AccountResetPasswordRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return service.resetPassword(id, request, principal.getUserId());
    }

    @DeleteMapping("/{id}")
    public MessageResponse delete(
            @PathVariable Long id,
            @RequestParam(required = false) Long rowVersion,
            @RequestParam(required = false) String operationRequestId,
            @RequestHeader(value = "X-Operation-Request-Id", required = false) String headerOpId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        String opId = operationRequestId != null ? operationRequestId : headerOpId;
        return service.delete(id, rowVersion, opId, principal.getUserId());
    }
}
