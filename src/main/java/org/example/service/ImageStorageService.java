package org.example.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Хранение фото товаров в папке на диске (по умолчанию ~/warehouse-system-uploads,
 * вне папки проекта — чтобы фото не терялись при переносе или обновлении проекта).
 * Файлы раздаются по адресу /uploads/** (см. WebConfig).
 */
@Service
public class ImageStorageService {

    private static final Logger log = LoggerFactory.getLogger(ImageStorageService.class);

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");

    private final Path root;

    public ImageStorageService(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root.resolve("products"));
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось создать папку для загрузок: " + root, e);
        }
        log.info("Фото товаров хранятся в папке: {}", root);
    }

    public Path getRoot() {
        return root;
    }

    /** Сохраняет картинку и возвращает относительный путь ("products/uuid.jpg") или null, если файла нет. */
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String contentType = file.getContentType();
        String extension = StringUtils.getFilenameExtension(file.getOriginalFilename());
        extension = extension == null ? "" : extension.toLowerCase(Locale.ROOT);

        if (contentType == null || !contentType.startsWith("image/") || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Можно загрузить только изображение: JPG, PNG, WEBP или GIF");
        }

        String relative = "products/" + UUID.randomUUID() + "." + extension;
        Path target = root.resolve(relative).normalize();
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalArgumentException("Не удалось сохранить фото, попробуйте ещё раз");
        }
        return relative;
    }

    public void delete(String relative) {
        if (relative == null || relative.isBlank()) {
            return;
        }
        Path file = root.resolve(relative).normalize();
        if (!file.startsWith(root)) {
            return; // защита от путей вида ../../
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // файл не критичен — просто оставляем его на диске
        }
    }
}
