package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.AdaptiveRuleRequest;
import com.csit321g4.zenzone.adaptilearn.dto.AdaptiveRuleResponse;
import com.csit321g4.zenzone.adaptilearn.service.AdaptiveRuleService;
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
@RequestMapping("/api/adaptive-rules")
public class AdaptiveRuleController {

    private final AdaptiveRuleService adaptiveRuleService;

    public AdaptiveRuleController(AdaptiveRuleService adaptiveRuleService) {
        this.adaptiveRuleService = adaptiveRuleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdaptiveRuleResponse create(@Valid @RequestBody AdaptiveRuleRequest request, Principal principal) {
        return adaptiveRuleService.create(request, principal.getName());
    }

    @GetMapping
    public List<AdaptiveRuleResponse> findAll(Principal principal) {
        return adaptiveRuleService.findAll(principal.getName());
    }

    @GetMapping("/{id}")
    public AdaptiveRuleResponse findById(@PathVariable Long id, Principal principal) {
        return adaptiveRuleService.findById(id, principal.getName());
    }

    @PutMapping("/{id}")
    public AdaptiveRuleResponse update(
            @PathVariable Long id,
            @Valid @RequestBody AdaptiveRuleRequest request,
            Principal principal) {
        return adaptiveRuleService.update(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Principal principal) {
        adaptiveRuleService.delete(id, principal.getName());
    }
}
