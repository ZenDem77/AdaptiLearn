package com.csit321g4.zenzone.adaptilearn.dto;

public record AdaptiveRuleResponse(
        Long id,
        String name,
        double lowerThreshold,
        double upperThreshold,
        boolean defaultRule
) {
}
