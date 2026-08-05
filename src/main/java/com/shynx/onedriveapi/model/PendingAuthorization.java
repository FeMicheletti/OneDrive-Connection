package com.shynx.onedriveapi.model;

import java.time.Instant;

public record PendingAuthorization(String codeVerifier, Instant expiresAt ) {
    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}