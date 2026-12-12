package com.bookstore.service;

import com.bookstore.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileStorageServiceTest {

    @TempDir
    Path tempDirectory;

    @Test
    void rejectsUnsupportedContentType() {
        FileStorageService service = new FileStorageService(tempDirectory.toString());
        MockMultipartFile file = new MockMultipartFile("coverImage", "cover.gif", "image/gif", new byte[]{1, 2, 3});

        assertThrows(BusinessException.class, () -> service.storeCover(file));
    }

    @Test
    void storesValidatedPngUnderGeneratedName() throws IOException {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        FileStorageService service = new FileStorageService(tempDirectory.toString());
        MockMultipartFile file = new MockMultipartFile("coverImage", "cover.png", "image/png", bytes.toByteArray());

        String url = service.storeCover(file);

        assertNotNull(url);
        assertTrue(url.matches("/uploads/covers/[0-9a-f-]+\\.png"));
        assertTrue(Files.exists(tempDirectory.resolve(url.substring(url.lastIndexOf('/') + 1))));
    }
}
