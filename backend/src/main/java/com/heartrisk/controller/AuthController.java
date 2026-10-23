package com.heartrisk.controller;

import com.heartrisk.dto.AuthRequest;
import com.heartrisk.dto.AuthResponse;
import com.heartrisk.dto.RegisterRequest;
import com.heartrisk.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/demo-login")
    public ResponseEntity<AuthResponse> demoLogin(@RequestBody(required = false) Map<String, String> body) {
        String role = (body != null && "ADMIN".equalsIgnoreCase(body.get("role"))) ? "ADMIN" : "USER";
        AuthRequest demoAuth;
        if ("ADMIN".equals(role)) {
            demoAuth = new AuthRequest("admin@heartrisk.com", "Admin@12345");
        } else {
            demoAuth = new AuthRequest("user@heartrisk.com", "User@12345");
        }
        AuthResponse response = authService.login(demoAuth);
        return ResponseEntity.ok(response);
    }
}
