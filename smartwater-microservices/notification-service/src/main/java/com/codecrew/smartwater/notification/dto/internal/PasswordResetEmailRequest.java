package com.codecrew.smartwater.notification.dto.internal;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PasswordResetEmailRequest {

    @NotBlank(message = "Recipient email is required")
    private String toEmail;

    private String residentName;

    @NotBlank(message = "Reset URL is required")
    private String resetUrl;
}