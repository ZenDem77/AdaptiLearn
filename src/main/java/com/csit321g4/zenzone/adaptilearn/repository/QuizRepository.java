package com.csit321g4.zenzone.adaptilearn.repository;

import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    List<Quiz> findByLessonId(Long lessonId);

    boolean existsByLessonId(Long lessonId);

    List<Quiz> findByAdaptiveRuleId(Long adaptiveRuleId);

    Optional<Quiz> findByTopicKey(String topicKey);
}