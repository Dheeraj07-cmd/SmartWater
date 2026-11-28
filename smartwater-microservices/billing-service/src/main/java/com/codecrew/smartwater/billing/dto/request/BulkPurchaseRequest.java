package com.codecrew.smartwater.billing.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class BulkPurchaseRequest {
    @NotNull(message = "Apartment ID is required")
    private Long apartmentId;
    @NotNull(message = "Billing cycle ID is required")
    private Long billingCycleId;
    @NotNull(message = "Purchase date is required")
    private LocalDate purchaseDate;
    @NotNull(message = "Volume (kL) is required")
    private BigDecimal volumeKl;
    @NotNull(message = "Total cost is required")
    private BigDecimal totalCost;
    private String vendorName;
}