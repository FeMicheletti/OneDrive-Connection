package com.shynx.onedriveapi.service;

import com.shynx.onedriveapi.config.MicrosoftGraphProperties;
import com.shynx.onedriveapi.dto.MicrosoftTokenResponse;
import com.shynx.onedriveapi.model.MicrosoftStoredToken;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Instant;

@Service
public class MicrosoftTokenService {
    private static final String SCOPES = "offline_access Files.ReadWrite User.Read";

    private final MicrosoftGraphProperties properties;
    private final MicrosoftTokenStore tokenStore;
    private final RestClient restClient;

    public MicrosoftTokenService(MicrosoftGraphProperties properties, MicrosoftTokenStore tokenStore, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.tokenStore = tokenStore;
        this.restClient = restClientBuilder.build();
    }

    public synchronized String getValidAccessToken() {
        MicrosoftStoredToken storedToken = tokenStore.load();

        if (!storedToken.isExpired()) return storedToken.accessToken();

        MicrosoftStoredToken refreshedToken = refresh(storedToken);

        tokenStore.save(refreshedToken);

        return refreshedToken.accessToken();
    }

    private MicrosoftStoredToken refresh(MicrosoftStoredToken currentToken) {
        if (currentToken.refreshToken() == null || currentToken.refreshToken().isBlank()) {
            throw new IllegalStateException("Refresh token não encontrado. Conecte novamente a conta Microsoft.");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();

        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", currentToken.refreshToken());
        form.add("scope", SCOPES);

        MicrosoftTokenResponse response = restClient
			.post()
			.uri(tokenEndpoint())
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.body(form)
			.retrieve()
			.body(MicrosoftTokenResponse.class);

        if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
            throw new IllegalStateException("A Microsoft não retornou um novo access token.");
        }

        String refreshToken = response.refreshToken() != null && !response.refreshToken().isBlank() ? response.refreshToken() : currentToken.refreshToken();

        return new MicrosoftStoredToken(
			response.tokenType(),
			response.scope(),
			response.accessToken(),
			refreshToken,
			Instant.now().plusSeconds(response.expiresIn())
        );
    }

    private String tokenEndpoint() {
        return "https://login.microsoftonline.com/" + properties.tenantId() + "/oauth2/v2.0/token";
    }
}