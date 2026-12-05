package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.QuestionRequest;
import com.csit321g4.zenzone.adaptilearn.dto.StudentQuestionResponse;
import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Question;
import com.csit321g4.zenzone.adaptilearn.service.QuestionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/api/questions")
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Question create(@Valid @RequestBody QuestionRequest request, Principal principal) {
        return questionService.create(request, principal.getName());
    }

    @GetMapping
    public List<?> findAll(Principal principal,
                           @RequestParam(required = false) Long quizId,
                           @RequestParam(required = false) Difficulty difficulty) {
        List<Question> questions;
        if (quizId != null) {
            questions = questionService.findByQuiz(quizId, difficulty);
        } else {
            questions = difficulty == null ? questionService.findAll() : questionService.findByDifficulty(difficulty);
        }
        return questions.stream()
                .filter(question -> questionService.canRead(principal.getName(), question.getQuiz()))
                .map(question -> questionService.isTeacher(principal.getName())
                        ? question
                        : toStudentResponse(question))
                .toList();
    }

    @GetMapping("/{id}")
    public Object findById(Principal principal, @PathVariable Long id) {
        Question question = questionService.findById(id);
        if (!questionService.canRead(principal.getName(), question.getQuiz())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found");
        }
        return questionService.isTeacher(principal.getName()) ? question : toStudentResponse(question);
    }

    @PutMapping("/{id}")
    public Question update(@PathVariable Long id, @Valid @RequestBody QuestionRequest request, Principal principal) {
        return questionService.update(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Principal principal) {
        questionService.delete(id, principal.getName());
    }

    private static StudentQuestionResponse toStudentResponse(Question question) {
        List<String> options = new ArrayList<>(question.getOptions());
        Collections.shuffle(options);
        return new StudentQuestionResponse(
                question.getId(),
                question.getText(),
                options,
                question.getDifficulty(),
                question.getQuiz(),
                question.getSkillTag(),
                question.getGradeBand());
    }
}