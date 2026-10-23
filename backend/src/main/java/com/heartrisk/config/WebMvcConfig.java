package com.heartrisk.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Serve static resources from classpath:/static/ and root frontend folder if present
        File frontendDir = new File("frontend");
        String frontendPath = frontendDir.exists() ? "file:" + frontendDir.getAbsolutePath() + "/" : "classpath:/static/";

        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/", frontendPath)
                .setCachePeriod(0); // Cache disabled for development
    }
}
