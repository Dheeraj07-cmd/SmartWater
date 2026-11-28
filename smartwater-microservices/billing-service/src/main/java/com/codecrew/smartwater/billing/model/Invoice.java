package com.codecrew.smartwater.billing.model;

import com.codecrew.smartwater.common.enums.InvoiceStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "invoices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "household_id", nullable = false)
    private Long householdId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "billing_cycle_id", nullable = false)
    private BillingCycle billingCycle;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 100)
    private String invoiceNumber;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "consumption_kl", nullable = false, precision = 10, scale = 3)
    @Builder.Default
    private BigDecimal consumptionKl = BigDecimal.ZERO;

    @Column(name = "metered_charge", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal meteredCharge = BigDecimal.ZERO;

    @Column(name = "shared_area_charge", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal sharedAreaCharge = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private InvoiceStatus status = InvoiceStatus.UNPAID;

    @Column(name = "pdf_path", length = 500)
    private String pdfPath;
}