package com.codecrew.smartwater.user.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String role;
    private String phoneNumber;
    private String profilePhotoUrl;
    private String apartmentName;
    private String flatNumber;
    private BigDecimal areaSqFt;
    private String meterNumber;
    private String meterStatus;
}