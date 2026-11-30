package com.codecrew.smartwater.alert.dto.internal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertEmailRequest {
    private String toEmail;
    private String residentName;
    private String subject;
    private String messageContent;
}