package com.souqsayarat.auth.web;

public record LoginResponse(String token, String refreshToken) {
}
