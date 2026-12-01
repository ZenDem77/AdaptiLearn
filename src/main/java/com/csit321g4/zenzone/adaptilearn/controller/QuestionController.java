package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.QuestionRequest;
import com.csit321g4.zenzone.adaptilearn.dto.StudentQuestionResponse;
import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Question;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.service.QuestionService;
import com.csit321g4.zenzone.adaptilearn.service.UserService;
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
    private final UserService userService;

    public QuestionController(QuestionService questionService, UserService userService) {
        this.questionService = questionService;
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Question create(@Valid @RequestBody QuestionRequest request) {
        return questionService.create(request);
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
        if (userService.findByEmail(principal.getName()).getRole() == Role.TEACHER) return questions;
        return questions.stream()
                .filter(question -> Boolean.TRUE.equals(question.getQuiz().getPublished()))
                .map(QuestionController::toStudentResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public Object findById(Principal principal, @PathVariable Long id) {
        Question question = questionService.findById(id);
        if (userService.findByEmail(principal.getName()).getRole() == Role.TEACHER) return question;
        if (!Boolean.TRUE.equals(question.getQuiz().getPublished())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found");
        }
        return toStudentResponse(question);
    }

    @PutMapping("/{id}")
    public Question update(@PathVariable Long id, @Valid @RequestBody QuestionRequest request) {
        return questionService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        questionService.delete(id);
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