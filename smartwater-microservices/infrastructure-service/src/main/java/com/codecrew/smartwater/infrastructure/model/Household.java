package com.codecrew.smartwater.infrastructure.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "households",
        uniqueConstraints = @UniqueConstraint(name = "uk_apartment_flat", columnNames = {"apartment_id", "flat_number"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Household {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "flat_number", nullable = false, length = 50)
    private String flatNumber;

    @Column(nullable = false)
    private Integer floor;

    @Column(name = "area_sq_ft", nullable = false, precision = 10, scale = 2)
    private BigDecimal areaSqFt;

    @Column(name = "occupants_count", nullable = false)
    private Integer occupantsCount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @Column(name = "resident_id", unique = true)
    private Long residentId;

    @OneToOne(mappedBy = "household", fetch = FetchType.LAZY)
    private WaterMeter waterMeter;
}