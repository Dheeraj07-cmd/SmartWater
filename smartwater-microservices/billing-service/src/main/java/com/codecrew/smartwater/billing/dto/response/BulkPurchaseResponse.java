package com.codecrew.smartwater.billing.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkPurchaseResponse {
    private Long id;
    private Long apartmentId;
    private Long billingCycleId;
    private LocalDate purchaseDate;
    private BigDecimal volumeKl;
    private BigDecimal totalCost;
    private String vendorName;
}