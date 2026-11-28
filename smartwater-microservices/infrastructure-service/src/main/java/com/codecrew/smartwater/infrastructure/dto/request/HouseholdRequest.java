package com.codecrew.smartwater.infrastructure.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class HouseholdRequest {

    @NotBlank(message = "Flat number is required")
    private String flatNumber;

    @NotNull(message = "Floor is required")
    private Integer floor;

    @NotNull(message = "Area sq ft is required")
    private BigDecimal areaSqFt;

    @NotNull(message = "Occupants count is required")
    @Min(value = 1, message = "Occupants count must be at least 1")
    private Integer occupantsCount;

    @NotNull(message = "Apartment ID is required")
    private Long apartmentId;
}