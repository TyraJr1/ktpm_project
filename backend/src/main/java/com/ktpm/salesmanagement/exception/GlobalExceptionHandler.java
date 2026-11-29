package com.ktpm.salesmanagement.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        Map<String, String> validationErrors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                validationErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "Dữ liệu đầu vào không hợp lệ.",
                request.getRequestURI(),
                validationErrors,
                Map.of()
        );
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ApiErrorResponse> handleRequestParameterValidation(
            HandlerMethodValidationException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "Tham số yêu cầu không hợp lệ.",
                request.getRequestURI(),
                Map.of(),
                Map.of()
        );
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidCredentials(
            InvalidCredentialsException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", exception.getMessage(),
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler(AccountAccessDeniedException.class)
    ResponseEntity<ApiErrorResponse> handleAccountAccessDenied(
            AccountAccessDeniedException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.FORBIDDEN, "ACCOUNT_ACCESS_DENIED", exception.getMessage(),
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler(PasswordChangeRequiredException.class)
    ResponseEntity<ApiErrorResponse> handlePasswordChangeRequired(
            PasswordChangeRequiredException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.FORBIDDEN, "PASSWORD_CHANGE_REQUIRED", exception.getMessage(),
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ApiErrorResponse> handleNotFound(
            ResourceNotFoundException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.NOT_FOUND, "NOT_FOUND", exception.getMessage(),
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<ApiErrorResponse> handleConflictException(
            ConflictException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.CONFLICT, exception.getErrorCode(), exception.getMessage(),
                request.getRequestURI(), Map.of(), exception.getDetails());
    }

    @ExceptionHandler({DuplicateResourceException.class, DataIntegrityViolationException.class})
    ResponseEntity<ApiErrorResponse> handleDuplicateOrIntegrity(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        if (exception instanceof DataIntegrityViolationException) {
            log.warn("Data integrity violation on {} {}", request.getMethod(), request.getRequestURI(), exception);
        }
        String message = exception instanceof DuplicateResourceException
                ? exception.getMessage()
                : "Dữ liệu bị trùng hoặc đang được tham chiếu.";
        return buildResponse(HttpStatus.CONFLICT, "DATA_CONFLICT", message,
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ApiErrorResponse> handleOptimisticLock(
            ObjectOptimisticLockingFailureException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.CONFLICT, "ROW_VERSION_MISMATCH",
                "Dữ liệu đã được cập nhật bởi phiên khác. Vui lòng tải lại thông tin mới nhất.",
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler({PessimisticLockingFailureException.class, CannotAcquireLockException.class})
    ResponseEntity<ApiErrorResponse> handleLockTimeout(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.CONFLICT, "LOCK_CONTENTION",
                "Hệ thống đang xử lý giao dịch đồng thời trên cùng dữ liệu. Vui lòng tra cứu kết quả yêu cầu trước khi thử lại.",
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler(JpaSystemException.class)
    ResponseEntity<ApiErrorResponse> handleJpaSystem(
            JpaSystemException exception,
            HttpServletRequest request
    ) {
        if (isLockOrSnapshotConflict(exception)) {
            return handleLockTimeout(exception, request);
        }
        return handleUnexpected(exception, request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    ResponseEntity<ApiErrorResponse> handleBusinessRule(
            BusinessRuleException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.BAD_REQUEST, "BUSINESS_RULE_VIOLATION", exception.getMessage(),
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiErrorResponse> handleMaxUploadSize(
            MaxUploadSizeExceededException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE",
                "Kích thước hình ảnh vượt quá giới hạn cho phép (tối đa 5 MB).",
                request.getRequestURI(), Map.of(), Map.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> handleUnexpected(
            Exception exception,
            HttpServletRequest request
    ) {
        if (isLockOrSnapshotConflict(exception)) {
            return buildResponse(HttpStatus.CONFLICT, "LOCK_CONTENTION",
                    "Hệ thống đang xử lý giao dịch đồng thời trên cùng dữ liệu. Vui lòng tra cứu kết quả yêu cầu trước khi thử lại.",
                    request.getRequestURI(), Map.of(), Map.of());
        }
        log.error("Unhandled unexpected exception on {} {}", request.getMethod(), request.getRequestURI(), exception);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR",
                "Đã xảy ra lỗi hệ thống. Vui lòng tra cứu lại kết quả trước khi gửi lặp.",
                request.getRequestURI(),
                Map.of(),
                Map.of()
        );
    }

    private static boolean isLockOrSnapshotConflict(Throwable throwable) {
        Throwable cursor = throwable;
        int depth = 0;
        while (cursor != null && depth++ < 12) {
            if (cursor instanceof org.hibernate.exception.SnapshotIsolationException
                    || cursor instanceof org.hibernate.exception.LockAcquisitionException) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
            HttpStatus status,
            String errorCode,
            String message,
            String path,
            Map<String, String> validationErrors,
            Map<String, Object> details
    ) {
        ApiErrorResponse response = new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                errorCode,
                message,
                path,
                validationErrors == null ? Map.of() : validationErrors,
                details == null ? Map.of() : details
        );
        return ResponseEntity.status(status).body(response);
    }
}
