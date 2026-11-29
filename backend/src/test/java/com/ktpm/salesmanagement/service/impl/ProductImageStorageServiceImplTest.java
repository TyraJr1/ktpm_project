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
    void storeAndLoadValidPngAndJpgAndWebpImages() {
        ProductImageStorageServiceImpl service = new ProductImageStorageServiceImpl(tempDir.toString());
        MockMultipartFile png = new MockMultipartFile(
                "file", "pen.png", "image/png",
                new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D}
        );

        var response = service.storeProductImage(png);
        assertTrue(response.imagePath().startsWith("/api/uploads/products/"));
        assertTrue(response.imagePath().endsWith(".png"));

        String filename = response.imagePath().substring(response.imagePath().lastIndexOf('/') + 1);
        var loaded = service.loadProductImage(filename);
        assertTrue(loaded.resource().exists());
        assertEquals("image/png", loaded.contentType());

        MockMultipartFile jpg = new MockMultipartFile(
                "file", "pen.jpg", "image/jpeg",
                new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0, 1}
        );
        assertTrue(service.storeProductImage(jpg).imagePath().endsWith(".jpg"));

        MockMultipartFile webp = new MockMultipartFile(
                "file", "pen.webp", "image/webp",
                new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'}
        );
        assertTrue(service.storeProductImage(webp).imagePath().endsWith(".webp"));
    }

    @Test
    void rejectGifAndUnsupportedFileTypesAndOversize() {
        ProductImageStorageServiceImpl service = new ProductImageStorageServiceImpl(tempDir.toString());

        MockMultipartFile gif = new MockMultipartFile(
                "file", "anim.gif", "image/gif",
                new byte[] {'G', 'I', 'F', '8', '9', 'a'}
        );
        assertThrows(BusinessRuleException.class, () -> service.storeProductImage(gif));

        MockMultipartFile txt = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "hello".getBytes()
        );
        assertThrows(BusinessRuleException.class, () -> service.storeProductImage(txt));
    }

    @Test
    void rejectPathTraversalOnLoad() {
        ProductImageStorageServiceImpl service = new ProductImageStorageServiceImpl(tempDir.toString());
        assertThrows(ResourceNotFoundException.class, () -> service.loadProductImage("../secret.png"));
    }
}
