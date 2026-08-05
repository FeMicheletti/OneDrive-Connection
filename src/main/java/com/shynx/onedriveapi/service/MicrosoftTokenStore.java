package com.shynx.onedriveapi.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shynx.onedriveapi.config.MicrosoftGraphProperties;
import com.shynx.onedriveapi.dto.MicrosoftTokenResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@Component
public class MicrosoftTokenStore {
    private final ObjectMapper objectMapper;
    private final Path tokenFile;

    public MicrosoftTokenStore(ObjectMapper objectMapper, MicrosoftGraphProperties properties) {
        this.objectMapper = objectMapper;
        this.tokenFile = Path.of(properties.tokenFile()).toAbsolutePath().normalize();
    }

    public synchronized void save(MicrosoftTokenResponse tokenResponse) {
        try {
            Path parent = tokenFile.getParent();

            if (parent != null) Files.createDirectories(parent);

            Path temporaryFile = tokenFile.resolveSibling(
                tokenFile.getFileName() + ".tmp"
            );

            objectMapper.writeValue(temporaryFile.toFile(), tokenResponse);

            Files.move(temporaryFile, tokenFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível salvar os tokens da Microsoft.", exception);
        }
    }

    public synchronized MicrosoftTokenResponse load() {
        if (!Files.exists(tokenFile)) throw new IllegalStateException("A conta Microsoft ainda não foi conectada.");

        try {
            return objectMapper.readValue(tokenFile.toFile(), MicrosoftTokenResponse.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível carregar os tokens da Microsoft.", exception);
        }
    }

    public boolean exists() {
        return Files.exists(tokenFile);
    }
}