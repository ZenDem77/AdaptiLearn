package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.TeacherPerformanceResponse;
import com.csit321g4.zenzone.adaptilearn.service.TeacherPerformanceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/teacher")
public class TeacherPerformanceController {

    private final TeacherPerformanceService performanceService;

    public TeacherPerformanceController(TeacherPerformanceService performanceService) {
        this.performanceService = performanceService;
    }

    @GetMapping("/performance")
    public TeacherPerformanceResponse getPerformance(Principal principal) {
        return performanceService.getPerformance(principal.getName());
    }
}