package com.codecrew.smartwater.alert.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageAlertResponse {
    private Long id;
    private String alertType;
    private String message;
    private Boolean isRead;
    private Instant createdAt;
}