package com.ktpm.salesmanagement.common;

public enum StockAlertLevel {
    ANOMALY("Bất thường"),
    OUT_OF_STOCK("Hết hàng"),
    LOW_STOCK("Sắp hết"),
    NORMAL("Bình thường");

    public static final int LOW_STOCK_THRESHOLD = 10;

    private final String label;

    StockAlertLevel(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static StockAlertLevel fromQuantity(Integer stockQuantity) {
        if (stockQuantity == null || stockQuantity < 0) {
            return ANOMALY;
        }
        if (stockQuantity == 0) {
            return OUT_OF_STOCK;
        }
        if (stockQuantity <= LOW_STOCK_THRESHOLD) {
            return LOW_STOCK;
        }
        return NORMAL;
    }

    public static String normalizeOptionalFilter(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String upper = raw.trim().toUpperCase();
        return switch (upper) {
            case "OUT", "OUT_OF_STOCK" -> OUT_OF_STOCK.name();
            case "LOW", "LOW_STOCK" -> LOW_STOCK.name();
            case "NORMAL" -> NORMAL.name();
            case "ANOMALY" -> ANOMALY.name();
            default -> throw new com.ktpm.salesmanagement.exception.BusinessRuleException(
                    "Mức cảnh báo tồn kho chỉ chấp nhận: OUT_OF_STOCK, LOW_STOCK, NORMAL, ANOMALY.");
        };
    }
}
