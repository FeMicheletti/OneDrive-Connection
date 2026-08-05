package com.shynx.onedriveapi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "storage.security")
public record StorageSecurityProperties(String apiKey) {
    public StorageSecurityProperties {
        if (apiKey == null || apiKey.isBlank()) throw new IllegalArgumentException("A variável STORAGE_API_KEY é obrigatória.");
    }
}