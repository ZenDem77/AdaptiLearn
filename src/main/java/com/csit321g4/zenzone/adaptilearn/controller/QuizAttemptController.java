package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.entity.QuizAttempt;
import com.csit321g4.zenzone.adaptilearn.service.QuizAttemptService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.security.Principal;

@RestController
@RequestMapping("/api/attempts")
public class QuizAttemptController {

    private final QuizAttemptService attemptService;

    public QuizAttemptController(QuizAttemptService attemptService) {
        this.attemptService = attemptService;
    }

    @GetMapping
    public List<QuizAttempt> findAll(Principal principal,
                                     @RequestParam(required = false) Long studentId,
                                     @RequestParam(required = false) Long quizId) {
        return attemptService.findAll(principal.getName(), studentId, quizId);
    }

    @GetMapping("/{id}")
    public QuizAttempt findById(@PathVariable Long id, Principal principal) {
        return attemptService.findById(id, principal.getName());
    }

}