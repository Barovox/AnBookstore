package com.bookstore.config;

import com.bookstore.service.FileStorageService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CoverImageResourceConfig implements WebMvcConfigurer {

    private final FileStorageService fileStorage;

    public CoverImageResourceConfig(FileStorageService fileStorage) {
        this.fileStorage = fileStorage;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = fileStorage.getCoverDirectory().toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }
        registry.addResourceHandler("/uploads/covers/**")
                .addResourceLocations(location);
    }
}
