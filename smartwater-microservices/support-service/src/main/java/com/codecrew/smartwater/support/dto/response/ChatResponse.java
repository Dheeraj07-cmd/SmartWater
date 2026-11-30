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
public class ChatResponse {
    private String reply;
    private String model;
    private boolean fallback;
    @Builder.Default
    private Instant timestamp = Instant.now();
}