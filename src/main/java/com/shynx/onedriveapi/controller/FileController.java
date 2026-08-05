package com.shynx.onedriveapi.controller;

import com.shynx.onedriveapi.dto.OneDriveFileResponse;
import com.shynx.onedriveapi.model.OneDriveDownload;
import com.shynx.onedriveapi.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/files")
@Tag(name = "Files", description = "Endpoints for file management using OneDrive storage")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @GetMapping
    @Operation(summary = "Obter metadados e URL de download de um arquivo")
    public ResponseEntity<OneDriveFileResponse> getFile(@RequestParam String path) {
        return ResponseEntity.ok(fileService.getFile(path));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Enviar um arquivo para o OneDrive")
	@SecurityRequirement(name = "ApiKeyAuth")
    public ResponseEntity<OneDriveFileResponse> uploadFile(@RequestParam("file") MultipartFile file, @RequestParam("path") String path) {
        OneDriveFileResponse response = fileService.uploadFile(file, path);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping
    @Operation(summary = "Excluir um arquivo do OneDrive")
	@SecurityRequirement(name = "ApiKeyAuth")
    public ResponseEntity<Void> deleteFile(@RequestParam String path) {
        fileService.deleteFile(path);

        return ResponseEntity.noContent().build();
    }

	@GetMapping("/content")
	@Operation(summary = "Retornar diretamente o conteúdo de um arquivo")
	public ResponseEntity<StreamingResponseBody> downloadFile(@RequestParam String path) {
		OneDriveDownload download = fileService.downloadFile(path);

		StreamingResponseBody responseBody = outputStream -> {
			try (var inputStream = download.inputStream()) {
				inputStream.transferTo(outputStream);
				outputStream.flush();
			}
		};

		ResponseEntity.BodyBuilder response = ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(download.contentType()))
			.cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
			.header(
				HttpHeaders.CONTENT_DISPOSITION,
				ContentDisposition
					.inline()
					.filename(
							download.filename(),
							StandardCharsets.UTF_8
					)
					.build()
					.toString()
			);

		if (download.contentLength() >= 0) response.contentLength(download.contentLength());

		return response.body(responseBody);
	}
}