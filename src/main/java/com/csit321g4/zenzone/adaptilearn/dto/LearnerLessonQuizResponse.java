package com.csit321g4.zenzone.adaptilearn.dto;

import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;

import java.util.List;
import java.util.Map;

public record LearnerLessonQuizResponse(
        Long id,
        String title,
        Long lessonId,
        String lessonTitle,
        Difficulty currentDifficulty,
        double lowerScoreThreshold,
        double upperScoreThreshold,
        Map<Difficulty, List<LearnerQuestionResponse>> questionPools
) {
}
