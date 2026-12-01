package com.csit321g4.zenzone.adaptilearn.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SwitchAccountRequest(
        @NotBlank @Email String email
) {
}
