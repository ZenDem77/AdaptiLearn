package com.csit321g4.zenzone.adaptilearn.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdaptiveRuleRequest(
        @NotBlank @Size(max = 255) String name,
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0") Double lowerThreshold,
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0") Double upperThreshold
) {
}
