package com.shynx.onedriveapi.model;

import java.io.InputStream;

public record OneDriveDownload(
	InputStream inputStream,
	String filename,
	String contentType,
	long contentLength
) { }