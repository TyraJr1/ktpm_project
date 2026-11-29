package com.ktpm.salesmanagement.dto.response;

import java.time.Instant;

public record LoginResponse(
        String accessToken,
        String tokenType,
        String sessionId,
        Instant expiresAt,
        Long userId,
        String username,
        String fullName,
        String role,
        boolean mustChangePassword
) {
}
