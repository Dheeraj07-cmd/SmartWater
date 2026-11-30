package com.codecrew.smartwater.support.ai;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.dto.UserDto;
import com.codecrew.smartwater.support.dto.internal.AlertSummaryDto;
import com.codecrew.smartwater.support.dto.internal.HouseholdSummaryDto;
import com.codecrew.smartwater.support.dto.internal.InvoiceSummaryDto;
import com.codecrew.smartwater.support.dto.internal.WaterUsageLogDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

@Service
public class ResidentContextService {

    private static final Logger logger = LoggerFactory.getLogger(ResidentContextService.class);

    private final RestClient restClient;

    public ResidentContextService(
            @Qualifier("loadBalancedRestClientBuilder") RestClient.Builder loadBalancedRestClientBuilder) {
        this.restClient = loadBalancedRestClientBuilder.build();
    }

    public String buildResidentContext(String email) {
        StringBuilder ctx = new StringBuilder();
        UserDto user = fetchUserByEmail(email);

        if (user == null) {
            return "Resident Email: " + email + "\nNote: Could not load detailed profile right now.";
        }

        ctx.append("Resident Name: ").append(user.getFirstName()).append(" ").append(user.getLastName()).append("\n");
        ctx.append("Resident Email: ").append(user.getEmail()).append("\n");

        HouseholdSummaryDto household = fetchHouseholdByResidentId(user.getId());
        if (household == null) {
            ctx.append("Flat Assignment: Not assigned to any flat yet.\n");
            return ctx.toString();
        }

        ctx.append("Apartment: ").append(household.getApartmentName())
                .append(" | Flat: ").append(household.getFlatNumber())
                .append(" | Area: ").append(household.getAreaSqFt()).append(" sq.ft")
                .append(" | Occupants: ").append(household.getOccupantsCount()).append("\n");
        ctx.append("Water Meter: ").append(household.getMeterNumber() != null ? household.getMeterNumber() : "None")
                .append(" | Status: ").append(household.getMeterStatus() != null ? household.getMeterStatus() : "UNASSIGNED").append("\n");

        // 1. Water Usage (Last 30 Days + Last 7 Days)
        if (household.getMeterId() != null) {
            LocalDate today = LocalDate.now();
            List<WaterUsageLogDto> logs30d = fetchUsageLogs(household.getMeterId(), today.minusDays(30), today);
            if (logs30d.isEmpty()) {
                ctx.append("Recent Water Usage (30 days): No readings logged yet.\n");
            } else {
                BigDecimal total30d = logs30d.stream()
                        .map(WaterUsageLogDto::getConsumption)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal avgDaily = total30d.divide(BigDecimal.valueOf(logs30d.size()), 3, RoundingMode.HALF_UP);

                LocalDate sevenDaysAgo = today.minusDays(7);
                BigDecimal total7d = logs30d.stream()
                        .filter(l -> l.getReadingDate() != null && !l.getReadingDate().isBefore(sevenDaysAgo))
                        .map(WaterUsageLogDto::getConsumption)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                WaterUsageLogDto latest = logs30d.get(logs30d.size() - 1);
                ctx.append(String.format("Water Usage Summary: Last 7 days = %.3f kL | Last 30 days = %.3f kL (%d days logged, avg %.3f kL/day) | Latest reading on %s = %.3f kL\n",
                        total7d, total30d, logs30d.size(), avgDaily, latest.getReadingDate(), latest.getConsumption()));
            }
        }

        // 2. Recent Invoices (Top 3)
        List<InvoiceSummaryDto> invoices = fetchInvoices(household.getHouseholdId());
        if (invoices.isEmpty()) {
            ctx.append("Invoices: No invoices generated yet.\n");
        } else {
            ctx.append("Recent Invoices:\n");
            invoices.stream().limit(3).forEach(inv -> ctx.append(String.format(
                    "  - %s (%s): Consumption=%.3f kL, Metered=INR %.2f, SharedArea=INR %.2f, Total=INR %.2f, Status=%s, Due=%s\n",
                    inv.getInvoiceNumber(), inv.getCycleName(), inv.getConsumptionKl(),
                    inv.getMeteredCharge(), inv.getSharedAreaCharge(), inv.getTotalAmount(),
                    inv.getStatus(), inv.getDueDate()
            )));
        }

        // 3. Recent Alerts (Top 5)
        List<AlertSummaryDto> alerts = fetchAlerts(household.getHouseholdId());
        if (alerts.isEmpty()) {
            ctx.append("Usage & Leak Alerts: None.\n");
        } else {
            ctx.append("Recent Alerts:\n");
            alerts.stream().limit(5).forEach(a -> ctx.append(String.format(
                    "  - [%s] %s (Read=%s)\n", a.getAlertType(), a.getMessage(), a.getIsRead()
            )));
        }

        return ctx.toString();
    }

    private UserDto fetchUserByEmail(String email) {
        try {
            ApiResponse<UserDto> res = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/by-email?email={email}", email)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return res != null ? res.getData() : null;
        } catch (Exception ex) {
            logger.debug("Context: user-service unavailable: {}", ex.getMessage());
            return null;
        }
    }

    private HouseholdSummaryDto fetchHouseholdByResidentId(Long residentId) {
        try {
            ApiResponse<HouseholdSummaryDto> res = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households/by-resident/{id}", residentId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return res != null ? res.getData() : null;
        } catch (Exception ex) {
            logger.debug("Context: infrastructure-service unavailable or no flat: {}", ex.getMessage());
            return null;
        }
    }

    private List<WaterUsageLogDto> fetchUsageLogs(Long meterId, LocalDate start, LocalDate end) {
        try {
            ApiResponse<List<WaterUsageLogDto>> res = restClient.get()
                    .uri("http://meter-data-service/api/v1/internal/usage/meter/{id}?startDate={s}&endDate={e}",
                            meterId, start, end)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (res != null && res.getData() != null) ? res.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.debug("Context: meter-data-service unavailable: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private List<InvoiceSummaryDto> fetchInvoices(Long householdId) {
        try {
            ApiResponse<List<InvoiceSummaryDto>> res = restClient.get()
                    .uri("http://billing-service/api/v1/internal/billing/household/{id}/invoices", householdId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (res != null && res.getData() != null) ? res.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.debug("Context: billing-service unavailable: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private List<AlertSummaryDto> fetchAlerts(Long householdId) {
        try {
            ApiResponse<List<AlertSummaryDto>> res = restClient.get()
                    .uri("http://alert-service/api/v1/internal/alerts/household/{id}", householdId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (res != null && res.getData() != null) ? res.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.debug("Context: alert-service unavailable: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}