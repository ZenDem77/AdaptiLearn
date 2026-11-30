package com.csit321g4.zenzone.adaptilearn.dto;

public record LearnerLessonQuizAttemptResponse(
        int correctCount,
        int totalQuestions,
        double scorePercent,
        long completionTimeSeconds
) {
}
