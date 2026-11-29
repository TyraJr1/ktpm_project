package com.ktpm.salesmanagement.common;

import com.ktpm.salesmanagement.exception.BusinessRuleException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public final class VietnamTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final DateTimeFormatter CODE_TIME_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private VietnamTime() {
    }

    public static Instant nowUtc() {
        return Instant.now();
    }

    public static LocalDate todayVn() {
        return LocalDate.now(ZONE);
    }

    public static String codeTimestampNow() {
        return ZonedDateTime.now(ZONE).format(CODE_TIME_FMT);
    }

    public static Instant startOfDayUtc(LocalDate date) {
        if (date == null) {
            return null;
        }
        return date.atStartOfDay(ZONE).toInstant();
    }

    public static Instant endExclusiveOfDayUtc(LocalDate date) {
        if (date == null) {
            return null;
        }
        return date.plusDays(1).atStartOfDay(ZONE).toInstant();
    }

    public static void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BusinessRuleException("Ngày bắt đầu không được lớn hơn ngày kết thúc.");
        }
    }

    public static void requireAndValidateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null || toDate == null) {
            throw new BusinessRuleException("Phải chọn đầy đủ ngày bắt đầu và ngày kết thúc.");
        }
        validateDateRange(fromDate, toDate);
    }
}
