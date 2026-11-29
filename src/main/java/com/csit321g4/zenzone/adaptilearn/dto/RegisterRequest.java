package com.csit321g4.zenzone.adaptilearn.dto;

import com.csit321g4.zenzone.adaptilearn.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "First name is required.") @Size(max = 100, message = "First name must be 100 characters or fewer.") String firstName,
        @NotBlank(message = "Last name is required.") @Size(max = 100, message = "Last name must be 100 characters or fewer.") String lastName,
        @NotBlank(message = "Enter your email address.") @Email(message = "Enter a valid email address.") @Size(max = 254, message = "Email must be 254 characters or fewer.") String email,
        @NotBlank(message = "Password is required.") @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters.") String password,
        @NotNull(message = "Choose Student or Teacher.") Role role) {
}
