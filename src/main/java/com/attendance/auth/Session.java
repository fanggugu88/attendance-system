package com.attendance.auth;

public record Session(String token, Long userId, Integer role, String name, String account, long expiresAt) {
}
