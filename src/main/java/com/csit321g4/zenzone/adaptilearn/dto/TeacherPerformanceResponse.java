package com.csit321g4.zenzone.adaptilearn.dto;

import java.util.List;

public record TeacherPerformanceResponse(
        int classroomCount,
        int studentCount,
        int attemptsCount,
        double averageScore,
        int atRiskCount,
        int inactiveCount,
        List<ClassroomPerformance> classrooms) {

    public record ClassroomPerformance(
            Long id,
            String name,
            String subject,
            int studentCount,
            int attemptsCount,
            double averageScore,
            int atRiskCount,
            int inactiveCount,
            List<StudentPerformance> students) {
    }

    public record StudentPerformance(
            Long id,
            String name,
            String email,
            int attemptsCount,
            Double averageScore,
            Double averageSkill,
            String status) {
    }
}