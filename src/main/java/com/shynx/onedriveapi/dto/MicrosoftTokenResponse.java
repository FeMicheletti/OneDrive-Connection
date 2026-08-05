package com.shynx.onedriveapi.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MicrosoftTokenResponse(
    @JsonProperty("token_type")
    String tokenType,

    @JsonProperty("scope")
    String scope,

    @JsonProperty("expires_in")
    long expiresIn,

    @JsonProperty("access_token")
    String accessToken,

    @JsonProperty("refresh_token")
    String refreshToken
) { }