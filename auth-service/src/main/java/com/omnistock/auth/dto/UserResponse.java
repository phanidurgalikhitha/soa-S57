package com.omnistock.auth.dto;

import com.omnistock.auth.entity.User;

/** Public view of a user. The password hash is never returned. */
public record UserResponse(Long id, String username, String role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole());
    }
}
