package com.ktpm.salesmanagement.service;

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
import org.springframework.data.domain.Pageable;

public interface AdminAccountService {

    PageResponse<AccountResponse> list(String query, String role, String status, Pageable pageable);

    AccountCreationResponse create(AccountCreateRequest request, Long actorId);

    AccountResponse updateInfo(Long id, AccountUpdateInfoRequest request, Long actorId);

    AccountResponse updateRole(Long id, AccountRoleUpdateRequest request, Long actorId);

    AccountResponse updateStatus(Long id, AccountStatusUpdateRequest request, Long actorId);

    AccountResetPasswordResponse resetPassword(Long id, AccountResetPasswordRequest request, Long actorId);

    MessageResponse delete(Long id, Long rowVersion, String operationRequestId, Long actorId);
}
