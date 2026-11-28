package com.codecrew.smartwater.billing.dto.response;

import com.codecrew.smartwater.common.enums.InvoiceStatus;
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
public class InvoiceResponse {
    private Long id;
    private String invoiceNumber;
    private String flatNumber;
    private String cycleName;
    private LocalDate issueDate;
    private LocalDate dueDate;
    private BigDecimal consumptionKl;
    private BigDecimal meteredCharge;
    private BigDecimal sharedAreaCharge;
    private BigDecimal totalAmount;
    private InvoiceStatus status;
}