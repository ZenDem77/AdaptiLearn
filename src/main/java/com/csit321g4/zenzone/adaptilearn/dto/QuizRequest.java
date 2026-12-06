package com.csit321g4.zenzone.adaptilearn.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record QuizRequest(
        @NotBlank String title,
        @NotNull Long lessonId,
        Long adaptiveRuleId
) {
}