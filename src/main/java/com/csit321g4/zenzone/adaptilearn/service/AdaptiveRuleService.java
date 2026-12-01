package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.AdaptiveRuleRequest;
import com.csit321g4.zenzone.adaptilearn.entity.AdaptiveRule;
import com.csit321g4.zenzone.adaptilearn.repository.AdaptiveRuleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AdaptiveRuleService {

    private final AdaptiveRuleRepository adaptiveRuleRepository;
    private final QuizService quizService;

    public AdaptiveRuleService(AdaptiveRuleRepository adaptiveRuleRepository, QuizService quizService) {
        this.adaptiveRuleRepository = adaptiveRuleRepository;
        this.quizService = quizService;
    }

    public AdaptiveRule create(AdaptiveRuleRequest request, String email) {
        return adaptiveRuleRepository.save(apply(new AdaptiveRule(), request, email));
    }

    public List<AdaptiveRule> findAll(String email) {
        return adaptiveRuleRepository.findAll().stream()
                .filter(rule -> quizService.canManageQuiz(email, rule.getQuiz()))
                .toList();
    }

    public AdaptiveRule findById(Long id, String email) {
        AdaptiveRule rule = adaptiveRuleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Adaptive rule not found"));
        quizService.requireTeacherOwnsQuiz(email, rule.getQuiz());
        return rule;
    }

    public AdaptiveRule update(Long id, AdaptiveRuleRequest request, String email) {
        return adaptiveRuleRepository.save(apply(findById(id, email), request, email));
    }

    public void delete(Long id, String email) {
        adaptiveRuleRepository.delete(findById(id, email));
    }

    private AdaptiveRule apply(AdaptiveRule adaptiveRule, AdaptiveRuleRequest request, String email) {
        var quiz = quizService.findById(request.quizId());
        quizService.requireTeacherOwnsQuiz(email, quiz);
        adaptiveRule.setQuiz(quiz);
        adaptiveRule.setMinSkillLevel(request.minSkillLevel());
        adaptiveRule.setThresholdScore(request.thresholdScore());
        return adaptiveRule;
    }
}
