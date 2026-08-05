package com.shynx.onedriveapi.client;

import com.shynx.onedriveapi.dto.OneDriveInfoResponse;
import com.shynx.onedriveapi.service.MicrosoftTokenService;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class MicrosoftGraphClient {

    private static final String GRAPH_BASE_URL = "https://graph.microsoft.com/v1.0";

    private final MicrosoftTokenService tokenService;
    private final RestClient restClient;

    public MicrosoftGraphClient(MicrosoftTokenService tokenService, RestClient.Builder restClientBuilder) {
        this.tokenService = tokenService;

        this.restClient = restClientBuilder.baseUrl(GRAPH_BASE_URL).build();
    }

    public OneDriveInfoResponse getDriveInfo() {
        String accessToken =tokenService.getValidAccessToken();

        OneDriveInfoResponse response = restClient
			.get()
			.uri("/me/drive")
			.header(
					HttpHeaders.AUTHORIZATION,
					"Bearer " + accessToken
			)
			.retrieve()
			.body(OneDriveInfoResponse.class);

        if (response == null) throw new IllegalStateException("A Microsoft retornou uma resposta vazia.");

        return response;
    }
}