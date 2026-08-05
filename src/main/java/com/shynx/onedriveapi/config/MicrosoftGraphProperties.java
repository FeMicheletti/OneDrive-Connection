package com.shynx.onedriveapi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "microsoft.graph")
public record MicrosoftGraphProperties(
	String clientId,
	String clientSecret,
	String tenantId,
	String redirectUri,
	String tokenFile,
	String rootFolder
) { }