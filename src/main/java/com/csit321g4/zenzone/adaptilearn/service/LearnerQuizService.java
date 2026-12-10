package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.LearnerQuestionResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerLessonQuizAttemptResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerLessonProgressResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerLessonQuizResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerQuizAttemptRequest;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerQuizAttemptResponse;
import com.csit321g4.zenzone.adaptilearn.dto.LearnerQuizResponse;
import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Question;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.entity.QuizAttempt;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.QuestionRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizAttemptRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class LearnerQuizService {

    public static final int QUESTIONS_PER_ATTEMPT = 10;

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuizAttemptRepository attemptRepository;
    private final UserService userService;
    private final ResourceAuthorizationService authorizationService;

    public LearnerQuizService(QuizRepository quizRepository,
                              QuestionRepository questionRepository,
                              QuizAttemptRepository attemptRepository,
                              UserService userService,
                              ResourceAuthorizationService authorizationService) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.userService = userService;
        this.authorizationService = authorizationService;
    }

    public List<LearnerQuizResponse> findQuizzes(String email) {
        User student = requireStudent(email);
        return quizRepository.findAll().stream()
                .filter(quiz -> quiz.getTopicKey() != null)
                .sorted((first, second) -> first.getTitle().compareTo(second.getTitle()))
                .map(quiz -> toResponse(quiz, currentDifficulty(student, quiz)))
                .toList();
    }

    public List<LearnerLessonQuizResponse> findLessonQuizzes(String email) {
        User student = requireStudent(email);
        return availableLessonQuizzes(email).stream()
                .sorted((first, second) -> first.getTitle().compareTo(second.getTitle()))
                .map(quiz -> toLessonQuizResponse(quiz, currentLessonDifficulty(student, quiz)))
                .toList();
    }

    public List<LearnerLessonProgressResponse> findLessonProgress(String email) {
        User student = requireStudent(email);
        Map<Long, List<Quiz>> quizzesByLesson = availableLessonQuizzes(email).stream()
                .collect(Collectors.groupingBy(quiz -> quiz.getLesson().getId()));
        Map<Long, List<QuizAttempt>> attemptsByQuiz = attemptRepository
                .findByStudentIdOrderBySubmittedAtDesc(student.getId()).stream()
                .filter(attempt -> Boolean.TRUE.equals(attempt.getLearnerSubmission()))
                .collect(Collectors.groupingBy(attempt -> attempt.getQuiz().getId()));

        return quizzesByLesson.values().stream()
                .map(quizzes -> {
                    Quiz firstQuiz = quizzes.get(0);
                    int completedLevels = quizzes.stream()
                            .mapToInt(quiz -> highestPassedLevel(
                                    quiz,
                                    attemptsByQuiz.getOrDefault(quiz.getId(), List.of())))
                            .sum();
                    int totalLevels = quizzes.size() * Difficulty.values().length;
                    double progressPercent = Math.round(completedLevels * 10000.0 / totalLevels) / 100.0;
                    return new LearnerLessonProgressResponse(
                            firstQuiz.getLesson().getId(),
                            firstQuiz.getLesson().getTitle(),
                            completedLevels,
                            totalLevels,
                            progressPercent);
                })
                .sorted(java.util.Comparator.comparing(
                        LearnerLessonProgressResponse::lessonTitle,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public LearnerQuizAttemptResponse submit(String email, LearnerQuizAttemptRequest request) {
        User student = requireStudent(email);
        Quiz quiz = quizRepository.findById(request.quizId())
                .filter(candidate -> candidate.getTopicKey() != null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Premade quiz not found"));
        Difficulty expectedDifficulty = currentDifficulty(student, quiz);
        if (request.difficulty() != expectedDifficulty) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Take this quiz at your current difficulty");
        }
        List<Question> pool = questionRepository.findByQuizIdAndDifficulty(quiz.getId(), request.difficulty());
        if (pool.size() < QUESTIONS_PER_ATTEMPT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This quiz does not have enough questions at that difficulty");
        }
        if (request.answers().size() != QUESTIONS_PER_ATTEMPT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Submit exactly 10 answers; leave unanswered answers blank");
        }

        Map<Long, Question> eligibleQuestions = pool.stream()
                .collect(java.util.stream.Collectors.toMap(Question::getId, question -> question));
        int correct = 0;
        for (Map.Entry<Long, String> answer : request.answers().entrySet()) {
            Question question = eligibleQuestions.get(answer.getKey());
            if (question == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An answer does not belong to this quiz and difficulty");
            }
            if (Objects.equals(question.getCorrectAnswer(), answer.getValue())) {
                correct++;
            }
        }

        double percent = Math.round(correct * 10000.0 / QUESTIONS_PER_ATTEMPT) / 100.0;
        Difficulty next = adapt(request.difficulty(), percent);
        QuizAttempt attempt = new QuizAttempt();
        attempt.setStudent(student);
        attempt.setQuiz(quiz);
        attempt.setDifficulty(request.difficulty());
        attempt.setCorrectCount(correct);
        attempt.setTotalQuestions(QUESTIONS_PER_ATTEMPT);
        attempt.setScorePercent(percent);
        attempt.setCompletionTimeSeconds(request.completionTimeSeconds());
        attempt.setLearnerSubmission(true);
        attemptRepository.save(attempt);

        return new LearnerQuizAttemptResponse(correct, QUESTIONS_PER_ATTEMPT, percent, request.difficulty(), next);
    }

    public LearnerLessonQuizAttemptResponse submitLessonQuiz(
            String email,
            LearnerQuizAttemptRequest request) {
        User student = requireStudent(email);
        Quiz quiz = quizRepository.findById(request.quizId())
                .filter(candidate -> candidate.getLesson() != null && Boolean.TRUE.equals(candidate.getPublished()))
                .filter(candidate -> authorizationService.canReadLesson(email, candidate.getLesson()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson quiz not found"));
        Difficulty expectedDifficulty = currentLessonDifficulty(student, quiz);
        if (request.difficulty() != expectedDifficulty) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Take this lesson quiz at your current difficulty");
        }
        List<Question> pool = questionRepository.findByQuizIdAndDifficulty(quiz.getId(), request.difficulty());
        if (pool.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This lesson quiz has no questions at that difficulty");
        }

        Map<Long, Question> eligibleQuestions = pool.stream()
                .collect(java.util.stream.Collectors.toMap(Question::getId, question -> question));
        if (!eligibleQuestions.keySet().equals(request.answers().keySet())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Submit one answer for every question in this quiz level");
        }

        int correct = 0;
        for (Map.Entry<Long, String> answer : request.answers().entrySet()) {
            if (Objects.equals(eligibleQuestions.get(answer.getKey()).getCorrectAnswer(), answer.getValue())) {
                correct++;
            }
        }

        double percent = Math.round(correct * 10000.0 / pool.size()) / 100.0;
        Difficulty nextDifficulty = availableLessonDifficulty(
                quiz,
                adapt(request.difficulty(), percent, quiz.effectiveLowerScoreThreshold(), quiz.effectiveUpperScoreThreshold()));
        QuizAttempt attempt = new QuizAttempt();
        attempt.setStudent(student);
        attempt.setQuiz(quiz);
        attempt.setDifficulty(request.difficulty());
        attempt.setCorrectCount(correct);
        attempt.setTotalQuestions(pool.size());
        attempt.setScorePercent(percent);
        attempt.setCompletionTimeSeconds(request.completionTimeSeconds());
        attempt.setLearnerSubmission(true);
        attemptRepository.save(attempt);

        return new LearnerLessonQuizAttemptResponse(
                correct,
                pool.size(),
                percent,
                request.completionTimeSeconds(),
                quiz.effectiveLowerScoreThreshold(),
                quiz.effectiveUpperScoreThreshold(),
                request.difficulty(),
                nextDifficulty);
    }

    private LearnerQuizResponse toResponse(Quiz quiz, Difficulty current) {
        return new LearnerQuizResponse(quiz.getId(), quiz.getTitle(), current, questionPools(quiz));
    }

    private List<Quiz> availableLessonQuizzes(String email) {
        return quizRepository.findAll().stream()
                .filter(quiz -> quiz.getLesson() != null
                        && Boolean.TRUE.equals(quiz.getPublished())
                        && authorizationService.canReadLesson(email, quiz.getLesson()))
                .toList();
    }

    private LearnerLessonQuizResponse toLessonQuizResponse(Quiz quiz, Difficulty currentDifficulty) {
        return new LearnerLessonQuizResponse(
                quiz.getId(),
                quiz.getTitle(),
                quiz.getLesson().getId(),
                quiz.getLesson().getTitle(),
                currentDifficulty,
                quiz.effectiveLowerScoreThreshold(),
                quiz.effectiveUpperScoreThreshold(),
                questionPools(quiz));
    }

    private Difficulty currentLessonDifficulty(User student, Quiz quiz) {
        Difficulty recommended = attemptRepository
                .findFirstByStudentIdAndQuizIdAndLearnerSubmissionTrueOrderBySubmittedAtDescIdDesc(
                        student.getId(), quiz.getId())
                .map(attempt -> adapt(
                        attempt.getDifficulty(),
                        attempt.getScorePercent(),
                        quiz.effectiveLowerScoreThreshold(),
                        quiz.effectiveUpperScoreThreshold()))
                .orElse(Difficulty.MEDIUM);
        return availableLessonDifficulty(quiz, recommended);
    }

    private Difficulty availableLessonDifficulty(Quiz quiz, Difficulty recommended) {
        List<Difficulty> available = java.util.Arrays.stream(Difficulty.values())
                .filter(difficulty -> !questionRepository
                        .findByQuizIdAndDifficulty(quiz.getId(), difficulty).isEmpty())
                .toList();
        return available.stream()
                .min(Comparator.comparingInt(difficulty ->
                        Math.abs(difficulty.ordinal() - recommended.ordinal())))
                .orElse(recommended);
    }

    private Map<Difficulty, List<LearnerQuestionResponse>> questionPools(Quiz quiz) {
        Map<Difficulty, List<LearnerQuestionResponse>> pools = new EnumMap<>(Difficulty.class);
        for (Difficulty difficulty : Difficulty.values()) {
            List<LearnerQuestionResponse> questions = questionRepository
                    .findByQuizIdAndDifficulty(quiz.getId(), difficulty)
                    .stream()
                    .map(question -> {
                        List<String> options = new ArrayList<>(question.getOptions());
                        Collections.shuffle(options);
                        return new LearnerQuestionResponse(
                                question.getId(),
                                question.getText(),
                                options,
                                question.getSkillTag(),
                                question.getGradeBand());
                    })
                    .toList();
            pools.put(difficulty, questions);
        }
        return pools;
    }

    private Difficulty currentDifficulty(User student, Quiz quiz) {
        return attemptRepository.findFirstByStudentIdAndQuizIdAndLearnerSubmissionTrueOrderBySubmittedAtDescIdDesc(
                        student.getId(), quiz.getId())
                .map(attempt -> adapt(attempt.getDifficulty(), attempt.getScorePercent()))
                .orElse(Difficulty.MEDIUM);
    }

    private int highestPassedLevel(Quiz quiz, List<QuizAttempt> attempts) {
        return attempts.stream()
                .filter(attempt -> attempt.getScorePercent() >= quiz.effectiveLowerScoreThreshold())
                .mapToInt(attempt -> attempt.getDifficulty().ordinal() + 1)
                .max()
                .orElse(0);
    }

    static Difficulty adapt(Difficulty current, double scorePercent) {
        return adapt(current, scorePercent, 60.0, 80.0);
    }

    static Difficulty adapt(Difficulty current, double scorePercent, double lowerThreshold, double upperThreshold) {
        if (scorePercent < lowerThreshold) {
            return current == Difficulty.HARD ? Difficulty.MEDIUM : Difficulty.EASY;
        }
        if (scorePercent > upperThreshold) {
            return current == Difficulty.EASY ? Difficulty.MEDIUM : Difficulty.HARD;
        }
        return current;
    }

    private User requireStudent(String email) {
        User student = userService.findByEmail(email);
        if (student.getRole() != Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only student accounts can take quizzes");
        }
        return student;
    }
}
