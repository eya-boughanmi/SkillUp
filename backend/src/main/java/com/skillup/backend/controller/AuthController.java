package com.skillup.backend.controller;

import com.skillup.backend.dto.AuthResponse;
import com.skillup.backend.dto.LoginRequest;
import com.skillup.backend.dto.RegisterCandidateRequest;
import com.skillup.backend.dto.RegisterRecruiterRequest;
import com.skillup.backend.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * POST /api/auth/register/candidate   (JSON)
 * POST /api/auth/register/recruiter   (form-data + fichier PDF)
 * POST /api/auth/login                (JSON) -> renvoie un JWT
 * GET  /api/auth/me                   (JWT)
 * POST /api/auth/password             (JWT)
 * CORS : configuré globalement dans SecurityConfig.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register/candidate")
    public ResponseEntity<AuthResponse> registerCandidate(@RequestBody RegisterCandidateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerCandidate(request));
    }

    @PostMapping(value = "/register/recruiter", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AuthResponse> registerRecruiter(
            @ModelAttribute RegisterRecruiterRequest request,
            @RequestParam("document") MultipartFile document) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerRecruiter(request, document));
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public AuthResponse me() {
        return authService.me();
    }

    public record PasswordChange(String currentPassword, String newPassword, String confirmPassword) {
    }

    @PostMapping("/password")
    public Map<String, String> changePassword(@RequestBody PasswordChange body) {
        authService.changePassword(body.currentPassword(), body.newPassword(), body.confirmPassword());
        return Map.of("message", "Mot de passe modifié.");
    }
}
