package com.codecrew.smartwater.auth.controller;

import com.codecrew.smartwater.auth.dto.request.GoogleLoginRequest;
import com.codecrew.smartwater.auth.dto.request.LoginRequest;
import com.codecrew.smartwater.auth.dto.request.RegisterRequest;
import com.codecrew.smartwater.auth.dto.request.ResetPasswordRequest;
import com.codecrew.smartwater.auth.dto.response.AuthResponse;
import com.codecrew.smartwater.auth.kafka.AuthEventProducer;
import com.codecrew.smartwater.auth.model.User;
import com.codecrew.smartwater.auth.repository.UserRepository;
import com.codecrew.smartwater.auth.service.AuthService;
import com.codecrew.smartwater.auth.service.RedisTokenService;
import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.event.PasswordResetRequestedEvent;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.common.security.JwtTokenProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Endpoints for registration, login, logout, and password reset")
public class AuthController {

    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(15);

    @Value("${application.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    private final AuthService authService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthEventProducer authEventProducer;
    private final RedisTokenService redisTokenService;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthController(AuthService authService,
                          UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          AuthEventProducer authEventProducer,
                          RedisTokenService redisTokenService,
                          JwtTokenProvider jwtTokenProvider) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authEventProducer = authEventProducer;
        this.redisTokenService = redisTokenService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/login")
    @Operation(summary = "Login user", description = "Authenticates a user and returns a JWT token")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest loginRequest) {
        AuthResponse authResponse = authService.authenticateUser(loginRequest);
        return ResponseEntity.ok(ApiResponse.success("User logged in successfully", authResponse));
    }

    @PostMapping("/register")
    @Operation(summary = "Register user", description = "Registers a new resident user")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest registerRequest) {
        AuthResponse authResponse = authService.registerUser(registerRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully", authResponse));
    }

    @PostMapping("/google")
    @Operation(summary = "Login with Google", description = "Authenticates a user via Google OAuth2 ID Token")
    public ResponseEntity<ApiResponse<AuthResponse>> googleLogin(@Valid @RequestBody GoogleLoginRequest request) {
        AuthResponse authResponse = authService.authenticateWithGoogle(request);
        return ResponseEntity.ok(ApiResponse.success("User authenticated with Google successfully", authResponse));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout user", description = "Blacklists the current JWT in Redis until its natural expiration")
    public ResponseEntity<ApiResponse<String>> logout(HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            throw new ApiException("Authorization Bearer token is required for logout", HttpStatus.BAD_REQUEST);
        }

        String token = authHeader.substring(7).trim();
        if (!jwtTokenProvider.validateToken(token)) {
            throw new ApiException("Invalid or already expired JWT token", HttpStatus.UNAUTHORIZED);
        }

        long remainingMs = jwtTokenProvider.getRemainingExpirationMs(token);
        redisTokenService.blacklistJwt(token, remainingMs);

        return ResponseEntity.ok(ApiResponse.success("Logged out successfully. Token has been invalidated.", null));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset link via email (stored in Redis with 15-min TTL)")
    public ResponseEntity<ApiResponse<String>> forgotPassword(
            @RequestParam(required = false) String email,
            @RequestBody(required = false) Map<String, String> body) {

        String targetEmail = (email != null && !email.isBlank())
                ? email.trim()
                : (body != null && body.get("email") != null ? body.get("email").trim() : null);

        if (targetEmail == null || targetEmail.isBlank()) {
            throw new ApiException("Email address is required", HttpStatus.BAD_REQUEST);
        }

        User user = userRepository.findByEmail(targetEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", targetEmail));

        String token = UUID.randomUUID().toString();
        redisTokenService.storePasswordResetToken(user.getId(), token, RESET_TOKEN_TTL);

        String resetUrl = frontendUrl.replaceAll("/+$", "") + "/reset-password?token=" + token;
        authEventProducer.publishPasswordResetRequested(PasswordResetRequestedEvent.builder()
                .userId(user.getId())
                .firstName(user.getFirstName())
                .email(user.getEmail())
                .resetUrl(resetUrl)
                .build());

        return ResponseEntity.ok(ApiResponse.success("Password reset link sent to your email.", null));
    }

    @Transactional
    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using a valid Redis-backed token")
    public ResponseEntity<ApiResponse<String>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        String trimmedToken = request.getToken().trim();

        Long userId = redisTokenService.getUserIdByResetToken(trimmedToken)
                .orElseThrow(() -> new ApiException(
                        "Invalid or expired reset token. Please request a new reset link.",
                        HttpStatus.BAD_REQUEST
                ));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // One-time use: immediately remove token from Redis
        redisTokenService.deletePasswordResetToken(user.getId(), trimmedToken);

        return ResponseEntity.ok(ApiResponse.success("Password has been reset successfully.", null));
    }
}