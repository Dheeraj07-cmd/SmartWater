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
public class AlertEmailRequest {

    @NotBlank(message = "Recipient email is required")
    private String toEmail;

    private String residentName;
    private String subject;
    private String messageContent;
}