package com.codecrew.smartwater.infrastructure.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "apartments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Apartment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false, length = 500)
    private String address;

    @Column(name = "total_flats", nullable = false)
    private Integer totalFlats;

    @Column(name = "common_area_sq_ft", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal commonAreaSqFt = BigDecimal.ZERO;
}