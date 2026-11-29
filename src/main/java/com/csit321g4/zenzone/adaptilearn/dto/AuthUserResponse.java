package com.csit321g4.zenzone.adaptilearn.dto;

import com.csit321g4.zenzone.adaptilearn.entity.User;

public record AuthUserResponse(
        Long id,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String role,
        int rewardPoints) {

    public static AuthUserResponse from(User user) {
        return new AuthUserResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getFullName(),
                user.getEmail(),
                user.getRole().name(),
                user.getRewardPoints());
    }
}
