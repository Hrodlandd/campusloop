package com.hrodland.campusloop.config;

import com.hrodland.campusloop.service.ListingImageStorage;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ListingImageConfiguration implements WebMvcConfigurer {
    private final ListingImageStorage imageStorage;

    public ListingImageConfiguration(ListingImageStorage imageStorage) {
        this.imageStorage = imageStorage;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(imageStorage.getLocation().toUri().toString())
                .setCachePeriod(3600);
    }
}
