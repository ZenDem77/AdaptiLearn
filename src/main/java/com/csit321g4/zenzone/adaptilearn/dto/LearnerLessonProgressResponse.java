package com.csit321g4.zenzone.adaptilearn.dto;

public record LearnerLessonProgressResponse(
        Long lessonId,
        String lessonTitle,
        int completedLevels,
        int totalLevels,
        double progressPercent
) {
}
