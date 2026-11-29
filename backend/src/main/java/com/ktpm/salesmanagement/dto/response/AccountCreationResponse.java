package com.ktpm.salesmanagement.dto.response;

public record AccountCreationResponse(
        AccountResponse account,
        String temporaryPassword,
        String message
) {
}
