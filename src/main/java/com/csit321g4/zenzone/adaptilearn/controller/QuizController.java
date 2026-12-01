package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.QuizEditRequest;
import com.csit321g4.zenzone.adaptilearn.dto.QuizCreationRequest;
import com.csit321g4.zenzone.adaptilearn.dto.QuizRequest;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.service.QuizService;
import com.csit321g4.zenzone.adaptilearn.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/quizzes")
public class QuizController {

    private final QuizService quizService;
    private final UserService userService;

    public QuizController(QuizService quizService, UserService userService) {
        this.quizService = quizService;
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Quiz create(@Valid @RequestBody QuizCreationRequest request) {
        return quizService.createWithQuestions(request);
    }

    @PostMapping("/with-questions")
    @ResponseStatus(HttpStatus.CREATED)
    public Quiz createWithQuestions(@Valid @RequestBody QuizCreationRequest request) {
        return quizService.createWithQuestions(request);
    }

    @PutMapping("/{id}/content")
    public Quiz updateWithQuestions(@PathVariable Long id, @Valid @RequestBody QuizEditRequest request) {
        return quizService.updateWithQuestions(id, request);
    }

    @PostMapping("/{id}/publish")
    public Quiz publish(@PathVariable Long id) {
        return quizService.publish(id);
    }

    @PostMapping("/{id}/unpublish")
    public Quiz unpublish(@PathVariable Long id) {
        return quizService.unpublish(id);
    }

    @GetMapping
    public List<Quiz> findAll(Principal principal, @RequestParam(required = false) Long lessonId) {
        List<Quiz> quizzes = lessonId == null ? quizService.findAll() : quizService.findByLesson(lessonId);
        if (isTeacher(principal)) return quizzes;
        return quizzes.stream().filter(quiz -> Boolean.TRUE.equals(quiz.getPublished())).toList();
    }

    @GetMapping("/{id}")
    public Quiz findById(Principal principal, @PathVariable Long id) {
        Quiz quiz = quizService.findById(id);
        if (!isTeacher(principal) && !Boolean.TRUE.equals(quiz.getPublished())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found");
        }
        return quiz;
    }

    @PutMapping("/{id}")
    public Quiz update(@PathVariable Long id, @Valid @RequestBody QuizRequest request) {
        return quizService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        quizService.delete(id);
    }

    private boolean isTeacher(Principal principal) {
        return userService.findByEmail(principal.getName()).getRole() == Role.TEACHER;
    }
}