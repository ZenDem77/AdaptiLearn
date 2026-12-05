package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.ClassroomRequest;
import com.csit321g4.zenzone.adaptilearn.entity.Classroom;
import com.csit321g4.zenzone.adaptilearn.service.ClassroomService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.security.Principal;

@RestController
@RequestMapping("/api/classrooms")
public class ClassroomController {

    private final ClassroomService classroomService;

    public ClassroomController(ClassroomService classroomService) {
        this.classroomService = classroomService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Classroom create(@Valid @RequestBody ClassroomRequest request, Principal principal) {
        return classroomService.create(request, principal.getName());
    }

    @GetMapping
    public List<Classroom> findAll(Principal principal) {
        return classroomService.findAll(principal.getName());
    }

    @GetMapping("/{id}")
    public Classroom findById(@PathVariable Long id, Principal principal) {
        return classroomService.findById(id, principal.getName());
    }

    @PutMapping("/{id}")
    public Classroom update(@PathVariable Long id, @Valid @RequestBody ClassroomRequest request, Principal principal) {
        return classroomService.update(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Principal principal) {
        classroomService.delete(id, principal.getName());
    }
}
