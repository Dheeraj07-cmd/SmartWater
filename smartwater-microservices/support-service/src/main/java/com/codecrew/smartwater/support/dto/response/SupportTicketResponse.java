package com.codecrew.smartwater.support.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTicketResponse {
    private Long id;
    private String issueType;
    private String description;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
    private String residentName;
    private String residentEmail;
}