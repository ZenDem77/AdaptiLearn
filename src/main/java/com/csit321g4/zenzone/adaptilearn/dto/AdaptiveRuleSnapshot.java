package com.csit321g4.zenzone.adaptilearn.dto;

public record AdaptiveRuleSnapshot(
        Long id,
        String name,
        double lowerThreshold,
        double upperThreshold
) {
}
