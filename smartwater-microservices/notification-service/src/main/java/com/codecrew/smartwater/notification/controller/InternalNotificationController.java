package com.codecrew.smartwater.notification.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.notification.dto.internal.AlertEmailRequest;
import com.codecrew.smartwater.notification.dto.internal.PasswordResetEmailRequest;
import com.codecrew.smartwater.notification.service.EmailService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
@RequestMapping("/api/v1/internal/notifications")
public class InternalNotificationController {

    private final EmailService emailService;

    public InternalNotificationController(EmailService emailService) {
        this.emailService = emailService;
    }

    @PostMapping("/alert-email")
    public ResponseEntity<ApiResponse<String>> sendAlertEmail(@Valid @RequestBody AlertEmailRequest request) {
        emailService.sendAlertEmail(
                request.getToEmail(),
                request.getResidentName(),
                request.getSubject(),
                request.getMessageContent()
        );
        return ResponseEntity.ok(ApiResponse.success("Alert email dispatch processed", null));
    }

    @PostMapping("/password-reset-email")
    public ResponseEntity<ApiResponse<String>> sendPasswordResetEmail(
            @Valid @RequestBody PasswordResetEmailRequest request) {
        emailService.sendPasswordResetEmail(
                request.getToEmail(),
                request.getResidentName(),
                request.getResetUrl()
        );
        return ResponseEntity.ok(ApiResponse.success("Password reset email dispatch processed", null));
    }
}