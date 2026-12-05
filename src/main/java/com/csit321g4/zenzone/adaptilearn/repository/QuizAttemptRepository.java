package com.csit321g4.zenzone.adaptilearn.repository;

import com.csit321g4.zenzone.adaptilearn.entity.QuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {

    List<QuizAttempt> findByStudentIdOrderBySubmittedAtDesc(Long studentId);

    List<QuizAttempt> findByQuizId(Long quizId);

    boolean existsByQuizIdAndLearnerSubmissionTrue(Long quizId);

    @Query("""
            select attempt from QuizAttempt attempt
            where attempt.quiz.lesson.id in :lessonIds
              and attempt.learnerSubmission = true
            """)
    List<QuizAttempt> findLearnerSubmissionsForLessons(@Param("lessonIds") List<Long> lessonIds);

    Optional<QuizAttempt> findFirstByStudentIdAndQuizIdAndLearnerSubmissionTrueOrderBySubmittedAtDescIdDesc(
            Long studentId, Long quizId);
}