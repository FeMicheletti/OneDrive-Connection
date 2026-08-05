package com.shynx.onedriveapi.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shynx.onedriveapi.config.StorageSecurityProperties;
import com.shynx.onedriveapi.dto.ErrorResponse;
import com.shynx.onedriveapi.util.SecureStringUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;

@Component
public class ApiKeyFilter extends OncePerRequestFilter {

    private static final String API_KEY_HEADER = "X-API-Key";

    private final StorageSecurityProperties properties;
    private final ObjectMapper objectMapper;

    public ApiKeyFilter(StorageSecurityProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        if (!requiresAuthentication(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        String receivedApiKey = request.getHeader(API_KEY_HEADER);

        if (!SecureStringUtils.constantTimeEquals(properties.apiKey(), receivedApiKey)) {
            writeUnauthorizedResponse(response);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean requiresAuthentication(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (HttpMethod.OPTIONS.matches(method)) return false;

        if (path.startsWith("/api/v1/auth/microsoft")) {
            /*
             * O callback precisa permanecer acessível à Microsoft.
             * A proteção do callback é feita pelo state OAuth.
             */
            return !path.equals("/api/v1/auth/microsoft/callback");
        }

        if (path.equals("/docs") || path.startsWith("/docs/") || path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs")) return false;

        if (path.equals("/api/v1/files")) return HttpMethod.POST.matches(method) || HttpMethod.DELETE.matches(method);

        return false;
    }

    private void writeUnauthorizedResponse(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        ErrorResponse error = new ErrorResponse(HttpStatus.UNAUTHORIZED.value(), "Unauthorized", "API key ausente ou inválida.", LocalDateTime.now());

        objectMapper.writeValue(response.getOutputStream(), error);
    }
}