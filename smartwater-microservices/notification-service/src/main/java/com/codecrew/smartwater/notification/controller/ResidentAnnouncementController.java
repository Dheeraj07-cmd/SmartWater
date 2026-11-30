package com.codecrew.smartwater.notification.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.notification.dto.response.AnnouncementResponse;
import com.codecrew.smartwater.notification.service.AnnouncementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/resident")
@Tag(name = "Resident Announcements", description = "Community board announcements for residents")
@SecurityRequirement(name = "BearerAuth")
public class ResidentAnnouncementController {

    private final AnnouncementService announcementService;

    public ResidentAnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @GetMapping("/announcements")
    @Operation(summary = "Get all community announcements")
    public ResponseEntity<ApiResponse<List<AnnouncementResponse>>> getAnnouncements() {
        return ResponseEntity.ok(ApiResponse.success(announcementService.getAllAnnouncements()));
    }
}