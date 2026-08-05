package com.shynx.onedriveapi.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OneDriveFileResponse(
	String id,
	String name,
	Long size,
	String webUrl,
	FileInfo file,
	ParentReference parentReference,

	@JsonProperty("@microsoft.graph.downloadUrl")
	String downloadUrl
) {
    public record FileInfo(String mimeType) {
    }

    public record ParentReference(String driveId, String driveType, String path) {
    }
}