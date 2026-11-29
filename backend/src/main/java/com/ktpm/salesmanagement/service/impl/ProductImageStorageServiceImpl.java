package com.ktpm.salesmanagement.service.impl;

import com.ktpm.salesmanagement.dto.response.ImageUploadResponse;
import com.ktpm.salesmanagement.exception.BusinessRuleException;
import com.ktpm.salesmanagement.exception.ResourceNotFoundException;
import com.ktpm.salesmanagement.service.ProductImageStorageService;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductImageStorageServiceImpl implements ProductImageStorageService {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final String URL_PREFIX = "/api/uploads/products/";
    private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/jpg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );
    private static final Map<String, String> EXTENSION_CONTENT_TYPES = Map.of(
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".png", "image/png",
            ".webp", "image/webp"
    );

    private final Path productsUploadDir;

    public ProductImageStorageServiceImpl(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.productsUploadDir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("products");
    }

    @Override
    public ImageUploadResponse storeProductImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("Vui lòng chọn tệp hình ảnh để tải lên.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BusinessRuleException("Kích thước hình ảnh không được vượt quá 5 MB.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new BusinessRuleException("Không thể đọc nội dung tệp hình ảnh.");
        }

        String detectedExtension = detectImageFormatByMagicBytes(bytes);
        if (detectedExtension == null) {
            throw new BusinessRuleException("Chỉ chấp nhận tệp ảnh hợp lệ định dạng JPG, PNG hoặc WEBP (tối đa 5 MB).");
        }
        validateDeclaredTypeOrExtension(file, detectedExtension);

        String storedFilename = UUID.randomUUID() + detectedExtension;

        try {
            Files.createDirectories(productsUploadDir);
            Path target = productsUploadDir.resolve(storedFilename).normalize();
            if (!target.startsWith(productsUploadDir)) {
                throw new BusinessRuleException("Tên tệp hình ảnh không hợp lệ.");
            }
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new BusinessRuleException("Không thể lưu tệp hình ảnh trên máy chủ.");
        }

        return new ImageUploadResponse(URL_PREFIX + storedFilename);
    }

    @Override
    public LoadedImage loadProductImage(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new ResourceNotFoundException("Không tìm thấy hình ảnh sản phẩm.");
        }
        Path filePath = productsUploadDir.resolve(filename).normalize();
        if (!filePath.startsWith(productsUploadDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new ResourceNotFoundException("Không tìm thấy hình ảnh sản phẩm.");
        }

        try {
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("Không tìm thấy hình ảnh sản phẩm.");
            }
            String contentType = Files.probeContentType(filePath);
            if (contentType == null) {
                contentType = contentTypeFromFilename(filename);
            }
            return new LoadedImage(resource, contentType);
        } catch (MalformedURLException exception) {
            throw new ResourceNotFoundException("Không tìm thấy hình ảnh sản phẩm.");
        } catch (IOException exception) {
            throw new ResourceNotFoundException("Không thể đọc tệp hình ảnh sản phẩm.");
        }
    }

    @Override
    public void deleteProductImageIfExists(String imagePath) {
        if (imagePath == null || !imagePath.startsWith(URL_PREFIX)) {
            return;
        }
        String filename = imagePath.substring(URL_PREFIX.length());
        if (filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return;
        }
        try {
            Path target = productsUploadDir.resolve(filename).normalize();
            if (target.startsWith(productsUploadDir)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // Safe cleanup only; never roll back deleted product or fail unrelated flows
        }
    }

    private void validateDeclaredTypeOrExtension(MultipartFile file, String detectedExtension) {
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()) {
            String normalizedType = contentType.toLowerCase(Locale.ROOT).trim();
            if (!ALLOWED_CONTENT_TYPES.containsKey(normalizedType)) {
                throw new BusinessRuleException("Chỉ chấp nhận tệp ảnh định dạng JPG, PNG hoặc WEBP.");
            }
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename != null && !originalFilename.isBlank()) {
            int dotIndex = originalFilename.lastIndexOf('.');
            if (dotIndex >= 0) {
                String ext = originalFilename.substring(dotIndex).toLowerCase(Locale.ROOT);
                if (!EXTENSION_CONTENT_TYPES.containsKey(ext)) {
                    throw new BusinessRuleException("Phần mở rộng ảnh chỉ hỗ trợ .jpg, .jpeg, .png hoặc .webp.");
                }
            }
        }
    }

    private String detectImageFormatByMagicBytes(byte[] bytes) {
        if (bytes == null || bytes.length < 12) {
            return null;
        }
        // JPEG: FF D8 FF
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return ".jpg";
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47
                && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A) {
            return ".png";
        }
        // WEBP: RIFF....WEBP
        if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return ".webp";
        }
        return null;
    }

    private String contentTypeFromFilename(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex >= 0) {
            String ext = filename.substring(dotIndex).toLowerCase(Locale.ROOT);
            if (EXTENSION_CONTENT_TYPES.containsKey(ext)) {
                return EXTENSION_CONTENT_TYPES.get(ext);
            }
        }
        return "application/octet-stream";
    }
}
