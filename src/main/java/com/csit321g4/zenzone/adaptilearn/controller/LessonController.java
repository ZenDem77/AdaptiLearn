package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.LessonRequest;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.service.LessonService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.security.Principal;

@RestController
@RequestMapping("/api/lessons")
public class LessonController {

    private final LessonService lessonService;

    public LessonController(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Lesson create(@Valid @RequestBody LessonRequest request, Principal principal) {
        return lessonService.create(request, principal.getName());
    }

    @GetMapping
    public List<Lesson> findAll(Principal principal) {
        return lessonService.findAll(principal.getName());
    }

    @GetMapping("/{id}")
    public Lesson findById(@PathVariable Long id, Principal principal) {
        return lessonService.findById(id, principal.getName());
    }

    @PutMapping("/{id}")
    public Lesson update(@PathVariable Long id, @Valid @RequestBody LessonRequest request, Principal principal) {
        return lessonService.update(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Principal principal) {
        lessonService.delete(id, principal.getName());
    }
}