package com.bookstore.service;

import com.bookstore.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;
import java.util.Iterator;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final long MAX_SIZE = 2L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 12_000_000L;
    private static final Map<String, ImageType> IMAGE_TYPES = Map.of(
            "image/jpeg", new ImageType(".jpg", "jpeg"),
            "image/png", new ImageType(".png", "png"));

    private final Path coverDirectory;

    public FileStorageService(@Value("${app.file-storage.covers-dir:uploads/covers}") String coverDirectory) {
        this.coverDirectory = Path.of(coverDirectory).toAbsolutePath().normalize();
    }

    public String storeCover(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException("IMAGE_TOO_LARGE", "Cover image must not exceed 2 MB");
        }
        String contentType = file.getContentType() == null
                ? ""
                : file.getContentType().toLowerCase(Locale.ROOT);
        ImageType imageType = IMAGE_TYPES.get(contentType);
        if (imageType == null) {
            throw new BusinessException("INVALID_IMAGE_TYPE", "Only JPEG or PNG images are accepted");
        }

        try {
            byte[] content = file.getBytes();
            if (!isValidImage(content, imageType.format())) {
                throw new BusinessException("INVALID_IMAGE", "The uploaded file is not a valid image");
            }
            Files.createDirectories(coverDirectory);
            String filename = UUID.randomUUID() + imageType.extension();
            Files.write(coverDirectory.resolve(filename), content,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return "/uploads/covers/" + filename;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save the cover image", exception);
        }
    }

    public Path getCoverDirectory() {
        return coverDirectory;
    }

    private boolean isValidImage(byte[] content, String expectedFormat) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (input == null) {
                return false;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return false;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                if (!expectedFormat.equalsIgnoreCase(reader.getFormatName())) {
                    return false;
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 10_000 || height > 10_000
                        || (long) width * height > MAX_IMAGE_PIXELS) {
                    return false;
                }
                return reader.read(0) != null;
            } finally {
                reader.dispose();
            }
        }
    }

    private record ImageType(String extension, String format) {}
}
