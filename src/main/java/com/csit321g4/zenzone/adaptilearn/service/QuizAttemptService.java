package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.entity.QuizAttempt;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.QuizAttemptRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class QuizAttemptService {

    private final QuizAttemptRepository attemptRepository;
    private final UserService userService;

    public QuizAttemptService(QuizAttemptRepository attemptRepository, UserService userService) {
        this.attemptRepository = attemptRepository;
        this.userService = userService;
    }

    public List<QuizAttempt> findAll(String email, Long studentId, Long quizId) {
        User student = requireStudent(email);
        if (studentId != null && !studentId.equals(student.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Students can only view their own quiz attempts");
        }
        List<QuizAttempt> attempts = quizId == null
                ? attemptRepository.findByStudentIdOrderBySubmittedAtDesc(student.getId())
                : attemptRepository.findByQuizId(quizId);
        return attempts.stream()
                .filter(attempt -> attempt.getStudent().getId().equals(student.getId()))
                .toList();
    }

    public QuizAttempt findById(Long id, String email) {
        User student = requireStudent(email);
        QuizAttempt attempt = attemptRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));
        if (!attempt.getStudent().getId().equals(student.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found");
        }
        return attempt;
    }

    private User requireStudent(String email) {
        User student = userService.findByEmail(email);
        if (student.getRole() != Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only students can view personal quiz attempts");
        }
        return student;
    }
}