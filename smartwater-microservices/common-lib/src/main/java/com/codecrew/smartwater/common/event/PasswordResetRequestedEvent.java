package com.codecrew.smartwater.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PasswordResetRequestedEvent {
    private Long userId;
    private String firstName;
    private String email;
    private String resetUrl;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}