package com.codecrew.smartwater.infrastructure.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLastReadingRequest {
    @NotNull
    private BigDecimal lastReadingValue;
    @NotNull
    private LocalDate lastReadingDate;
}