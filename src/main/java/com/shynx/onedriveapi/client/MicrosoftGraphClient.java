package com.shynx.onedriveapi.client;

import com.shynx.onedriveapi.config.MicrosoftGraphProperties;
import com.shynx.onedriveapi.dto.OneDriveFileResponse;
import com.shynx.onedriveapi.dto.OneDriveInfoResponse;
import com.shynx.onedriveapi.model.OneDriveDownload;
import com.shynx.onedriveapi.service.MicrosoftTokenService;
import com.shynx.onedriveapi.util.OneDrivePathUtils;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class MicrosoftGraphClient {

    private static final String GRAPH_BASE_URL = "https://graph.microsoft.com/v1.0";

    private final MicrosoftTokenService tokenService;
    private final RestClient restClient;
	private final MicrosoftGraphProperties properties;
	private final HttpClient httpClient;

	public MicrosoftGraphClient(MicrosoftTokenService tokenService, MicrosoftGraphProperties properties, RestClient.Builder restClientBuilder) {
		this.tokenService = tokenService;
		this.properties = properties;

		this.restClient = restClientBuilder.baseUrl(GRAPH_BASE_URL).build();

		this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build();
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

	public OneDriveFileResponse upload(MultipartFile multipartFile, String path) {
        try {
            String encodedPath = resolveEncodedPath(path);

            InputStreamResource resource = new InputStreamResource(multipartFile.getInputStream()) {
                @Override
                public long contentLength() {
                    return multipartFile.getSize();
                }

                @Override
                public String getFilename() {
                    return multipartFile.getOriginalFilename();
                }
            };

            OneDriveFileResponse response = restClient
				.put()
				.uri("/me/drive/root:/{path}:/content", encodedPath)
				.header(HttpHeaders.AUTHORIZATION, bearerToken())
				.contentType(resolveContentType(multipartFile))
				.contentLength(multipartFile.getSize())
				.body(resource)
				.retrieve()
				.body(OneDriveFileResponse.class);

            if (response == null) throw new IllegalStateException("A Microsoft retornou uma resposta vazia no upload.");

            return response;
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível ler o arquivo enviado.", exception);
        }
    }

    public OneDriveFileResponse getFile(String path) {
        String encodedPath = resolveEncodedPath(path);

        OneDriveFileResponse response = restClient
			.get()
			.uri(uriBuilder -> uriBuilder
				.path("/me/drive/root:/{path}:")
				.queryParam("$select", "id,name,size,webUrl,file,parentReference,@microsoft.graph.downloadUrl")
				.build(encodedPath)
			)
			.header(HttpHeaders.AUTHORIZATION, bearerToken())
			.retrieve()
			.body(OneDriveFileResponse.class);

        if (response == null) throw new IllegalStateException("A Microsoft retornou uma resposta vazia.");

        return response;
    }

    public void delete(String path) {
        String encodedPath = resolveEncodedPath(path);

        restClient
			.delete()
			.uri("/me/drive/root:/{path}:", encodedPath)
			.header(HttpHeaders.AUTHORIZATION,bearerToken())
			.retrieve()
			.toBodilessEntity();
    }

    private String bearerToken() {
        return "Bearer " + tokenService.getValidAccessToken();
    }

    private MediaType resolveContentType(MultipartFile file) {
        String contentType = file.getContentType();

        if (contentType == null || contentType.isBlank()) return MediaType.APPLICATION_OCTET_STREAM;

        try {
            return MediaType.parseMediaType(contentType);
        } catch (IllegalArgumentException exception) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

	private String resolveEncodedPath(String path) {
		String completePath = OneDrivePathUtils.resolveInsideRoot(properties.rootFolder(), path);

		return OneDrivePathUtils.encode(completePath);
	}

	public OneDriveDownload download(String path) {
		String normalizedPath = OneDrivePathUtils.normalize(path);
		String encodedPath = resolveEncodedPath(normalizedPath);

		/*
		* Buscamos os metadados para devolver nome, MIME type e tamanho
		* corretos na resposta da nossa própria API.
		*/
		OneDriveFileResponse metadata = getFile(normalizedPath);

		URI downloadUri = URI.create(GRAPH_BASE_URL + "/me/drive/root:/" + encodedPath + ":/content");

		HttpRequest request = HttpRequest.newBuilder()
			.uri(downloadUri)
			.timeout(Duration.ofMinutes(2))
			.header(HttpHeaders.AUTHORIZATION, bearerToken())
			.GET()
			.build();

		try {
			HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());

			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				response.body().close();

				throw new IllegalStateException("A Microsoft não retornou o arquivo. Status: " + response.statusCode());
			}

			String contentType = metadata.file() != null && metadata.file().mimeType() != null ? metadata.file().mimeType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;

			long contentLength = metadata.size() != null ? metadata.size() : -1L;

			return new OneDriveDownload(
				response.body(),
				metadata.name(),
				contentType,
				contentLength
			);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();

			throw new IllegalStateException("O download do arquivo foi interrompido.", exception);
		} catch (IOException exception) {
			throw new IllegalStateException("Não foi possível baixar o arquivo do OneDrive.", exception);
		}
	}
}