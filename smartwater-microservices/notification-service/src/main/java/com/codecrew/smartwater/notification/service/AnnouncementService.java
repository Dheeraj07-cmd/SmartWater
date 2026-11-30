package com.codecrew.smartwater.notification.service;

import com.codecrew.smartwater.common.event.AnnouncementPublishedEvent;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.notification.dto.request.AnnouncementRequest;
import com.codecrew.smartwater.notification.dto.response.AnnouncementResponse;
import com.codecrew.smartwater.notification.kafka.NotificationEventProducer;
import com.codecrew.smartwater.notification.model.Announcement;
import com.codecrew.smartwater.notification.repository.AnnouncementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final NotificationEventProducer notificationEventProducer;

    public AnnouncementService(AnnouncementRepository announcementRepository, NotificationEventProducer notificationEventProducer) {
        this.announcementRepository = announcementRepository;
        this.notificationEventProducer = notificationEventProducer;
    }

    @Transactional
    public AnnouncementResponse createAnnouncement(AnnouncementRequest request) {
        Announcement saved = announcementRepository.save(Announcement.builder()
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .build());

        notificationEventProducer.publishAnnouncement(AnnouncementPublishedEvent.builder()
                .announcementId(saved.getId())
                .title(saved.getTitle())
                .description(saved.getDescription())
                .build());

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> getAllAnnouncements() {
        return announcementRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteAnnouncement(Long id) {
        Announcement announcement = announcementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement", "id", id));
        announcementRepository.delete(announcement);
    }

    private AnnouncementResponse toResponse(Announcement announcement) {
        return AnnouncementResponse.builder()
                .id(announcement.getId())
                .title(announcement.getTitle())
                .description(announcement.getDescription())
                .createdAt(announcement.getCreatedAt())
                .build();
    }
}