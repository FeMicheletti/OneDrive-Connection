package com.shynx.onedriveapi.controller;

import com.shynx.onedriveapi.dto.MicrosoftConnectionResponse;
import com.shynx.onedriveapi.service.MicrosoftAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/auth/microsoft")
@Tag(name = "Microsoft Authentication", description = "Conexão da API com uma conta pessoal Microsoft")

public class MicrosoftAuthController {
    private final MicrosoftAuthService microsoftAuthService;

    public MicrosoftAuthController(MicrosoftAuthService microsoftAuthService) {
        this.microsoftAuthService = microsoftAuthService;
    }

    @GetMapping
    @Operation(summary = "Iniciar autorização da conta Microsoft")
    public ResponseEntity<Void> authorize() {
        URI authorizationUri = microsoftAuthService.createAuthorizationUri();

        return ResponseEntity
			.status(302)
			.header(HttpHeaders.LOCATION, authorizationUri.toString())
			.build();
    }

    @GetMapping("/callback")
    @Operation(summary = "Receber callback OAuth da Microsoft", hidden = true)
    public ResponseEntity<MicrosoftConnectionResponse> callback(@RequestParam String code, @RequestParam String state) {
        microsoftAuthService.handleCallback(code, state);

        return ResponseEntity.ok(new MicrosoftConnectionResponse(true, "Conta Microsoft conectada com sucesso."));
    }

    @GetMapping("/status")
    @Operation(summary = "Verificar se a conta Microsoft está conectada")
    public ResponseEntity<MicrosoftConnectionResponse> status() {
        boolean connected = microsoftAuthService.isConnected();
		String message = connected ? "Conta Microsoft conectada." : "Conta Microsoft ainda não conectada.";

        return ResponseEntity.ok(new MicrosoftConnectionResponse(connected, message));
    }
}