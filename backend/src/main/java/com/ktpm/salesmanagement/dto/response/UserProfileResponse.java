package com.ktpm.salesmanagement.dto.response;

public record UserProfileResponse(
        Long userId,
        String username,
        String fullName,
        String role,
        String status,
        boolean mustChangePassword,
        String sessionId
) {
}
