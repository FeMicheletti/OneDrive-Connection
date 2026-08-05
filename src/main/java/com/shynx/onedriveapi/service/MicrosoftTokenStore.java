package com.shynx.onedriveapi.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shynx.onedriveapi.config.MicrosoftGraphProperties;
import com.shynx.onedriveapi.model.MicrosoftStoredToken;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

@Component
public class MicrosoftTokenStore {
    private final ObjectMapper objectMapper;
    private final Path tokenFile;

    public MicrosoftTokenStore(ObjectMapper objectMapper, MicrosoftGraphProperties properties) {
        this.objectMapper = objectMapper;
        this.tokenFile = Path.of(properties.tokenFile()).toAbsolutePath().normalize();
    }

    public synchronized void save(MicrosoftStoredToken token) {
        try {
            Path parent = tokenFile.getParent();

            if (parent != null) Files.createDirectories(parent);

            Path temporaryFile = tokenFile.resolveSibling(tokenFile.getFileName() + ".tmp");

            try (var outputStream = Files.newOutputStream(temporaryFile, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                objectMapper.writeValue(outputStream, token);
            }

            try {
                Files.move(temporaryFile, tokenFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException exception) {
                // Alguns sistemas de arquivos não suportam ATOMIC_MOVE.
                Files.move(temporaryFile, tokenFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível salvar os tokens da Microsoft.", exception);
        }
    }

    public synchronized MicrosoftStoredToken load() {
        if (!Files.exists(tokenFile)) throw new IllegalStateException("A conta Microsoft ainda não foi conectada.");

        try {
            return objectMapper.readValue(tokenFile.toFile(), MicrosoftStoredToken.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível carregar os tokens da Microsoft.", exception);
        }
    }

    public boolean exists() {
        return Files.exists(tokenFile);
    }
}