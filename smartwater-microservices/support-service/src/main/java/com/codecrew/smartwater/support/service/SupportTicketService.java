package com.codecrew.smartwater.support.service;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.dto.UserDto;
import com.codecrew.smartwater.common.event.TicketCreatedEvent;
import com.codecrew.smartwater.common.event.TicketStatusUpdatedEvent;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.support.dto.request.SupportTicketRequest;
import com.codecrew.smartwater.support.dto.response.SupportTicketResponse;
import com.codecrew.smartwater.support.kafka.SupportEventProducer;
import com.codecrew.smartwater.support.model.SupportTicket;
import com.codecrew.smartwater.support.repository.SupportTicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SupportTicketService {

    private static final Logger logger = LoggerFactory.getLogger(SupportTicketService.class);
    private static final Set<String> VALID_STATUSES = Set.of("OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED");

    private final SupportTicketRepository ticketRepository;
    private final RestClient restClient;
    private final SupportEventProducer supportEventProducer;

    public SupportTicketService(SupportTicketRepository ticketRepository,
                                @Qualifier("loadBalancedRestClientBuilder") RestClient.Builder loadBalancedRestClientBuilder,
                                SupportEventProducer supportEventProducer) {
        this.ticketRepository = ticketRepository;
        this.restClient = loadBalancedRestClientBuilder.build();
        this.supportEventProducer = supportEventProducer;
    }

    // ==================== Resident Operations ====================

    @Transactional
    public SupportTicketResponse createSupportTicket(SupportTicketRequest request, String email) {
        UserDto user = fetchUserByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("User", "email", email);
        }

        String normalizedType = request.getIssueType().trim().toUpperCase();

        SupportTicket ticket = SupportTicket.builder()
                .residentId(user.getId())
                .issueType(normalizedType)
                .description(request.getDescription().trim())
                .status("OPEN")
                .build();

        SupportTicket savedTicket = ticketRepository.save(ticket);

        supportEventProducer.publishTicketCreated(TicketCreatedEvent.builder()
                .ticketId(savedTicket.getId())
                .residentId(user.getId())
                .residentName((user.getFirstName() + " " + user.getLastName()).trim())
                .residentEmail(user.getEmail())
                .issueType(savedTicket.getIssueType())
                .description(savedTicket.getDescription())
                .build());

        // Automatically flag the resident's water meter as FAULTY when reporting METER_FAULT
        if ("METER_FAULT".equalsIgnoreCase(normalizedType)) {
            markResidentMeterFaulty(user.getId());
        }

        return toResponse(savedTicket, user);
    }

    @Transactional(readOnly = true)
    public List<SupportTicketResponse> getResidentTickets(String email) {
        UserDto user = fetchUserByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("User", "email", email);
        }

        return ticketRepository.findByResidentIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(ticket -> toResponse(ticket, user))
                .collect(Collectors.toList());
    }

    // ==================== Admin Helpdesk Operations ====================

    @Transactional(readOnly = true)
    public List<SupportTicketResponse> getAllSupportTickets() {
        List<SupportTicket> tickets = ticketRepository.findAllByOrderByCreatedAtDesc();

        Map<Long, UserDto> residentMap = fetchAllActiveResidents().stream()
                .collect(Collectors.toMap(UserDto::getId, Function.identity(), (a, b) -> a));

        return tickets.stream()
                .map(ticket -> {
                    UserDto resident = residentMap.get(ticket.getResidentId());
                    if (resident == null) {
                        resident = fetchUserById(ticket.getResidentId());
                    }
                    return toResponse(ticket, resident);
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public SupportTicketResponse updateTicketStatus(Long ticketId, String status) {
        if (status == null || status.isBlank()) {
            throw new ApiException("Ticket status is required", HttpStatus.BAD_REQUEST);
        }

        String normalized = status.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalized)) {
            throw new ApiException("Invalid ticket status. Use OPEN, IN_PROGRESS, RESOLVED, or CLOSED.", HttpStatus.BAD_REQUEST);
        }

        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "id", ticketId));

        String previousStatus = ticket.getStatus();
        ticket.setStatus(normalized);
        SupportTicket updated = ticketRepository.save(ticket);

        UserDto resident = fetchUserById(updated.getResidentId());

        if (resident != null && resident.getEmail() != null && !resident.getEmail().isBlank()) {
            supportEventProducer.publishTicketStatusUpdated(TicketStatusUpdatedEvent.builder()
                    .ticketId(updated.getId())
                    .residentId(updated.getResidentId())
                    .residentName((resident.getFirstName() + " " + resident.getLastName()).trim())
                    .residentEmail(resident.getEmail())
                    .issueType(updated.getIssueType())
                    .previousStatus(previousStatus)
                    .newStatus(updated.getStatus())
                    .build());
        }

        return toResponse(updated, resident);
    }

    // ==================== Inter-Service REST Helpers ====================

    private UserDto fetchUserByEmail(String email) {
        try {
            ApiResponse<UserDto> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/by-email?email={email}", email)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch user {} from user-service: {}", email, ex.getMessage());
            return null;
        }
    }

    private UserDto fetchUserById(Long userId) {
        try {
            ApiResponse<UserDto> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/{id}", userId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.debug("Could not fetch user {} from user-service: {}", userId, ex.getMessage());
            return null;
        }
    }

    private List<UserDto> fetchAllActiveResidents() {
        try {
            ApiResponse<List<UserDto>> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/residents")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.warn("Could not fetch residents from user-service: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private void markResidentMeterFaulty(Long residentId) {
        try {
            restClient.patch()
                    .uri("http://infrastructure-service/api/v1/internal/meters/by-resident/{residentId}/mark-faulty", residentId)
                    .retrieve()
                    .toBodilessEntity();
            logger.info("Automatically marked meter as FAULTY for residentId={}", residentId);
        } catch (Exception ex) {
            logger.warn("Could not auto-mark meter FAULTY for residentId={}: {}", residentId, ex.getMessage());
        }
    }

    private SupportTicketResponse toResponse(SupportTicket ticket, UserDto resident) {
        String residentName = resident != null
                ? (resident.getFirstName() + " " + resident.getLastName()).trim()
                : "Unknown Resident";
        String residentEmail = resident != null ? resident.getEmail() : "";

        return SupportTicketResponse.builder()
                .id(ticket.getId())
                .issueType(ticket.getIssueType())
                .description(ticket.getDescription())
                .status(ticket.getStatus())
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt())
                .residentName(residentName)
                .residentEmail(residentEmail)
                .build();
    }
}