package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.LearnerQuizAttemptRequest;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerQuizAttemptResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerLessonQuizAttemptResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerLessonQuizResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerLessonProgressResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerQuizResponse;
import com.csit321g4.zenzone.adaptilearn.service.LearnerQuizService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/learning")
public class LearnerQuizController {

    private final LearnerQuizService learnerQuizService;

    public LearnerQuizController(LearnerQuizService learnerQuizService) {
        this.learnerQuizService = learnerQuizService;
    }

    @GetMapping("/quizzes")
    public List<LearnerQuizResponse> findQuizzes(Principal principal) {
        return learnerQuizService.findQuizzes(principal.getName());
    }

    @GetMapping("/lesson-quizzes")
    public List<LearnerLessonQuizResponse> findLessonQuizzes(Principal principal) {
        return learnerQuizService.findLessonQuizzes(principal.getName());
    }

    @GetMapping("/lesson-progress")
    public List<LearnerLessonProgressResponse> findLessonProgress(Principal principal) {
        return learnerQuizService.findLessonProgress(principal.getName());
    }

    @PostMapping("/attempts")
    public LearnerQuizAttemptResponse submit(
            Principal principal,
            @Valid @RequestBody LearnerQuizAttemptRequest request) {
        return learnerQuizService.submit(principal.getName(), request);
    }

    @PostMapping("/lesson-attempts")
    public LearnerLessonQuizAttemptResponse submitLessonQuiz(
            Principal principal,
            @Valid @RequestBody LearnerQuizAttemptRequest request) {
        return learnerQuizService.submitLessonQuiz(principal.getName(), request);
    }
}
