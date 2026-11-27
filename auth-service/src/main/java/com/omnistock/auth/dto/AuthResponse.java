package com.omnistock.auth.dto;

public record AuthResponse(String token, String tokenType, String username, String role) {
}
