package com.csit321g4.zenzone.adaptilearn.dto;

import java.util.List;

public record LearnerQuestionResponse(
        Long id,
        String text,
        List<String> options,
        String skillTag,
        String gradeBand
) {
}
