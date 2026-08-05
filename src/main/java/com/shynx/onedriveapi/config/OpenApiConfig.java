package com.shynx.onedriveapi.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "ApiKeyAuth";

    private final OpenApiProperties properties;

    public OpenApiConfig(OpenApiProperties properties) {
        this.properties = properties;
    }

    @Bean
    public OpenAPI customOpenApi() {
        Server server = new Server();
        server.setUrl(properties.serverUrl());
        server.setDescription("API server");

        return new OpenAPI()
			.info(new Info().title("OneDrive Storage API").version("1.0.0"))
			.servers(List.of(server))
			.components(
				new Components()
					.addSecuritySchemes(
						SECURITY_SCHEME_NAME,
						new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name("X-API-Key")
					)
			);
    }
}