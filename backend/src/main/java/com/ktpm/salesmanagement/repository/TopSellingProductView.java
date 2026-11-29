package com.ktpm.salesmanagement.repository;

public interface TopSellingProductView {
    Long getProductId();
    String getProductCode();
    String getProductName();
    String getUnit();
    String getImagePath();
    Long getTotalQuantity();
}
