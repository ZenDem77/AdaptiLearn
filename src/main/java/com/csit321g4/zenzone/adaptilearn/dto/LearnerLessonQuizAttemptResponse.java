package com.csit321g4.zenzone.adaptilearn.dto;

import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;

public record LearnerLessonQuizAttemptResponse(
        int correctCount,
        int totalQuestions,
        double scorePercent,
        long completionTimeSeconds,
        double lowerScoreThreshold,
        double upperScoreThreshold,
        Difficulty completedDifficulty,
        Difficulty nextDifficulty
) {
}
