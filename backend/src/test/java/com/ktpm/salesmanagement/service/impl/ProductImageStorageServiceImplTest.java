package com.ktpm.salesmanagement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class ProductImageStorageServiceImplTest {

    @TempDir
    Path tempDir;

    @Test
    void storeAndLoadValidPngImage() {
        ProductImageStorageServiceImpl service = new ProductImageStorageServiceImpl(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "pen.png",
                "image/png",
                new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47}
        );

        var response = service.storeProductImage(file);
        assertTrue(response.imageUrl().startsWith("/api/uploads/products/"));
        assertTrue(response.imageUrl().endsWith(".png"));

        String filename = response.imageUrl().substring(response.imageUrl().lastIndexOf('/') + 1);
        var loaded = service.loadProductImage(filename);
        assertTrue(loaded.resource().exists());
        assertEquals("image/png", loaded.contentType());
    }

    @Test
    void rejectUnsupportedFileType() {
        ProductImageStorageServiceImpl service = new ProductImageStorageServiceImpl(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.txt",
                "text/plain",
                "hello".getBytes()
        );

        assertThrows(BusinessRuleException.class, () -> service.storeProductImage(file));
    }

    @Test
    void rejectPathTraversalOnLoad() {
        ProductImageStorageServiceImpl service = new ProductImageStorageServiceImpl(tempDir.toString());
        assertThrows(ResourceNotFoundException.class, () -> service.loadProductImage("../secret.png"));
    }
}
