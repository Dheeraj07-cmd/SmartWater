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
public class AnnouncementPublishedEvent {
    private Long announcementId;
    private String title;
    private String description;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}