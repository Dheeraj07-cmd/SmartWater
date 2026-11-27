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
public class UserRegisteredEvent {
    private Long userId;
    private String firstName;
    private String lastName;
    private String email;
    private String role;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}