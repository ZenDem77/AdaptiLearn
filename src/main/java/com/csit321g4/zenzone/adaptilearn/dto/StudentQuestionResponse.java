package com.csit321g4.zenzone.adaptilearn.dto;

import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;

import java.util.List;

public record StudentQuestionResponse(
        Long id,
        String text,
        List<String> options,
        Difficulty difficulty,
        Quiz quiz,
        String skillTag,
        String gradeBand
) {
}
