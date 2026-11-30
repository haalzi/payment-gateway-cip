package com.collega.paymentgateway.controller;

import com.collega.paymentgateway.dto.TokenRequest;
import com.collega.paymentgateway.dto.TokenResponse;
import com.collega.paymentgateway.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JwtService jwtService;

    public AuthController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @PostMapping("/token")
    public ResponseEntity<TokenResponse> token(@Valid @RequestBody TokenRequest request) {
        String accessToken = jwtService.issueToken(request.username(), request.account());
        return ResponseEntity.ok(new TokenResponse(accessToken, "Bearer", jwtService.tokenTtlSeconds()));
    }
}
