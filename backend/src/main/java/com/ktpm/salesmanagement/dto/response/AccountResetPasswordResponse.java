package com.ktpm.salesmanagement.dto.response;

public record AccountResetPasswordResponse(
        AccountResponse account,
        String temporaryPassword,
        String message
) {
}
