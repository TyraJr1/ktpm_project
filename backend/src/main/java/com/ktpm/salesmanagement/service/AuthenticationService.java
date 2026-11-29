package com.ktpm.salesmanagement.service;

import com.ktpm.salesmanagement.dto.request.ChangeOwnPasswordRequest;
import com.ktpm.salesmanagement.dto.request.LoginRequest;
import com.ktpm.salesmanagement.dto.response.LoginResponse;
import com.ktpm.salesmanagement.dto.response.MessageResponse;
import com.ktpm.salesmanagement.dto.response.UserProfileResponse;
import com.ktpm.salesmanagement.security.CustomUserPrincipal;

public interface AuthenticationService {
    LoginResponse login(LoginRequest request);

    MessageResponse logout(CustomUserPrincipal principal);

    MessageResponse changeOwnPassword(ChangeOwnPasswordRequest request, CustomUserPrincipal principal);

    UserProfileResponse getProfile(CustomUserPrincipal principal);
}
