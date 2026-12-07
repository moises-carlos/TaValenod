package com.ursia.tavalendo.modules.auth.controller;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.modules.auth.dto.CadastroRequestDTO;
import com.ursia.tavalendo.modules.auth.dto.LoginRequestDTO;
import com.ursia.tavalendo.modules.auth.dto.LoginResponseDTO;
import com.ursia.tavalendo.modules.auth.dto.RefreshRequestDTO;
import com.ursia.tavalendo.modules.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST responsável pelos endpoints de autenticação (/api/v1/auth).
 * Rotas públicas: login, refresh de token e cadastro de estabelecimento.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<RespostaApi<LoginResponseDTO>> login(
            @Valid @RequestBody LoginRequestDTO dto
    ) {
        LoginResponseDTO resposta = authService.login(dto);
        return ResponseEntity.ok(RespostaApi.sucesso(resposta, "Login realizado com sucesso."));
    }

    @PostMapping("/cadastro")
    public ResponseEntity<RespostaApi<LoginResponseDTO>> cadastrar(
            @Valid @RequestBody CadastroRequestDTO dto
    ) {
        LoginResponseDTO resposta = authService.cadastrar(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RespostaApi.criado(resposta, "Cadastro realizado com sucesso."));
    }

    @PostMapping("/refresh")
    public ResponseEntity<RespostaApi<LoginResponseDTO>> refresh(
            @Valid @RequestBody RefreshRequestDTO dto
    ) {
        LoginResponseDTO resposta = authService.refresh(dto);
        return ResponseEntity.ok(RespostaApi.sucesso(resposta, "Token renovado com sucesso."));
    }
}