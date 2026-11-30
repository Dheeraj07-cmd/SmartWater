package com.codecrew.smartwater.support.dto.internal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertSummaryDto {
    private Long id;
    private String alertType;
    private String message;
    private Boolean isRead;
    private Instant createdAt;
}