package com.csit321g4.zenzone.adaptilearn.dto;

import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;

public record LearnerQuizAttemptResponse(
        int correctCount,
        int totalQuestions,
        double scorePercent,
        Difficulty completedDifficulty,
        Difficulty nextDifficulty
) {
}
