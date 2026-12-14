package com.medicareplus.security;

// The logged-in user, read from the token
public record AuthUser(Long id, String name, String email, String role) {

    public boolean isAdmin() {
        return "admin".equals(role);
    }
}