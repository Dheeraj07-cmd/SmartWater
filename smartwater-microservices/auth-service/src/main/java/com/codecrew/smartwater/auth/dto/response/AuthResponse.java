package com.codecrew.smartwater.auth.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AuthResponse {
    private String token;
    private Long id;
    private String userName;
    private String email;
    private String role;
}