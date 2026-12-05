package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.QuizEditRequest;
import com.csit321g4.zenzone.adaptilearn.dto.QuizCreationRequest;
import com.csit321g4.zenzone.adaptilearn.dto.QuizRequest;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.service.QuizService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/quizzes")
public class QuizController {

    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Quiz create(@Valid @RequestBody QuizCreationRequest request, Principal principal) {
        return quizService.createWithQuestions(request, principal.getName());
    }

    @PostMapping("/with-questions")
    @ResponseStatus(HttpStatus.CREATED)
    public Quiz createWithQuestions(@Valid @RequestBody QuizCreationRequest request, Principal principal) {
        return quizService.createWithQuestions(request, principal.getName());
    }

    @PutMapping("/{id}/content")
    public Quiz updateWithQuestions(
            @PathVariable Long id,
            @Valid @RequestBody QuizEditRequest request,
            Principal principal) {
        return quizService.updateWithQuestions(id, request, principal.getName());
    }

    @PostMapping("/{id}/publish")
    public Quiz publish(@PathVariable Long id, Principal principal) {
        return quizService.publish(id, principal.getName());
    }

    @PostMapping("/{id}/unpublish")
    public Quiz unpublish(@PathVariable Long id, Principal principal) {
        return quizService.unpublish(id, principal.getName());
    }

    @GetMapping
    public List<Quiz> findAll(Principal principal, @RequestParam(required = false) Long lessonId) {
        return quizService.findAllVisibleTo(principal.getName(), lessonId);
    }

    @GetMapping("/{id}")
    public Quiz findById(Principal principal, @PathVariable Long id) {
        return quizService.findByIdVisibleTo(id, principal.getName());
    }

    @PutMapping("/{id}")
    public Quiz update(@PathVariable Long id, @Valid @RequestBody QuizRequest request, Principal principal) {
        return quizService.update(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Principal principal) {
        quizService.delete(id, principal.getName());
    }
}