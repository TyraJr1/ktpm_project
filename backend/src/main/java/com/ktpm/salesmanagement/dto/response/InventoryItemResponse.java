package com.ktpm.salesmanagement.dto.response;

public record InventoryItemResponse(
        Long id,
        String code,
        String name,
        String unit,
        String categoryName,
        String imagePath,
        Integer stockQuantity,
        Long stockVersion,
        String status,
        String alertLevel,
        String alertLabel
) {
}
