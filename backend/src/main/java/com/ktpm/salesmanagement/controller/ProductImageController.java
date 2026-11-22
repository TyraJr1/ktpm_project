package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.service.ProductImageStorageService;
import java.util.concurrent.TimeUnit;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/uploads/products")
public class ProductImageController {

    private final ProductImageStorageService storageService;

    public ProductImageController(ProductImageStorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/{filename:.+}")
    public ResponseEntity<Resource> getProductImage(@PathVariable String filename) {
        ProductImageStorageService.LoadedImage loaded = storageService.loadProductImage(filename);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(loaded.contentType()))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic())
                .body(loaded.resource());
    }
}
