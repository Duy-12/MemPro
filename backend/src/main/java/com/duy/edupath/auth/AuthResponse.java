package com.duy.edupath.auth;

public record AuthResponse(String accessToken, String tokenType, String email) {
}
