package com.codecrew.smartwater.billing.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class BillingCycleRequest {
    @NotNull(message = "Apartment ID is required")
    private Long apartmentId;
    @NotBlank(message = "Cycle name is required")
    private String cycleName;
    @NotNull(message = "Start date is required")
    private LocalDate startDate;
    @NotNull(message = "End date is required")
    private LocalDate endDate;
}