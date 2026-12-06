package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.QuizCreationRequest;
import com.csit321g4.zenzone.adaptilearn.dto.QuizEditQuestionRequest;
import com.csit321g4.zenzone.adaptilearn.dto.QuizEditRequest;
import com.csit321g4.zenzone.adaptilearn.dto.QuizQuestionRequest;
import com.csit321g4.zenzone.adaptilearn.dto.QuizRequest;
import com.csit321g4.zenzone.adaptilearn.dto.AdaptiveRuleSnapshot;
import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.entity.Question;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.repository.QuestionRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizAttemptRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Service
public class QuizService {

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuizAttemptRepository attemptRepository;
    private final LessonService lessonService;
    private final ResourceAuthorizationService authorizationService;
    private final AdaptiveRuleService adaptiveRuleService;

    public QuizService(QuizRepository quizRepository,
                       QuestionRepository questionRepository,
                       QuizAttemptRepository attemptRepository,
                       LessonService lessonService,
                       ResourceAuthorizationService authorizationService,
                       AdaptiveRuleService adaptiveRuleService) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.lessonService = lessonService;
        this.authorizationService = authorizationService;
        this.adaptiveRuleService = adaptiveRuleService;
    }

    @Transactional
    public Quiz createWithQuestions(QuizCreationRequest request, String email) {
        List<Question> questions = new ArrayList<>();
        for (QuizQuestionRequest questionRequest : request.questions()) {
            validateQuestionChoices(questionRequest.options(), questionRequest.correctAnswer());

            Question question = new Question();
            question.setText(questionRequest.text());
            question.setOptions(new ArrayList<>(questionRequest.options()));
            question.setCorrectAnswer(questionRequest.correctAnswer());
            question.setDifficulty(questionRequest.difficulty());
            question.setSkillTag(questionRequest.skillTag());
            question.setGradeBand(questionRequest.gradeBand());
            questions.add(question);
        }
        validateDifficultyLevels(questions);

        Quiz quiz = new Quiz();
        quiz.setTitle(request.title());
        quiz.setLesson(lessonService.findById(request.lessonId(), email));
        applyAdaptiveRule(quiz, request.adaptiveRuleId(), email);
        quiz.setPublished(false);
        quiz = quizRepository.save(quiz);

        for (Question question : questions) {
            question.setQuiz(quiz);
        }
        questionRepository.saveAll(questions);
        return quiz;
    }

    public List<Quiz> findAll() {
        return quizRepository.findAll();
    }

    public List<Quiz> findByLesson(Long lessonId) {
        return quizRepository.findByLessonId(lessonId);
    }

    public List<Quiz> findAllVisibleTo(String email, Long lessonId) {
        List<Quiz> quizzes = lessonId == null ? findAll() : findByLesson(lessonId);
        return quizzes.stream().filter(quiz -> authorizationService.canReadQuiz(email, quiz)).toList();
    }

    public Quiz findByIdVisibleTo(Long id, String email) {
        Quiz quiz = findById(id);
        if (!authorizationService.canReadQuiz(email, quiz)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found");
        }
        return quiz;
    }

    public boolean canRead(String email, Quiz quiz) {
        return authorizationService.canReadQuiz(email, quiz);
    }

    public boolean isTeacher(String email) {
        return authorizationService.isTeacher(email);
    }

    public void requireTeacherOwnsQuiz(String email, Quiz quiz) {
        authorizationService.requireTeacherOwnsQuiz(email, quiz);
    }

    public boolean canManageQuiz(String email, Quiz quiz) {
        return authorizationService.canReadQuiz(email, quiz)
                && authorizationService.isTeacher(email);
    }

    public void assertCanEdit(Quiz quiz) {
        if (quiz.getTopicKey() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Premade quizzes cannot be edited");
        }
        if (Boolean.TRUE.equals(quiz.getPublished())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Unpublish this quiz before editing");
        }
        if (attemptRepository.existsByQuizIdAndLearnerSubmissionTrue(quiz.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This quiz cannot be edited after a student attempt");
        }
    }

    public void validateDifficultyLevels(Long quizId) {
        validateDifficultyLevels(questionRepository.findByQuizId(quizId));
    }

    public void assertCanEdit(Quiz quiz, String email) {
        authorizationService.requireTeacherOwnsQuiz(email, quiz);
        assertCanEdit(quiz);
    }

    public Quiz publish(Long id, String email) {
        Quiz quiz = findById(id);
        authorizationService.requireTeacherOwnsQuiz(email, quiz);
        assertTeacherManaged(quiz);
        validateDifficultyLevels(questionRepository.findByQuizId(id));
        quiz.setPublished(true);
        return quizRepository.save(quiz);
    }

    public Quiz unpublish(Long id, String email) {
        Quiz quiz = findById(id);
        authorizationService.requireTeacherOwnsQuiz(email, quiz);
        assertTeacherManaged(quiz);
        if (attemptRepository.existsByQuizIdAndLearnerSubmissionTrue(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This quiz cannot be unpublished after a student attempt");
        }
        quiz.setPublished(false);
        return quizRepository.save(quiz);
    }

    public Quiz findById(Long id) {
        return quizRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found"));
    }

    public Quiz update(Long id, QuizRequest request, String email) {
        Quiz quiz = findById(id);
        assertCanEdit(quiz, email);
        validateDifficultyLevels(questionRepository.findByQuizId(id));
        apply(quiz, request, email);
        return quizRepository.save(quiz);
    }

    @Transactional
    public void delete(Long id, String email) {
        Quiz quiz = findById(id);
        authorizationService.requireTeacherOwnsQuiz(email, quiz);
        assertTeacherManaged(quiz);
        if (attemptRepository.existsByQuizIdAndLearnerSubmissionTrue(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This quiz cannot be deleted after a student attempt");
        }
        attemptRepository.deleteAll(attemptRepository.findByQuizId(id));
        questionRepository.deleteAll(questionRepository.findByQuizId(id));
        quizRepository.delete(quiz);
    }

    private void assertTeacherManaged(Quiz quiz) {
        if (quiz.getTopicKey() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Premade quizzes cannot be changed");
        }
    }

    private void apply(Quiz quiz, QuizEditRequest request, String email) {
        Lesson lesson = lessonService.findById(request.lessonId(), email);
        assertCanEdit(quiz, email);

        List<Question> existingQuestions = questionRepository.findByQuizId(quiz.getId());
        java.util.Map<Long, Question> remainingQuestions = existingQuestions.stream()
                .collect(java.util.stream.Collectors.toMap(Question::getId, question -> question));
        List<Question> updatedQuestions = new ArrayList<>();

        for (QuizEditQuestionRequest questionRequest : request.questions()) {
            validateQuestionChoices(questionRequest.options(), questionRequest.correctAnswer());
            Question question;
            if (questionRequest.id() == null) {
                question = new Question();
                question.setQuiz(quiz);
            } else {
                question = remainingQuestions.remove(questionRequest.id());
                if (question == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A question does not belong to this quiz");
                }
            }
            applyQuestion(question, questionRequest);
            updatedQuestions.add(question);
        }
        validateDifficultyLevels(updatedQuestions);

        quiz.setTitle(request.title());
        quiz.setLesson(lesson);
        if (request.adaptiveRuleId() != null
                && !Objects.equals(request.adaptiveRuleId(), quiz.getAdaptiveRuleId())) {
            applyAdaptiveRule(quiz, request.adaptiveRuleId(), email);
        }
        quizRepository.save(quiz);
        questionRepository.deleteAll(remainingQuestions.values());
        questionRepository.saveAll(updatedQuestions);
    }

    @Transactional
    public Quiz updateWithQuestions(Long id, QuizEditRequest request, String email) {
        Quiz quiz = findById(id);
        assertCanEdit(quiz, email);
        apply(quiz, request, email);
        return quiz;
    }

    private void apply(Quiz quiz, QuizRequest request, String email) {
        Lesson lesson = lessonService.findById(request.lessonId(), email);
        quiz.setTitle(request.title());
        quiz.setLesson(lesson);
        if (request.adaptiveRuleId() != null
                && !Objects.equals(request.adaptiveRuleId(), quiz.getAdaptiveRuleId())) {
            applyAdaptiveRule(quiz, request.adaptiveRuleId(), email);
        }
    }

    private void applyAdaptiveRule(Quiz quiz, Long adaptiveRuleId, String email) {
        AdaptiveRuleSnapshot snapshot = adaptiveRuleService.snapshotForQuiz(adaptiveRuleId, email);
        quiz.setAdaptiveRuleId(snapshot.id());
        quiz.setAdaptiveRuleName(snapshot.name());
        quiz.setLowerScoreThreshold(snapshot.lowerThreshold());
        quiz.setUpperScoreThreshold(snapshot.upperThreshold());
    }

    private void validateQuestionChoices(List<String> options, String correctAnswer) {
        if (new HashSet<>(options).size() != options.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question options must be unique");
        }
        if (!options.contains(correctAnswer)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correct answer must be one of the options");
        }
    }

    private void validateDifficultyLevels(List<Question> questions) {
        EnumSet<Difficulty> present = EnumSet.noneOf(Difficulty.class);
        questions.stream()
                .map(Question::getDifficulty)
                .forEach(present::add);
        List<String> missing = new ArrayList<>();
        for (Difficulty difficulty : Difficulty.values()) {
            if (!present.contains(difficulty)) {
                missing.add(switch (difficulty) {
                    case EASY -> "Foundation";
                    case MEDIUM -> "Growing";
                    case HARD -> "Challenge";
                });
            }
        }
        if (!missing.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Add at least one question to each difficulty level. Missing: " + String.join(", ", missing));
        }
    }

    private void applyQuestion(Question question, QuizEditQuestionRequest request) {
        question.setText(request.text());
        question.setOptions(new ArrayList<>(request.options()));
        question.setCorrectAnswer(request.correctAnswer());
        question.setDifficulty(request.difficulty());
        question.setSkillTag(request.skillTag());
        question.setGradeBand(request.gradeBand());
    }
}