package com.ktpm.salesmanagement.service;

import com.ktpm.salesmanagement.dto.response.ImageUploadResponse;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface ProductImageStorageService {

    ImageUploadResponse storeProductImage(MultipartFile file);

    LoadedImage loadProductImage(String filename);

    void deleteProductImageIfExists(String imagePath);

    record LoadedImage(Resource resource, String contentType) {
    }
}
