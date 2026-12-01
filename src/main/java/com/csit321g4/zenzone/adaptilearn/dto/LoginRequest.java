package com.csit321g4.zenzone.adaptilearn.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Enter your email address.") @Email(message = "Enter a valid email address.") @Size(max = 254, message = "Email must be 254 characters or fewer.") String email,
        @NotBlank(message = "Password is required.") String password) {
}
