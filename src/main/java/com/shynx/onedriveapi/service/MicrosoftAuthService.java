package com.shynx.onedriveapi.service;

import com.shynx.onedriveapi.config.MicrosoftGraphProperties;
import com.shynx.onedriveapi.dto.MicrosoftTokenResponse;
import com.shynx.onedriveapi.model.MicrosoftStoredToken;
import com.shynx.onedriveapi.model.PendingAuthorization;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MicrosoftAuthService {
    private static final Duration AUTHORIZATION_EXPIRATION = Duration.ofMinutes(10);

    private static final String SCOPES = "offline_access Files.ReadWrite User.Read";

    private final MicrosoftGraphProperties properties;
    private final MicrosoftTokenStore tokenStore;
    private final RestClient restClient;
    private final SecureRandom secureRandom = new SecureRandom();

    private final Map<String, PendingAuthorization> pendingAuthorizations = new ConcurrentHashMap<>();

    public MicrosoftAuthService(MicrosoftGraphProperties properties, MicrosoftTokenStore tokenStore, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.tokenStore = tokenStore;
        this.restClient = restClientBuilder.build();
    }

    public URI createAuthorizationUri() {
        removeExpiredAuthorizations();

        String state = generateSecureValue(32);
        String codeVerifier = generateSecureValue(64);
        String codeChallenge = createCodeChallenge(codeVerifier);

        pendingAuthorizations.put(
			state,
			new PendingAuthorization(codeVerifier, Instant.now().plus(AUTHORIZATION_EXPIRATION))
        );

        return UriComponentsBuilder
			.fromUriString(authorizeEndpoint())
			.queryParam("client_id", properties.clientId())
			.queryParam("response_type", "code")
			.queryParam("redirect_uri", properties.redirectUri())
			.queryParam("response_mode", "query")
			.queryParam("scope", SCOPES)
			.queryParam("state", state)
			.queryParam("code_challenge", codeChallenge)
			.queryParam("code_challenge_method", "S256")
			.build()
			.encode()
			.toUri();
    }

    public void handleCallback(String code, String state) {
        PendingAuthorization pendingAuthorization = pendingAuthorizations.remove(state);

        if (pendingAuthorization == null) throw new IllegalArgumentException("Estado OAuth inválido ou já utilizado.");

        if (pendingAuthorization.isExpired()) throw new IllegalArgumentException("A autorização Microsoft expirou. Inicie o login novamente.");

        MicrosoftTokenResponse tokenResponse = exchangeCodeForTokens(code, pendingAuthorization.codeVerifier());

        if (tokenResponse == null || tokenResponse.accessToken() == null || tokenResponse.refreshToken() == null) {
            throw new IllegalStateException("A Microsoft não retornou os tokens esperados.");
        }

        MicrosoftStoredToken storedToken = new MicrosoftStoredToken(tokenResponse.tokenType(), tokenResponse.scope(), tokenResponse.accessToken(), tokenResponse.refreshToken(), Instant.now().plusSeconds(tokenResponse.expiresIn()));

		tokenStore.save(storedToken);
    }

    public boolean isConnected() {
        return tokenStore.exists();
    }

    private MicrosoftTokenResponse exchangeCodeForTokens(String code, String codeVerifier) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();

        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", properties.redirectUri());
        form.add("scope", SCOPES);
        form.add("code_verifier", codeVerifier);

        return restClient
			.post()
			.uri(tokenEndpoint())
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.body(form)
			.retrieve()
			.body(MicrosoftTokenResponse.class);
    }

    private String authorizeEndpoint() {
        return "https://login.microsoftonline.com/" + properties.tenantId() + "/oauth2/v2.0/authorize";
    }

    private String tokenEndpoint() {
        return "https://login.microsoftonline.com/" + properties.tenantId() + "/oauth2/v2.0/token";
    }

    private String generateSecureValue(int numberOfBytes) {
        byte[] bytes = new byte[numberOfBytes];
        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String createCodeChallenge(String codeVerifier) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));

            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível.", exception);
        }
    }

    private void removeExpiredAuthorizations() {
        pendingAuthorizations.entrySet().removeIf(entry -> entry.getValue().isExpired());
    }
}
