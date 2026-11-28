package com.codecrew.smartwater.infrastructure.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAlertOverviewResponse {
    private Long alertId;
    private Long householdId;
    private String flatNumber;
    private String residentName;
    private String alertType;
    private String message;
    private Boolean isReadByResident;
    private Instant createdAt;
}