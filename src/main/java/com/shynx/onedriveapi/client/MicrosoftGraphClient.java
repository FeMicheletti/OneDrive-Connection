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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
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
	private final HttpClient httpClient;private static final Logger log = LoggerFactory.getLogger(MicrosoftGraphClient.class);
	private static final int MAX_ERROR_BODY_SIZE = 16 * 1024;

	public MicrosoftGraphClient(MicrosoftTokenService tokenService, MicrosoftGraphProperties properties, RestClient.Builder restClientBuilder) {
		this.tokenService = tokenService;
		this.properties = properties;

		this.restClient = restClientBuilder.baseUrl(GRAPH_BASE_URL).build();

		this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(15)).build();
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

		OneDriveFileResponse metadata = getFile(normalizedPath);

		URI graphContentUri = URI.create(GRAPH_BASE_URL + "/me/drive/root:/" + encodedPath + ":/content");

		String clientRequestId = UUID.randomUUID().toString();

		HttpRequest graphRequest = HttpRequest.newBuilder()
			.uri(graphContentUri)
			.timeout(Duration.ofMinutes(2))
			.header(HttpHeaders.AUTHORIZATION, bearerToken())
			.header("client-request-id", clientRequestId)
			.GET()
			.build();

		try {
			HttpResponse<InputStream> graphResponse = httpClient.send(graphRequest, HttpResponse.BodyHandlers.ofInputStream());

			int status = graphResponse.statusCode();

			log.info("Graph content response: status={}, hasLocation={}, clientRequestId={}", status, graphResponse.headers().firstValue(HttpHeaders.LOCATION).isPresent(), clientRequestId);

			String graphRequestId = graphResponse.headers().firstValue("request-id").orElse("não informado");
			String graphResponseDate = graphResponse.headers().firstValue(HttpHeaders.DATE).orElse("não informado");

			String contentType = metadata.file() != null && metadata.file().mimeType() != null ? metadata.file().mimeType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;

			long contentLength = metadata.size() != null ? metadata.size() : -1L;

			/*
			* Em alguns casos, o Graph já devolve diretamente
			* o conteúdo do arquivo com status 200.
			*/
			if (status >= 200 && status < 300) return new OneDriveDownload(graphResponse.body(), metadata.name(), contentType, contentLength);

			/*
			* Fluxo documentado: o Graph devolve redirect
			* para uma URL temporária pré-autenticada.
			*/
			if (status >= 300 && status < 400) {
				String location = graphResponse.headers().firstValue(HttpHeaders.LOCATION).orElseThrow(() -> new IllegalStateException("A Microsoft não retornou a URL temporária do arquivo."));

				graphResponse.body().close();

				HttpRequest fileRequest = HttpRequest.newBuilder()
					.uri(URI.create(location))
					.timeout(Duration.ofMinutes(2))
					.header(HttpHeaders.USER_AGENT, "Mozilla/5.0 OneDriveStorageApi/1.0")
					.header(HttpHeaders.ACCEPT, "*/*")
					.GET()
					.build();

				HttpResponse<InputStream> fileResponse = httpClient.send(
					fileRequest,
					HttpResponse.BodyHandlers.ofInputStream()
				);

				int fileStatus = fileResponse.statusCode();

				if (fileStatus < 200 || fileStatus >= 300) {
					URI redirectUri = URI.create(location);

					String responseBody = readErrorBody(fileResponse.body());

					String contentTypeHeader = fileResponse.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse("não informado");
					String wwwAuthenticate = fileResponse.headers().firstValue(HttpHeaders.WWW_AUTHENTICATE).orElse("não informado");
					String server = fileResponse.headers().firstValue(HttpHeaders.SERVER).orElse("não informado");
					String responseDate = fileResponse.headers().firstValue(HttpHeaders.DATE).orElse("não informado");
					String xMsRequestId = fileResponse.headers().firstValue("x-ms-request-id").orElse("não informado");
					String xMsEdgeRef = fileResponse.headers().firstValue("x-msedge-ref").orElse("não informado");

					log.error(
						"""
						OneDrive preauthenticated download failed:
						status={}
						redirectHost={}
						clientRequestId={}
						graphRequestId={}
						graphResponseDate={}
						responseDate={}
						contentType={}
						server={}
						wwwAuthenticate={}
						xMsRequestId={}
						xMsEdgeRef={}
						responseBody={}
						""",
						fileStatus, redirectUri.getHost(), clientRequestId, graphRequestId, graphResponseDate, responseDate, contentTypeHeader, server, wwwAuthenticate, xMsRequestId, xMsEdgeRef, responseBody
					);

					throw new IllegalStateException("A Microsoft recusou o download do arquivo. " + "Status: " + fileStatus + ". Referência: " + clientRequestId);
				}

				return new OneDriveDownload(fileResponse.body(), metadata.name(), contentType, contentLength);
			}
			graphResponse.body().close();

			throw new IllegalStateException("A Microsoft não retornou o arquivo. Status: " + status);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();

			throw new IllegalStateException("O download do arquivo foi interrompido.", exception);
		} catch (IOException exception) {
			throw new IllegalStateException("Não foi possível baixar o arquivo do OneDrive.", exception);
		}
	}

	private String readErrorBody(InputStream inputStream) {
		try (inputStream) {
			byte[] bytes = inputStream.readNBytes(MAX_ERROR_BODY_SIZE);

			String body = new String(bytes, StandardCharsets.UTF_8);

			return body.replaceAll("[\\r\\n]+", " ").trim();
		} catch (IOException exception) {
			return "Não foi possível ler o corpo da resposta: " + exception.getMessage();
		}
	}
}