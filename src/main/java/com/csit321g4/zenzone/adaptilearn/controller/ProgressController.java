package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.entity.Progress;
import com.csit321g4.zenzone.adaptilearn.service.ProgressService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.security.Principal;

@RestController
@RequestMapping("/api/progress")
public class ProgressController {

    private final ProgressService progressService;

    public ProgressController(ProgressService progressService) {
        this.progressService = progressService;
    }

    @GetMapping
    public List<Progress> findAll(Principal principal,
                                  @RequestParam(required = false) Long userId,
                                  @RequestParam(required = false) Long lessonId) {
        return progressService.findAll(principal.getName(), userId, lessonId);
    }

    @GetMapping("/{id}")
    public Progress findById(@PathVariable Long id, Principal principal) {
        return progressService.findById(id, principal.getName());
    }

}
