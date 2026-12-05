package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.TeacherPerformanceResponse;
import com.csit321g4.zenzone.adaptilearn.dto.TeacherPerformanceResponse.ClassroomPerformance;
import com.csit321g4.zenzone.adaptilearn.dto.TeacherPerformanceResponse.StudentPerformance;
import com.csit321g4.zenzone.adaptilearn.entity.Classroom;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.entity.Progress;
import com.csit321g4.zenzone.adaptilearn.entity.QuizAttempt;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.LessonRepository;
import com.csit321g4.zenzone.adaptilearn.repository.ClassroomRepository;
import com.csit321g4.zenzone.adaptilearn.repository.ProgressRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizAttemptRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class TeacherPerformanceService {

    private static final double AT_RISK_THRESHOLD = 60.0;

    private final LessonRepository lessonRepository;
    private final ClassroomRepository classroomRepository;
    private final QuizAttemptRepository attemptRepository;
    private final ProgressRepository progressRepository;
    private final UserService userService;

    public TeacherPerformanceService(
            LessonRepository lessonRepository,
            ClassroomRepository classroomRepository,
            QuizAttemptRepository attemptRepository,
            ProgressRepository progressRepository,
            UserService userService) {
        this.lessonRepository = lessonRepository;
        this.classroomRepository = classroomRepository;
        this.attemptRepository = attemptRepository;
        this.progressRepository = progressRepository;
        this.userService = userService;
    }

    public TeacherPerformanceResponse getPerformance(String email) {
        User teacher = userService.findByEmail(email);
        if (teacher.getRole() != Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only teachers can view class performance");
        }

        List<Classroom> ownedClassrooms = classroomRepository.findByOwnerId(teacher.getId());
        if (ownedClassrooms.isEmpty()) {
            return new TeacherPerformanceResponse(0, 0, 0, 0, 0, 0, List.of());
        }

        Map<Long, Classroom> classrooms = new LinkedHashMap<>();
        for (Classroom classroom : ownedClassrooms) {
            classrooms.put(classroom.getId(), classroom);
        }
        List<Lesson> lessons = lessonRepository.findByClassroomIdIn(new ArrayList<>(classrooms.keySet()));
        List<Long> lessonIds = lessons.stream().map(Lesson::getId).toList();
        Map<Long, Map<Long, List<QuizAttempt>>> attemptsByClassAndStudent = new LinkedHashMap<>();
        List<QuizAttempt> lessonAttempts = lessonIds.isEmpty()
                ? List.of()
                : attemptRepository.findLearnerSubmissionsForLessons(lessonIds);
        for (QuizAttempt attempt : lessonAttempts) {
            Long classroomId = attempt.getQuiz().getLesson().getClassroom().getId();
            attemptsByClassAndStudent
                    .computeIfAbsent(classroomId, ignored -> new LinkedHashMap<>())
                    .computeIfAbsent(attempt.getStudent().getId(), ignored -> new ArrayList<>())
                    .add(attempt);
        }

        Map<Long, Map<Long, List<Progress>>> progressByClassAndStudent = new LinkedHashMap<>();
        List<Progress> lessonProgress = lessonIds.isEmpty()
                ? List.of()
                : progressRepository.findByLessonIdIn(lessonIds);
        for (Progress progress : lessonProgress) {
            Long classroomId = progress.getLesson().getClassroom().getId();
            progressByClassAndStudent
                    .computeIfAbsent(classroomId, ignored -> new LinkedHashMap<>())
                    .computeIfAbsent(progress.getUser().getId(), ignored -> new ArrayList<>())
                    .add(progress);
        }

        List<ClassroomPerformance> classSummaries = classrooms.values().stream()
                .map(classroom -> summarizeClass(
                        classroom,
                        attemptsByClassAndStudent.getOrDefault(classroom.getId(), Map.of()),
                        progressByClassAndStudent.getOrDefault(classroom.getId(), Map.of())))
                .sorted(Comparator.comparing(ClassroomPerformance::name, String.CASE_INSENSITIVE_ORDER))
                .toList();

        int studentCount = classSummaries.stream().mapToInt(ClassroomPerformance::studentCount).sum();
        int attemptsCount = classSummaries.stream().mapToInt(ClassroomPerformance::attemptsCount).sum();
        int atRiskCount = classSummaries.stream().mapToInt(ClassroomPerformance::atRiskCount).sum();
        int inactiveCount = classSummaries.stream().mapToInt(ClassroomPerformance::inactiveCount).sum();
        double averageScore = average(classSummaries.stream()
                .flatMap(summary -> summary.students().stream())
                .filter(student -> student.averageScore() != null)
                .map(StudentPerformance::averageScore)
                .toList());

        return new TeacherPerformanceResponse(
                classSummaries.size(),
                studentCount,
                attemptsCount,
                averageScore,
                atRiskCount,
                inactiveCount,
                classSummaries);
    }

    private ClassroomPerformance summarizeClass(
            Classroom classroom,
            Map<Long, List<QuizAttempt>> attemptsByStudent,
            Map<Long, List<Progress>> progressByStudent) {
        List<StudentPerformance> students = classroom.getStudents().stream()
                .filter(student -> student.getRole() == Role.STUDENT)
                .map(student -> summarizeStudent(student, attemptsByStudent, progressByStudent))
                .sorted(Comparator
                        .comparingInt((StudentPerformance student) -> statusPriority(student.status()))
                        .thenComparing(StudentPerformance::name, String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<Double> classScores = students.stream()
                .filter(student -> student.averageScore() != null)
                .map(StudentPerformance::averageScore)
                .toList();
        int attemptsCount = students.stream().mapToInt(StudentPerformance::attemptsCount).sum();
        int atRiskCount = (int) students.stream().filter(student -> student.status().equals("AT_RISK")).count();
        int inactiveCount = (int) students.stream().filter(student -> student.status().equals("NO_ACTIVITY")).count();

        return new ClassroomPerformance(
                classroom.getId(),
                classroom.getName(),
                classroom.getSubject(),
                students.size(),
                attemptsCount,
                average(classScores),
                atRiskCount,
                inactiveCount,
                students);
    }

    private StudentPerformance summarizeStudent(
            User student,
            Map<Long, List<QuizAttempt>> attemptsByStudent,
            Map<Long, List<Progress>> progressByStudent) {
        List<QuizAttempt> attempts = attemptsByStudent.getOrDefault(student.getId(), List.of());
        List<Progress> progress = progressByStudent.getOrDefault(student.getId(), List.of());
        Double averageScore = nullableAverage(attempts.stream().map(QuizAttempt::getScorePercent).toList());
        Double averageSkill = nullableAverage(progress.stream().map(Progress::getSkillLevel).toList());

        String status;
        if ((averageScore != null && averageScore < AT_RISK_THRESHOLD)
                || (averageSkill != null && averageSkill < AT_RISK_THRESHOLD)) {
            status = "AT_RISK";
        } else if (averageScore == null && averageSkill == null) {
            status = "NO_ACTIVITY";
        } else {
            status = "ON_TRACK";
        }

        return new StudentPerformance(
                student.getId(),
                student.getFullName(),
                student.getEmail(),
                attempts.size(),
                round(averageScore),
                round(averageSkill),
                status);
    }

    private double average(List<Double> values) {
        Double result = nullableAverage(values);
        return result == null ? 0 : round(result);
    }

    private Double nullableAverage(List<Double> values) {
        return values.isEmpty()
                ? null
                : values.stream().filter(Objects::nonNull).mapToDouble(Double::doubleValue).average().orElse(0);
    }

    private Double round(Double value) {
        return value == null ? null : Math.round(value * 10.0) / 10.0;
    }

    private int statusPriority(String status) {
        return switch (status) {
            case "AT_RISK" -> 0;
            case "NO_ACTIVITY" -> 1;
            default -> 2;
        };
    }
}