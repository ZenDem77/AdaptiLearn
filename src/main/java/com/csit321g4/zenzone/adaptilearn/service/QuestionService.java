package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.QuestionRequest;
import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Question;
import com.csit321g4.zenzone.adaptilearn.repository.QuestionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class QuestionService {

    private final QuestionRepository questionRepository;
    private final QuizService quizService;

    public QuestionService(QuestionRepository questionRepository, QuizService quizService) {
        this.questionRepository = questionRepository;
        this.quizService = quizService;
    }

    @Transactional
    public Question create(QuestionRequest request, String email) {
        Question question = new Question();
        apply(question, request, email);
        Question saved = questionRepository.save(question);
        quizService.validateDifficultyLevels(saved.getQuiz().getId());
        return saved;
    }

    public List<Question> findAll() {
        return questionRepository.findAll();
    }

    public List<Question> findByDifficulty(Difficulty difficulty) {
        return questionRepository.findByDifficulty(difficulty);
    }

    public List<Question> findByQuiz(Long quizId, Difficulty difficulty) {
        return difficulty == null
                ? questionRepository.findByQuizId(quizId)
                : questionRepository.findByQuizIdAndDifficulty(quizId, difficulty);
    }

    public boolean canRead(String email, com.csit321g4.zenzone.adaptilearn.entity.Quiz quiz) {
        return quizService.canRead(email, quiz);
    }

    public boolean isTeacher(String email) {
        return quizService.isTeacher(email);
    }

    public Question findById(Long id) {
        return questionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
    }

    @Transactional
    public Question update(Long id, QuestionRequest request, String email) {
        Question question = findById(id);
        Long originalQuizId = question.getQuiz().getId();
        quizService.assertCanEdit(question.getQuiz(), email);
        apply(question, request, email);
        Question saved = questionRepository.save(question);
        quizService.validateDifficultyLevels(originalQuizId);
        if (!originalQuizId.equals(saved.getQuiz().getId())) {
            quizService.validateDifficultyLevels(saved.getQuiz().getId());
        }
        return saved;
    }

    @Transactional
    public void delete(Long id, String email) {
        Question question = findById(id);
        quizService.assertCanEdit(question.getQuiz(), email);
        Long quizId = question.getQuiz().getId();
        questionRepository.delete(question);
        quizService.validateDifficultyLevels(quizId);
    }

    private void apply(Question question, QuestionRequest request, String email) {
        var quiz = quizService.findById(request.quizId());
        quizService.assertCanEdit(quiz, email);
        if (!request.options().contains(request.correctAnswer())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correct answer must be one of the options");
        }
        question.setText(request.text());
        question.setOptions(new ArrayList<>(request.options()));
        question.setCorrectAnswer(request.correctAnswer());
        question.setDifficulty(request.difficulty());
        question.setSkillTag(request.skillTag());
        question.setGradeBand(request.gradeBand());
        question.setQuiz(quiz);
    }
}