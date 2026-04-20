package com.affiliate.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AuthResponse {
    private String token;
    private String type = "Bearer";
    private Long id;
    private String email;
    private String role;
    private boolean hasOnboarded;
    
    public AuthResponse(String accessToken, Long id, String email, String role, boolean hasOnboarded) {
        this.token = accessToken;
        this.id = id;
        this.email = email;
        this.role = role;
        this.hasOnboarded = hasOnboarded;
    }
}
