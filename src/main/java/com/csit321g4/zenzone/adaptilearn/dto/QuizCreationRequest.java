package com.csit321g4.zenzone.adaptilearn.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record QuizCreationRequest(
        @NotBlank String title,
        @NotNull Long lessonId,
        @NotNull Long adaptiveRuleId,
        @NotEmpty List<@Valid QuizQuestionRequest> questions
) {
}
