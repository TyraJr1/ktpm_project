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
    private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/jpg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif"
    );
    private static final Map<String, String> EXTENSION_CONTENT_TYPES = Map.of(
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".png", "image/png",
            ".webp", "image/webp",
            ".gif", "image/gif"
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
            throw new BusinessRuleException("Kích thước hình ảnh không được vượt quá 5MB.");
        }

        String extension = resolveExtension(file);
        String storedFilename = UUID.randomUUID() + extension;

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

        return new ImageUploadResponse("/api/uploads/products/" + storedFilename);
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
            return new LoadedImage(new UrlResourceOrNull(filePath).resource(), contentTypeFromFilename(filename));
        }
    }

    private String resolveExtension(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType != null) {
            String normalizedType = contentType.toLowerCase(Locale.ROOT).trim();
            if (ALLOWED_CONTENT_TYPES.containsKey(normalizedType)) {
                return ALLOWED_CONTENT_TYPES.get(normalizedType);
            }
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename != null) {
            int dotIndex = originalFilename.lastIndexOf('.');
            if (dotIndex >= 0) {
                String ext = originalFilename.substring(dotIndex).toLowerCase(Locale.ROOT);
                if (EXTENSION_CONTENT_TYPES.containsKey(ext)) {
                    return ext.equals(".jpeg") ? ".jpg" : ext;
                }
            }
        }

        throw new BusinessRuleException("Chỉ hỗ trợ tệp hình ảnh định dạng JPG, PNG, WEBP hoặc GIF.");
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

    private static class UrlResourceOrNull {
        private final Path path;

        private UrlResourceOrNull(Path path) {
            this.path = path;
        }

        private Resource resource() {
            try {
                return new UrlResource(path.toUri());
            } catch (MalformedURLException e) {
                throw new ResourceNotFoundException("Không tìm thấy hình ảnh sản phẩm.");
            }
        }
    }
}
