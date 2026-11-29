package com.ktpm.salesmanagement.exception;

import java.util.Map;

public class ConflictException extends RuntimeException {
    private final String errorCode;
    private final Map<String, Object> details;

    public ConflictException(String errorCode, String message) {
        this(errorCode, message, Map.of());
    }

    public ConflictException(String errorCode, String message, Map<String, Object> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : details;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Map<String, Object> getDetails() {
        return details;
    }
}
