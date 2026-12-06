package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.AdaptiveRuleRequest;
import com.csit321g4.zenzone.adaptilearn.dto.AdaptiveRuleResponse;
import com.csit321g4.zenzone.adaptilearn.dto.AdaptiveRuleSnapshot;
import com.csit321g4.zenzone.adaptilearn.entity.AdaptiveRule;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.AdaptiveRuleRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class AdaptiveRuleService {

    public static final long DEFAULT_RULE_ID = 0L;
    public static final String DEFAULT_RULE_NAME = "Default rule";
    public static final double DEFAULT_LOWER_THRESHOLD = 60.0;
    public static final double DEFAULT_UPPER_THRESHOLD = 80.0;

    private final AdaptiveRuleRepository adaptiveRuleRepository;
    private final QuizRepository quizRepository;
    private final ResourceAuthorizationService authorizationService;

    public AdaptiveRuleService(AdaptiveRuleRepository adaptiveRuleRepository,
                               QuizRepository quizRepository,
                               ResourceAuthorizationService authorizationService) {
        this.adaptiveRuleRepository = adaptiveRuleRepository;
        this.quizRepository = quizRepository;
        this.authorizationService = authorizationService;
    }

    public AdaptiveRuleResponse create(AdaptiveRuleRequest request, String email) {
        User owner = authorizationService.requireTeacher(email);
        validateThresholds(request);

        AdaptiveRule rule = new AdaptiveRule();
        rule.setOwner(owner);
        apply(rule, request);
        return toResponse(adaptiveRuleRepository.save(rule));
    }

    public List<AdaptiveRuleResponse> findAll(String email) {
        User owner = authorizationService.requireTeacher(email);
        List<AdaptiveRuleResponse> rules = new ArrayList<>();
        rules.add(defaultRule());
        adaptiveRuleRepository.findByOwnerIdOrderById(owner.getId()).stream()
                .map(this::toResponse)
                .forEach(rules::add);
        return rules;
    }

    public AdaptiveRuleResponse findById(Long id, String email) {
        if (isDefaultRule(id)) {
            authorizationService.requireTeacher(email);
            return defaultRule();
        }
        return toResponse(findOwnedRule(id, email));
    }

    public AdaptiveRuleResponse update(Long id, AdaptiveRuleRequest request, String email) {
        validateThresholds(request);
        AdaptiveRule rule = findOwnedRule(id, email);
        apply(rule, request);
        return toResponse(adaptiveRuleRepository.save(rule));
    }

    @Transactional
    public void delete(Long id, String email) {
        AdaptiveRule rule = findOwnedRule(id, email);
        for (Quiz quiz : quizRepository.findByAdaptiveRuleId(id)) {
            applyDefaultRule(quiz);
        }
        adaptiveRuleRepository.delete(rule);
    }

    public AdaptiveRuleSnapshot snapshotForQuiz(Long id, String email) {
        if (id == null || isDefaultRule(id)) {
            authorizationService.requireTeacher(email);
            return defaultSnapshot();
        }
        AdaptiveRule rule = findOwnedRule(id, email);
        AdaptiveRuleResponse response = toResponse(rule);
        return new AdaptiveRuleSnapshot(
                response.id(),
                response.name(),
                response.lowerThreshold(),
                response.upperThreshold());
    }

    private AdaptiveRule findOwnedRule(Long id, String email) {
        if (isDefaultRule(id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "The default adaptive rule cannot be changed");
        }
        User teacher = authorizationService.requireTeacher(email);
        return adaptiveRuleRepository.findByIdAndOwnerId(id, teacher.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Adaptive rule not found"));
    }

    private void apply(AdaptiveRule rule, AdaptiveRuleRequest request) {
        rule.setName(request.name().trim());
        rule.setMinSkillLevel(request.lowerThreshold());
        rule.setThresholdScore(request.upperThreshold());
        rule.setQuiz(null);
    }

    private void validateThresholds(AdaptiveRuleRequest request) {
        if (request.lowerThreshold() >= request.upperThreshold()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The lower score cutoff must be less than the upper score cutoff");
        }
    }

    private AdaptiveRuleResponse toResponse(AdaptiveRule rule) {
        double lower = rule.getMinSkillLevel();
        double upper = rule.getThresholdScore();
        if (lower >= upper) {
            lower = DEFAULT_LOWER_THRESHOLD;
            upper = DEFAULT_UPPER_THRESHOLD;
        }
        String name = rule.getName() == null || rule.getName().isBlank()
                ? "Existing rule " + rule.getId()
                : rule.getName();
        return new AdaptiveRuleResponse(rule.getId(), name, lower, upper, false);
    }

    private AdaptiveRuleResponse defaultRule() {
        return new AdaptiveRuleResponse(
                DEFAULT_RULE_ID,
                DEFAULT_RULE_NAME,
                DEFAULT_LOWER_THRESHOLD,
                DEFAULT_UPPER_THRESHOLD,
                true);
    }

    private AdaptiveRuleSnapshot defaultSnapshot() {
        return new AdaptiveRuleSnapshot(
                DEFAULT_RULE_ID,
                DEFAULT_RULE_NAME,
                DEFAULT_LOWER_THRESHOLD,
                DEFAULT_UPPER_THRESHOLD);
    }

    private void applyDefaultRule(Quiz quiz) {
        AdaptiveRuleSnapshot fallback = defaultSnapshot();
        quiz.setAdaptiveRuleId(fallback.id());
        quiz.setAdaptiveRuleName(fallback.name());
        quiz.setLowerScoreThreshold(fallback.lowerThreshold());
        quiz.setUpperScoreThreshold(fallback.upperThreshold());
        quizRepository.save(quiz);
    }

    private boolean isDefaultRule(Long id) {
        return id != null && id == DEFAULT_RULE_ID;
    }
}
