package com.shynx.onedriveapi.service;

import com.shynx.onedriveapi.client.MicrosoftGraphClient;
import com.shynx.onedriveapi.dto.OneDriveFileResponse;
import com.shynx.onedriveapi.model.OneDriveDownload;
import com.shynx.onedriveapi.util.OneDrivePathUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileService {

    private final MicrosoftGraphClient graphClient;

    public FileService(MicrosoftGraphClient graphClient) {
        this.graphClient = graphClient;
    }

    public OneDriveFileResponse getFile(String path) {
        return graphClient.getFile(OneDrivePathUtils.normalize(path));
    }

    public OneDriveFileResponse uploadFile(MultipartFile file, String path) {
        validateFile(file);

        return graphClient.upload(file, OneDrivePathUtils.normalize(path));
    }

    public void deleteFile(String path) {
        graphClient.delete(OneDrivePathUtils.normalize(path));
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("O arquivo é obrigatório e não pode estar vazio.");

        if (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()) {
            throw new IllegalArgumentException("O arquivo precisa possuir um nome.");
        }
    }

	public OneDriveDownload downloadFile(String path) {
		return graphClient.download(OneDrivePathUtils.normalize(path));
	}
}