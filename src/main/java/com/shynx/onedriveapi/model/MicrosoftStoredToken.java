package com.shynx.onedriveapi.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MicrosoftStoredToken(
	@JsonProperty("token_type")
	String tokenType,

	@JsonProperty("scope")
	String scope,

	@JsonProperty("access_token")
	String accessToken,

	@JsonProperty("refresh_token")
	String refreshToken,

	@JsonProperty("expires_at")
	Instant expiresAt
) {
    public boolean isExpired() {
        return expiresAt == null || Instant.now().plusSeconds(60).isAfter(expiresAt);
    }
}