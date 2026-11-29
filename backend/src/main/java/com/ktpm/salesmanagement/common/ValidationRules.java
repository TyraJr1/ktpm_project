package com.ktpm.salesmanagement.common;

import com.ktpm.salesmanagement.exception.BusinessRuleException;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ValidationRules {

    private static final Pattern WHITESPACE = Pattern.compile("\\s");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)\\S{8,}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^(?:0\\d{9}|(?=[0-9+()\\-.]{7,20}$)(?=.*\\d)[0-9+()\\-.]+)$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final Pattern CARD_PAN_DIGITS = Pattern.compile("(?:\\d[\\s-]?){13,19}");
    private static final Pattern SENSITIVE_CARD_TERMS = Pattern.compile("(?i)\\b(cvv|cvc|pin|mã bảo mật|mã bí mật)\\b");
    private static final BigDecimal MAX_VND = new BigDecimal("999999999999999999");

    private ValidationRules() {
    }

    public static String requireTrimmed(String value, int maxLength, String emptyMessage, String tooLongMessage) {
        if (value == null || value.trim().isEmpty()) {
            throw new BusinessRuleException(emptyMessage);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessRuleException(tooLongMessage);
        }
        return trimmed;
    }

    public static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String validateUsername(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new BusinessRuleException("Tên đăng nhập không được để trống.");
        }
        String trimmed = raw.trim();
        if (WHITESPACE.matcher(trimmed).find()) {
            throw new BusinessRuleException("Tên đăng nhập không được chứa khoảng trắng.");
        }
        if (trimmed.length() > 100) {
            throw new BusinessRuleException("Tên đăng nhập tối đa 100 ký tự.");
        }
        return trimmed;
    }

    public static String validateFullName(String raw) {
        return requireTrimmed(
                raw,
                150,
                "Họ tên không được để trống.",
                "Họ tên tối đa 150 ký tự."
        );
    }

    public static String validateOptionalPhone(String raw) {
        String trimmed = blankToNull(raw);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > 20 || !PHONE_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessRuleException(
                    "Số điện thoại phải gồm 10 chữ số bắt đầu bằng 0 hoặc từ 7 đến 20 ký tự gồm chữ số và + ( ) - . (có ít nhất một chữ số).");
        }
        return trimmed;
    }

    public static String normalizePhone(String validatedPhone) {
        String trimmed = blankToNull(validatedPhone);
        if (trimmed == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isDigit(c) || (c == '+' && sb.isEmpty())) {
                sb.append(c);
            }
        }
        String normalized = sb.toString();
        return normalized.isEmpty() ? null : normalized;
    }

    public static String validateOptionalEmail(String raw) {
        String trimmed = blankToNull(raw);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > 254 || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessRuleException("Thư điện tử không đúng định dạng hoặc vượt quá 254 ký tự.");
        }
        return trimmed;
    }

    public static void validatePassword(String password) {
        if (password == null || !PASSWORD_PATTERN.matcher(password).matches()) {
            throw new BusinessRuleException(
                    "Mật khẩu phải có ít nhất 8 ký tự, gồm chữ hoa, chữ thường, chữ số và không chứa khoảng trắng.");
        }
    }

    public static BigDecimal validateVndAmount(BigDecimal amount, String fieldLabel) {
        if (amount == null) {
            throw new BusinessRuleException(fieldLabel + " không được để trống.");
        }
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException(fieldLabel + " phải lớn hơn hoặc bằng 0.");
        }
        BigDecimal stripped = amount.stripTrailingZeros();
        if (stripped.scale() > 0) {
            throw new BusinessRuleException(fieldLabel + " phải là số nguyên đồng Việt Nam.");
        }
        if (amount.compareTo(MAX_VND) > 0) {
            throw new BusinessRuleException(fieldLabel + " vượt quá giới hạn lưu trữ.");
        }
        return amount.setScale(0);
    }

    public static String validateReason(String raw) {
        return requireTrimmed(
                raw,
                500,
                "Lý do không được để trống.",
                "Lý do không được vượt quá 500 ký tự."
        );
    }

    public static String normalizeEntityStatus(String raw, String fieldLabel) {
        String cleaned = blankToNull(raw);
        if (cleaned == null) {
            throw new BusinessRuleException(fieldLabel + " không được để trống.");
        }
        String upper = cleaned.toUpperCase(Locale.ROOT);
        if (!"ACTIVE".equals(upper) && !"INACTIVE".equals(upper)) {
            throw new BusinessRuleException(fieldLabel + " chỉ chấp nhận ACTIVE hoặc INACTIVE.");
        }
        return upper;
    }

    public static String normalizeOptionalEntityStatus(String raw) {
        String cleaned = blankToNull(raw);
        return cleaned == null ? null : normalizeEntityStatus(cleaned, "Trạng thái");
    }

    public static String normalizePaymentMethod(String raw) {
        String cleaned = blankToNull(raw);
        if (cleaned == null) {
            throw new BusinessRuleException("Phương thức thanh toán không được để trống.");
        }
        String upper = cleaned.toUpperCase(Locale.ROOT);
        if ("TIỀN MẶT".equalsIgnoreCase(cleaned) || "TIEN MAT".equalsIgnoreCase(cleaned)) {
            return "CASH";
        }
        if ("CHUYỂN KHOẢN".equalsIgnoreCase(cleaned) || "CHUYEN KHOAN".equalsIgnoreCase(cleaned)) {
            return "TRANSFER";
        }
        if ("THẺ".equalsIgnoreCase(cleaned) || "THE".equalsIgnoreCase(cleaned)) {
            return "CARD";
        }
        if (!"CASH".equals(upper) && !"TRANSFER".equals(upper) && !"CARD".equals(upper)) {
            throw new BusinessRuleException("Phương thức thanh toán chỉ chấp nhận CASH, TRANSFER hoặc CARD.");
        }
        return upper;
    }

    public static void rejectSensitiveCardData(String value, String fieldLabel) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (CARD_PAN_DIGITS.matcher(value).find() || SENSITIVE_CARD_TERMS.matcher(value).find()) {
            throw new BusinessRuleException(
                    fieldLabel + " không được chứa số thẻ đầy đủ, mã bí mật hoặc mã bảo mật thẻ.");
        }
    }
}
