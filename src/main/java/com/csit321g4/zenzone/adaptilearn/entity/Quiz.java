package com.csit321g4.zenzone.adaptilearn.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "quizzes")
@Getter
@Setter
@NoArgsConstructor
public class Quiz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String title;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "lesson_id")
    private Lesson lesson;

    @Column(unique = true)
    private String topicKey;

    private Boolean published = true;

    private Long adaptiveRuleId;

    private String adaptiveRuleName;

    private Double lowerScoreThreshold;

    private Double upperScoreThreshold;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public double effectiveLowerScoreThreshold() {
        return lowerScoreThreshold == null ? 60.0 : lowerScoreThreshold;
    }

    public double effectiveUpperScoreThreshold() {
        return upperScoreThreshold == null ? 80.0 : upperScoreThreshold;
    }
}