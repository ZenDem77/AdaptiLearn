package com.csit321g4.zenzone.adaptilearn;

import com.csit321g4.zenzone.adaptilearn.entity.AdaptiveRule;
import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Classroom;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.entity.Question;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.entity.QuizAttempt;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.AdaptiveRuleRepository;
import com.csit321g4.zenzone.adaptilearn.repository.ClassroomRepository;
import com.csit321g4.zenzone.adaptilearn.repository.LessonRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuestionRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizAttemptRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizRepository;
import com.csit321g4.zenzone.adaptilearn.repository.RememberedAccountRepository;
import com.csit321g4.zenzone.adaptilearn.repository.UserRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LearnerQuizIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private QuizRepository quizRepository;

    @Autowired
    private QuizAttemptRepository attemptRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AdaptiveRuleRepository adaptiveRuleRepository;

    @Autowired
    private RememberedAccountRepository rememberedAccountRepository;

    @Autowired
    private ClassroomRepository classroomRepository;

    @Autowired
    private LessonRepository lessonRepository;

    private Quiz lessonQuizFixture;
    private Quiz additionalLessonQuizFixture;
    private Lesson lessonFixture;
    private Classroom classroomFixture;
    private User teacherFixture;

    @BeforeEach
    void clearLearnerData() {
        rememberedAccountRepository.deleteAll();
        adaptiveRuleRepository.deleteAll();
        attemptRepository.deleteAll();
        userRepository.deleteAll();
    }

    @AfterEach
    void cleanLessonQuizFixture() {
        rememberedAccountRepository.deleteAll();
        adaptiveRuleRepository.deleteAll();
        if (additionalLessonQuizFixture != null) {
            attemptRepository.deleteAll(attemptRepository.findByQuizId(additionalLessonQuizFixture.getId()));
            quizRepository.delete(additionalLessonQuizFixture);
            additionalLessonQuizFixture = null;
        }
        if (lessonQuizFixture != null) {
            attemptRepository.deleteAll(attemptRepository.findByQuizId(lessonQuizFixture.getId()));
            questionRepository.deleteAll(questionRepository.findByQuizId(lessonQuizFixture.getId()));
            quizRepository.delete(lessonQuizFixture);
            lessonQuizFixture = null;
        }
        if (lessonFixture != null) {
            lessonRepository.delete(lessonFixture);
            lessonFixture = null;
        }
        if (classroomFixture != null) {
            classroomRepository.delete(classroomFixture);
            classroomFixture = null;
        }
        if (teacherFixture != null) {
            userRepository.delete(teacherFixture);
            teacherFixture = null;
        }
        userRepository.findByEmailIgnoreCase("lesson-learner@example.com")
                .ifPresent(userRepository::delete);
    }

    @Test
    void premadeQuizzesHaveThreeTwelveQuestionPoolsWithoutAnswerKeys() throws Exception {
        MockHttpSession session = registerAndLogin("learner@example.com", "STUDENT");
        String response = mockMvc.perform(get("/api/learning/quizzes").session(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode quizzes = objectMapper.readTree(response);
        assertThat(quizzes).hasSize(3);
        for (JsonNode quiz : quizzes) {
            assertThat(quiz.path("currentDifficulty").asText()).isEqualTo("MEDIUM");
            for (Difficulty difficulty : Difficulty.values()) {
                JsonNode pool = quiz.path("questionPools").path(difficulty.name());
                assertThat(pool).hasSize(12);
                for (JsonNode question : pool) {
                    assertThat(question.has("correctAnswer")).isFalse();
                    assertThat(question.path("skillTag").asText()).isNotBlank();
                    assertThat(question.path("gradeBand").asText()).isNotBlank();
                }
                for (Question question : questionRepository.findByQuizIdAndDifficulty(
                        quiz.path("id").asLong(), difficulty)) {
                    assertThat(question.getOptions()).contains(question.getCorrectAnswer());
                    assertThat(question.getOptions()).doesNotHaveDuplicates();
                }
            }
        }

        mockMvc.perform(get("/api/questions").session(session))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(objectMapper.readTree(result.getResponse().getContentAsString())
                        .get(0).has("correctAnswer")).isFalse());
    }

    @Test
    void scoreBoundariesAdaptByOneTierAndTrackEachTopicSeparately() throws Exception {
        MockHttpSession session = registerAndLogin("adaptive@example.com", "STUDENT");
        Quiz numberQuiz = quizRepository.findByTopicKey("number-operations").orElseThrow();
        Quiz algebraQuiz = quizRepository.findByTopicKey("algebra-patterns").orElseThrow();

        assertNextTier(session, numberQuiz, Difficulty.MEDIUM, 6, Difficulty.MEDIUM);
        assertNextTier(session, numberQuiz, Difficulty.MEDIUM, 8, Difficulty.MEDIUM);
        assertNextTier(session, numberQuiz, Difficulty.MEDIUM, 9, Difficulty.HARD);
        assertNextTier(session, numberQuiz, Difficulty.HARD, 8, Difficulty.HARD);
        assertNextTier(session, numberQuiz, Difficulty.HARD, 5, Difficulty.MEDIUM);
        assertNextTier(session, numberQuiz, Difficulty.MEDIUM, 5, Difficulty.EASY);
        assertNextTier(session, numberQuiz, Difficulty.EASY, 0, Difficulty.EASY);
        assertNextTier(session, numberQuiz, Difficulty.EASY, 9, Difficulty.MEDIUM);

        assertThat(currentTier(session, algebraQuiz)).isEqualTo(Difficulty.MEDIUM);
        assertThat(attemptRepository.findByStudentIdOrderBySubmittedAtDesc(
                userRepository.findByEmailIgnoreCase("adaptive@example.com").orElseThrow().getId()))
                .hasSize(8);
    }

    @Test
    void teachersCannotUseStudentQuizEndpoints() throws Exception {
        MockHttpSession session = registerAndLogin("teacher@example.com", "TEACHER");
        mockMvc.perform(get("/api/learning/quizzes").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void teachersCanCreateLessonQuizWithQuestionsAndAnswerChoices() throws Exception {
        MockHttpSession session = registerAndLogin("quiz-builder@example.com", "TEACHER");
        teacherFixture = userRepository.findByEmailIgnoreCase("quiz-builder@example.com").orElseThrow();

        classroomFixture = new Classroom();
        classroomFixture.setName("Quiz builder classroom");
        classroomFixture.setSubject("Math");
        classroomFixture.setJoinCode("quiz-builder-test");
        classroomFixture.setOwner(teacherFixture);
        classroomFixture = classroomRepository.save(classroomFixture);

        lessonFixture = new Lesson();
        lessonFixture.setTitle("Fractions");
        lessonFixture.setTeacher(teacherFixture);
        lessonFixture.setClassroom(classroomFixture);
        lessonFixture = lessonRepository.save(lessonFixture);

        String response = mockMvc.perform(post("/api/quizzes/with-questions")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Fractions check",
                                "lessonId", lessonFixture.getId(),
                                "adaptiveRuleId", 0,
                                "questions", List.of(
                                        Map.of(
                                                "text", "What is 1/2 of 8?",
                                                "options", List.of("4", "5", "6"),
                                                "correctAnswer", "4",
                                                "difficulty", Difficulty.MEDIUM,
                                                "skillTag", "Fractions",
                                                "gradeBand", "Grades 6-8"),
                                        Map.of(
                                                "text", "What is 1/4 of 12?",
                                                "options", List.of("3", "4"),
                                                "correctAnswer", "3",
                                                "difficulty", Difficulty.EASY),
                                        Map.of(
                                                "text", "What is 3/4 of 16?",
                                                "options", List.of("12", "10"),
                                                "correctAnswer", "12",
                                                "difficulty", Difficulty.HARD))))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        lessonQuizFixture = objectMapper.readValue(response, Quiz.class);
        List<Question> questions = questionRepository.findByQuizId(lessonQuizFixture.getId());
        assertThat(lessonQuizFixture.getTitle()).isEqualTo("Fractions check");
        assertThat(questions).hasSize(3);
        assertThat(questions).anySatisfy(question -> {
            assertThat(question.getOptions()).containsExactly("4", "5", "6");
            assertThat(question.getCorrectAnswer()).isEqualTo("4");
        });
        assertThat(questions).extracting(Question::getDifficulty)
                .containsExactlyInAnyOrder(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD);
        assertThat(lessonQuizFixture.getPublished()).isFalse();
    }

    @Test
    void quizCreationRequiresAQuestionAtEachDifficulty() throws Exception {
        MockHttpSession session = registerAndLogin("incomplete-quiz@example.com", "TEACHER");
        createLessonFixture("incomplete-quiz@example.com", "Incomplete");

        mockMvc.perform(post("/api/quizzes")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Missing two levels",
                                "lessonId", lessonFixture.getId(),
                                "questions", List.of(Map.of(
                                        "text", "What is 1/2 of 8?",
                                        "options", List.of("4", "5"),
                                        "correctAnswer", "4",
                                        "difficulty", Difficulty.MEDIUM))))))
                .andExpect(status().isBadRequest());
        assertThat(quizRepository.findByLessonId(lessonFixture.getId())).isEmpty();
    }

    @Test
    void publishingAQuizRequiresAllThreeDifficultyLevels() throws Exception {
        MockHttpSession session = registerAndLogin("incomplete-publish@example.com", "TEACHER");
        createLessonFixture("incomplete-publish@example.com", "Incomplete publish");
        lessonQuizFixture = new Quiz();
        lessonQuizFixture.setTitle("Missing difficulty levels");
        lessonQuizFixture.setLesson(lessonFixture);
        lessonQuizFixture.setPublished(false);
        lessonQuizFixture = quizRepository.save(lessonQuizFixture);
        questionRepository.save(createLessonQuestion("What is 1/2 of 8?", "4"));

        mockMvc.perform(post("/api/quizzes/{id}/publish", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(session))
                .andExpect(status().isBadRequest());
        assertThat(quizRepository.findById(lessonQuizFixture.getId()).orElseThrow().getPublished()).isFalse();
    }

    @Test
    void lessonQuizzesStayHiddenUntilPublishedAndCanBeUnpublished() throws Exception {
        MockHttpSession teacherSession = registerAndLogin("quiz-publisher@example.com", "TEACHER");
        createLessonFixture("quiz-publisher@example.com", "Publisher");
        lessonQuizFixture = createDraftLessonQuiz(teacherSession, "Draft fractions quiz");

        MockHttpSession studentSession = registerAndLogin("quiz-reader@example.com", "STUDENT");
        classroomFixture.setStudents(List.of(
                userRepository.findByEmailIgnoreCase("quiz-reader@example.com").orElseThrow()));
        classroomFixture = classroomRepository.save(classroomFixture);
        assertLessonQuizVisibility(studentSession, lessonQuizFixture.getId(), false);
        assertGenericQuizVisibility(studentSession, lessonQuizFixture.getId(), false);
        Question draftQuestion = questionRepository.findByQuizId(lessonQuizFixture.getId()).get(0);
        mockMvc.perform(get("/api/quizzes/{id}", lessonQuizFixture.getId()).session(studentSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/questions")
                        .param("quizId", lessonQuizFixture.getId().toString())
                        .session(studentSession))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(objectMapper.readTree(result.getResponse().getContentAsString())).isEmpty());
        mockMvc.perform(post("/api/learning/lesson-attempts")
                        .with(csrf())
                        .session(studentSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quizId", lessonQuizFixture.getId(),
                                "difficulty", Difficulty.MEDIUM,
                                "completionTimeSeconds", 10,
                                "answers", Map.of(draftQuestion.getId(), "4")))))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/quizzes/{id}/publish", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isOk());
        assertLessonQuizVisibility(studentSession, lessonQuizFixture.getId(), true);
        assertGenericQuizVisibility(studentSession, lessonQuizFixture.getId(), true);

        mockMvc.perform(post("/api/quizzes/{id}/unpublish", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isOk());
        assertLessonQuizVisibility(studentSession, lessonQuizFixture.getId(), false);
        assertGenericQuizVisibility(studentSession, lessonQuizFixture.getId(), false);
    }

    @Test
    void quizQuestionsCanBeEditedOnlyBeforeAStudentAttempt() throws Exception {
        MockHttpSession teacherSession = registerAndLogin("quiz-editor@example.com", "TEACHER");
        createLessonFixture("quiz-editor@example.com", "Editor");
        lessonQuizFixture = createDraftLessonQuiz(teacherSession, "Editable fractions quiz");
        Question question = questionRepository
                .findByQuizIdAndDifficulty(lessonQuizFixture.getId(), Difficulty.MEDIUM).get(0);
        Question onlyEasyQuestion = questionRepository
                .findByQuizIdAndDifficulty(lessonQuizFixture.getId(), Difficulty.EASY).get(0);

        mockMvc.perform(delete("/api/questions/{id}", onlyEasyQuestion.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isBadRequest());
        assertThat(questionRepository.findById(onlyEasyQuestion.getId())).isPresent();

        mockMvc.perform(post("/api/quizzes/{id}/publish", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/quizzes/{id}/content", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editQuizRequest(question, lessonQuizFixture, "edited before attempt", false)))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/quizzes/{id}/unpublish", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/quizzes/{id}/content", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleDifficultyEditRequest(lessonQuizFixture, question)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/quizzes/{id}/content", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editQuizRequest(question, lessonQuizFixture, "Updated fraction question", false)))
                .andExpect(status().isOk());
        assertThat(questionRepository.findById(question.getId()).orElseThrow().getText())
                .isEqualTo("Updated fraction question");

        String addQuestionRequest = editQuizRequest(question, lessonQuizFixture, "Updated fraction question", true);
        mockMvc.perform(put("/api/quizzes/{id}/content", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addQuestionRequest))
                .andExpect(status().isOk());
        assertThat(questionRepository.findByQuizId(lessonQuizFixture.getId())).hasSize(4);
        mockMvc.perform(put("/api/quizzes/{id}/content", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editQuizRequest(question, lessonQuizFixture, "Updated fraction question", false)))
                .andExpect(status().isOk());
        assertThat(questionRepository.findByQuizId(lessonQuizFixture.getId())).hasSize(3);

        mockMvc.perform(post("/api/quizzes/{id}/publish", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isOk());
        MockHttpSession studentSession = registerAndLogin("quiz-attempt-student@example.com", "STUDENT");
        classroomFixture.setStudents(List.of(
                userRepository.findByEmailIgnoreCase("quiz-attempt-student@example.com").orElseThrow()));
        classroomFixture = classroomRepository.save(classroomFixture);
        mockMvc.perform(post("/api/learning/lesson-attempts")
                        .with(csrf())
                        .session(studentSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quizId", lessonQuizFixture.getId(),
                                "difficulty", Difficulty.MEDIUM,
                                "completionTimeSeconds", 20,
                                "answers", Map.of(question.getId(), "4")))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/quizzes/{id}/unpublish", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isConflict());
        assertThat(quizRepository.findById(lessonQuizFixture.getId()).orElseThrow().getPublished()).isTrue();
        mockMvc.perform(put("/api/quizzes/{id}/content", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editQuizRequest(question, lessonQuizFixture, "Blocked after attempt", false)))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/questions/{id}", question.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/quizzes/{id}", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isConflict());
    }

    @Test
    void premadeQuizzesCannotBeEditedPublishedOrDeleted() throws Exception {
        MockHttpSession teacherSession = registerAndLogin("premade-manager@example.com", "TEACHER");
        Quiz premadeQuiz = quizRepository.findByTopicKey("number-operations").orElseThrow();
        Question premadeQuestion = questionRepository.findByQuizId(premadeQuiz.getId()).get(0);

        mockMvc.perform(put("/api/quizzes/{id}", premadeQuiz.getId())
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Changed", "lessonId", 1))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/quizzes/{id}/publish", premadeQuiz.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/questions/{id}", premadeQuestion.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/quizzes/{id}", premadeQuiz.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentsCannotSubmitAnAttemptAtAChosenNoncurrentTier() throws Exception {
        MockHttpSession session = registerAndLogin("wrong-tier@example.com", "STUDENT");
        Quiz quiz = quizRepository.findByTopicKey("number-operations").orElseThrow();
        List<Question> easyQuestions = questionRepository.findByQuizIdAndDifficulty(quiz.getId(), Difficulty.EASY);
        Map<Long, String> answers = new LinkedHashMap<>();
        easyQuestions.stream().limit(10).forEach(question -> answers.put(question.getId(), question.getCorrectAnswer()));

        mockMvc.perform(post("/api/learning/attempts")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quizId", quiz.getId(),
                                "difficulty", Difficulty.EASY,
                                "completionTimeSeconds", 30,
                                "answers", answers))))
                .andExpect(status().isConflict());
    }

    @Test
    void lessonQuizAttemptsRecordScoreAndCompletionTimeForAuthenticatedStudent() throws Exception {
        MockHttpSession session = registerAndLogin("lesson-learner@example.com", "STUDENT");
        User student = userRepository.findByEmailIgnoreCase("lesson-learner@example.com").orElseThrow();

        teacherFixture = new User();
        teacherFixture.setFirstName("Lesson");
        teacherFixture.setLastName("Teacher");
        teacherFixture.setEmail("lesson-teacher@example.com");
        teacherFixture.setPassword("not-used");
        teacherFixture.setRole(Role.TEACHER);
        teacherFixture = userRepository.save(teacherFixture);

        classroomFixture = new Classroom();
        classroomFixture.setName("Lesson quiz classroom");
        classroomFixture.setSubject("Math");
        classroomFixture.setJoinCode("lesson-quiz-test");
        classroomFixture.setOwner(teacherFixture);
        classroomFixture.setStudents(List.of(student));
        classroomFixture = classroomRepository.save(classroomFixture);

        lessonFixture = new Lesson();
        lessonFixture.setTitle("Fractions");
        lessonFixture.setTeacher(teacherFixture);
        lessonFixture.setClassroom(classroomFixture);
        lessonFixture = lessonRepository.save(lessonFixture);

        lessonQuizFixture = new Quiz();
        lessonQuizFixture.setTitle("Fraction check");
        lessonQuizFixture.setLesson(lessonFixture);
        lessonQuizFixture.setLowerScoreThreshold(40.0);
        lessonQuizFixture.setUpperScoreThreshold(75.0);
        lessonQuizFixture = quizRepository.save(lessonQuizFixture);

        Question first = createLessonQuestion("What is 1/2 of 8?", "4");
        Question second = createLessonQuestion("What is 1/4 of 12?", "3");
        first = questionRepository.save(first);
        second = questionRepository.save(second);
        Question easyQuestion = createLessonQuestion("What is 1/4 of 12?", "3");
        easyQuestion.setDifficulty(Difficulty.EASY);
        easyQuestion = questionRepository.save(easyQuestion);
        Question hardQuestion = createLessonQuestion("What is 3/4 of 16?", "12");
        hardQuestion.setDifficulty(Difficulty.HARD);
        questionRepository.save(hardQuestion);

        String listedQuizzes = mockMvc.perform(get("/api/learning/lesson-quizzes").session(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode quizList = objectMapper.readTree(listedQuizzes);
        JsonNode listedQuiz = null;
        for (JsonNode quiz : quizList) {
            if (quiz.path("id").asLong() == lessonQuizFixture.getId()) {
                listedQuiz = quiz;
                break;
            }
        }
        assertThat(listedQuiz).isNotNull();
        assertThat(listedQuiz.path("lessonTitle").asText()).isEqualTo("Fractions");
        assertThat(listedQuiz.path("currentDifficulty").asText()).isEqualTo(Difficulty.MEDIUM.name());
        assertThat(listedQuiz.path("lowerScoreThreshold").asDouble()).isEqualTo(40.0);
        assertThat(listedQuiz.path("upperScoreThreshold").asDouble()).isEqualTo(75.0);
        assertThat(listedQuiz.path("questionPools").path("MEDIUM").get(0).has("correctAnswer")).isFalse();

        String resultJson = mockMvc.perform(post("/api/learning/lesson-attempts")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quizId", lessonQuizFixture.getId(),
                                "difficulty", Difficulty.MEDIUM,
                                "completionTimeSeconds", 73,
                                "answers", Map.of(first.getId(), "4", second.getId(), "")))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode result = objectMapper.readTree(resultJson);
        assertThat(result.path("correctCount").asInt()).isEqualTo(1);
        assertThat(result.path("totalQuestions").asInt()).isEqualTo(2);
        assertThat(result.path("scorePercent").asDouble()).isEqualTo(50.0);
        assertThat(result.path("completionTimeSeconds").asLong()).isEqualTo(73);
        assertThat(result.path("lowerScoreThreshold").asDouble()).isEqualTo(40.0);
        assertThat(result.path("upperScoreThreshold").asDouble()).isEqualTo(75.0);
        assertThat(result.path("completedDifficulty").asText()).isEqualTo(Difficulty.MEDIUM.name());
        assertThat(result.path("nextDifficulty").asText()).isEqualTo(Difficulty.MEDIUM.name());

        var savedAttempt = attemptRepository.findByQuizId(lessonQuizFixture.getId()).get(0);
        assertThat(savedAttempt.getStudent().getId()).isEqualTo(student.getId());
        assertThat(savedAttempt.getQuiz().getLesson().getId()).isEqualTo(lessonFixture.getId());
        assertThat(savedAttempt.getScorePercent()).isEqualTo(50.0);
        assertThat(savedAttempt.getCompletionTimeSeconds()).isEqualTo(73);
        assertThat(savedAttempt.getLearnerSubmission()).isTrue();

        JsonNode updatedQuizList = objectMapper.readTree(mockMvc.perform(get("/api/learning/lesson-quizzes").session(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        assertThat(updatedQuizList.get(0).path("currentDifficulty").asText()).isEqualTo(Difficulty.MEDIUM.name());

        mockMvc.perform(post("/api/learning/lesson-attempts")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quizId", lessonQuizFixture.getId(),
                                "difficulty", Difficulty.EASY,
                                "completionTimeSeconds", 10,
                                "answers", Map.of(first.getId(), "4", second.getId(), "4")))))
                .andExpect(status().isConflict());

        String lowScoreResultJson = mockMvc.perform(post("/api/learning/lesson-attempts")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quizId", lessonQuizFixture.getId(),
                                "difficulty", Difficulty.MEDIUM,
                                "completionTimeSeconds", 20,
                                "answers", Map.of(first.getId(), "", second.getId(), "")))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(objectMapper.readTree(lowScoreResultJson).path("nextDifficulty").asText())
                .isEqualTo(Difficulty.EASY.name());

        String easyResultJson = mockMvc.perform(post("/api/learning/lesson-attempts")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quizId", lessonQuizFixture.getId(),
                                "difficulty", Difficulty.EASY,
                                "completionTimeSeconds", 20,
                                "answers", Map.of(easyQuestion.getId(), "3")))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(objectMapper.readTree(easyResultJson).path("nextDifficulty").asText())
                .isEqualTo(Difficulty.MEDIUM.name());
    }

    @Test
    void lessonProgressAggregatesHighestPassedDifficultyAcrossLessonQuizzes() throws Exception {
        MockHttpSession studentSession = registerAndLogin("lesson-progress-student@example.com", "STUDENT");
        User student = userRepository.findByEmailIgnoreCase("lesson-progress-student@example.com").orElseThrow();
        registerAndLogin("lesson-progress-teacher@example.com", "TEACHER");
        createLessonFixture("lesson-progress-teacher@example.com", "Lesson progress");
        classroomFixture.setStudents(List.of(student));
        classroomFixture = classroomRepository.save(classroomFixture);

        lessonQuizFixture = new Quiz();
        lessonQuizFixture.setTitle("Fractions");
        lessonQuizFixture.setLesson(lessonFixture);
        lessonQuizFixture.setLowerScoreThreshold(60.0);
        lessonQuizFixture.setPublished(true);
        lessonQuizFixture = quizRepository.save(lessonQuizFixture);

        additionalLessonQuizFixture = new Quiz();
        additionalLessonQuizFixture.setTitle("Decimals");
        additionalLessonQuizFixture.setLesson(lessonFixture);
        additionalLessonQuizFixture.setPublished(true);
        additionalLessonQuizFixture = quizRepository.save(additionalLessonQuizFixture);

        JsonNode progress = fetchLessonProgress(studentSession).get(0);
        assertThat(progress.path("completedLevels").asInt()).isZero();
        assertThat(progress.path("totalLevels").asInt()).isEqualTo(6);
        assertThat(progress.path("progressPercent").asDouble()).isZero();

        saveLearnerAttempt(student, lessonQuizFixture, Difficulty.MEDIUM, 60.0);
        progress = fetchLessonProgress(studentSession).get(0);
        assertThat(progress.path("completedLevels").asInt()).isEqualTo(2);
        assertThat(progress.path("progressPercent").asDouble()).isEqualTo(33.33);

        saveLearnerAttempt(student, lessonQuizFixture, Difficulty.EASY, 0.0);
        saveLearnerAttempt(student, lessonQuizFixture, Difficulty.MEDIUM, 20.0);
        progress = fetchLessonProgress(studentSession).get(0);
        assertThat(progress.path("completedLevels").asInt()).isEqualTo(2);

        saveLearnerAttempt(student, lessonQuizFixture, Difficulty.HARD, 60.0);
        saveLearnerAttempt(student, additionalLessonQuizFixture, Difficulty.EASY, 60.0);
        progress = fetchLessonProgress(studentSession).get(0);
        assertThat(progress.path("completedLevels").asInt()).isEqualTo(4);
        assertThat(progress.path("progressPercent").asDouble()).isEqualTo(66.67);

        saveLearnerAttempt(student, additionalLessonQuizFixture, Difficulty.EASY, 0.0);
        saveLearnerAttempt(student, additionalLessonQuizFixture, Difficulty.HARD, 20.0);
        progress = fetchLessonProgress(studentSession).get(0);
        assertThat(progress.path("completedLevels").asInt()).isEqualTo(4);
        assertThat(progress.path("progressPercent").asDouble()).isEqualTo(66.67);
    }

    @Test
    void quizCreationStoresASelectedAdaptiveRuleSnapshot() throws Exception {
        MockHttpSession teacherSession = registerAndLogin("rule-select-teacher@example.com", "TEACHER");
        createLessonFixture("rule-select-teacher@example.com", "Rule selection");

        AdaptiveRule rule = new AdaptiveRule();
        rule.setOwner(teacherFixture);
        rule.setName("Gentle progression");
        rule.setMinSkillLevel(45.0);
        rule.setThresholdScore(85.0);
        rule = adaptiveRuleRepository.save(rule);

        lessonQuizFixture = createDraftLessonQuiz(teacherSession, "Selected rule quiz", rule.getId());

        assertThat(lessonQuizFixture.getAdaptiveRuleId()).isEqualTo(rule.getId());
        assertThat(lessonQuizFixture.getAdaptiveRuleName()).isEqualTo("Gentle progression");
        assertThat(lessonQuizFixture.getLowerScoreThreshold()).isEqualTo(45.0);
        assertThat(lessonQuizFixture.getUpperScoreThreshold()).isEqualTo(85.0);

        rule.setMinSkillLevel(50.0);
        rule.setThresholdScore(90.0);
        adaptiveRuleRepository.save(rule);
        mockMvc.perform(put("/api/quizzes/{id}", lessonQuizFixture.getId())
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Renamed selected rule quiz",
                                "lessonId", lessonFixture.getId(),
                                "adaptiveRuleId", rule.getId()))))
                .andExpect(status().isOk());

        Quiz unchangedSnapshot = quizRepository.findById(lessonQuizFixture.getId()).orElseThrow();
        assertThat(unchangedSnapshot.getLowerScoreThreshold()).isEqualTo(45.0);
        assertThat(unchangedSnapshot.getUpperScoreThreshold()).isEqualTo(85.0);
    }

    @Test
    void lessonQuizCreationRequiresAnAdaptiveRule() throws Exception {
        MockHttpSession teacherSession = registerAndLogin("required-rule-teacher@example.com", "TEACHER");
        createLessonFixture("required-rule-teacher@example.com", "Required rule");

        List<Map<String, Object>> questions = List.of(
                Map.of("text", "Easy", "options", List.of("1", "2"), "correctAnswer", "1",
                        "difficulty", Difficulty.EASY),
                Map.of("text", "Medium", "options", List.of("1", "2"), "correctAnswer", "1",
                        "difficulty", Difficulty.MEDIUM),
                Map.of("text", "Hard", "options", List.of("1", "2"), "correctAnswer", "1",
                        "difficulty", Difficulty.HARD));

        mockMvc.perform(post("/api/quizzes/with-questions")
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Missing rule quiz",
                                "lessonId", lessonFixture.getId(),
                                "questions", questions))))
                .andExpect(status().isBadRequest());
        assertThat(quizRepository.findByLessonId(lessonFixture.getId())).isEmpty();
    }

    private Question createLessonQuestion(String text, String correctAnswer) {
        Question question = new Question();
        question.setQuiz(lessonQuizFixture);
        question.setDifficulty(Difficulty.MEDIUM);
        question.setText(text);
        question.setOptions(List.of(correctAnswer, "Wrong answer"));
        question.setCorrectAnswer(correctAnswer);
        question.setSkillTag("Fractions");
        question.setGradeBand("Grades 6-8");
        return question;
    }

    private void createLessonFixture(String email, String name) {
        teacherFixture = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        classroomFixture = new Classroom();
        classroomFixture.setName(name + " classroom");
        classroomFixture.setSubject("Math");
        classroomFixture.setJoinCode(name.toLowerCase() + "-quiz-test");
        classroomFixture.setOwner(teacherFixture);
        classroomFixture = classroomRepository.save(classroomFixture);

        lessonFixture = new Lesson();
        lessonFixture.setTitle("Fractions");
        lessonFixture.setTeacher(teacherFixture);
        lessonFixture.setClassroom(classroomFixture);
        lessonFixture = lessonRepository.save(lessonFixture);
    }

    private Quiz createDraftLessonQuiz(MockHttpSession teacherSession, String title) throws Exception {
        return createDraftLessonQuiz(teacherSession, title, null);
    }

    private Quiz createDraftLessonQuiz(
            MockHttpSession teacherSession,
            String title,
            Long adaptiveRuleId) throws Exception {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("title", title);
        request.put("lessonId", lessonFixture.getId());
        request.put("adaptiveRuleId", adaptiveRuleId == null ? 0L : adaptiveRuleId);
        request.put("questions", List.of(
                Map.of(
                        "text", "What is 1/4 of 12?",
                        "options", List.of("3", "4"),
                        "correctAnswer", "3",
                        "difficulty", Difficulty.EASY),
                Map.of(
                        "text", "What is 1/2 of 8?",
                        "options", List.of("4", "5"),
                        "correctAnswer", "4",
                        "difficulty", Difficulty.MEDIUM),
                Map.of(
                        "text", "What is 3/4 of 16?",
                        "options", List.of("12", "10"),
                        "correctAnswer", "12",
                        "difficulty", Difficulty.HARD)));
        String response = mockMvc.perform(post("/api/quizzes/with-questions")
                        .with(csrf())
                        .session(teacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readValue(response, Quiz.class);
    }

    private JsonNode fetchLessonProgress(MockHttpSession session) throws Exception {
        String response = mockMvc.perform(get("/api/learning/lesson-progress").session(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response);
    }

    private void saveLearnerAttempt(User student, Quiz quiz, Difficulty difficulty, double scorePercent) {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setStudent(student);
        attempt.setQuiz(quiz);
        attempt.setDifficulty(difficulty);
        attempt.setScorePercent(scorePercent);
        attempt.setLearnerSubmission(true);
        attemptRepository.save(attempt);
    }

    private String editQuizRequest(Question question, Quiz quiz, String questionText, boolean addQuestion)
            throws Exception {
        List<Map<String, Object>> questionPayloads = new java.util.ArrayList<>();
        for (Question existing : questionRepository.findByQuizId(quiz.getId())) {
            if (!addQuestion && "What is 1/3 of 12?".equals(existing.getText())) {
                continue;
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("id", existing.getId());
            payload.put("text", existing.getId().equals(question.getId()) ? questionText : existing.getText());
            payload.put("options", existing.getOptions());
            payload.put("correctAnswer", existing.getCorrectAnswer());
            payload.put("difficulty", existing.getDifficulty());
            payload.put("skillTag", existing.getSkillTag());
            payload.put("gradeBand", existing.getGradeBand());
            questionPayloads.add(payload);
        }
        if (addQuestion) {
            questionPayloads.add(Map.of(
                    "text", "What is 1/3 of 12?",
                    "options", List.of("4", "3"),
                    "correctAnswer", "4",
                    "difficulty", Difficulty.MEDIUM));
        }
        return objectMapper.writeValueAsString(Map.of(
                "title", quiz.getTitle(),
                "lessonId", lessonFixture.getId(),
                "questions", questionPayloads));
    }

    private String singleDifficultyEditRequest(Quiz quiz, Question question) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "title", quiz.getTitle(),
                "lessonId", lessonFixture.getId(),
                "questions", List.of(Map.of(
                        "id", question.getId(),
                        "text", question.getText(),
                        "options", question.getOptions(),
                        "correctAnswer", question.getCorrectAnswer(),
                        "difficulty", question.getDifficulty()))));
    }

    private void assertLessonQuizVisibility(MockHttpSession session, Long quizId, boolean expectedVisible)
            throws Exception {
        JsonNode quizzes = objectMapper.readTree(mockMvc.perform(get("/api/learning/lesson-quizzes").session(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        boolean visible = false;
        for (JsonNode quiz : quizzes) {
            if (quiz.path("id").asLong() == quizId) {
                visible = true;
                break;
            }
        }
        assertThat(visible).isEqualTo(expectedVisible);
    }

    private void assertGenericQuizVisibility(MockHttpSession session, Long quizId, boolean expectedVisible)
            throws Exception {
        JsonNode quizzes = objectMapper.readTree(mockMvc.perform(get("/api/quizzes").session(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        boolean visible = false;
        for (JsonNode quiz : quizzes) {
            if (quiz.path("id").asLong() == quizId) {
                visible = true;
                break;
            }
        }
        assertThat(visible).isEqualTo(expectedVisible);
    }

    private void assertNextTier(MockHttpSession session,
                                Quiz quiz,
                                Difficulty difficulty,
                                int correctCount,
                                Difficulty expected) throws Exception {
        List<Question> pool = questionRepository.findByQuizIdAndDifficulty(quiz.getId(), difficulty);
        Map<Long, String> answers = new LinkedHashMap<>();
        for (int index = 0; index < 10; index++) {
            Question question = pool.get(index);
            answers.put(question.getId(), index < correctCount ? question.getCorrectAnswer() : "incorrect");
        }
        String request = objectMapper.writeValueAsString(Map.of(
                "quizId", quiz.getId(),
                "difficulty", difficulty,
                "completionTimeSeconds", 45,
                "answers", answers));

        String response = mockMvc.perform(post("/api/learning/attempts")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode result = objectMapper.readTree(response);
        assertThat(result.path("correctCount").asInt()).isEqualTo(correctCount);
        assertThat(result.path("totalQuestions").asInt()).isEqualTo(10);
        assertThat(result.path("nextDifficulty").asText()).isEqualTo(expected.name());
        assertThat(currentTier(session, quiz)).isEqualTo(expected);
    }

    private Difficulty currentTier(MockHttpSession session, Quiz quiz) throws Exception {
        JsonNode quizzes = objectMapper.readTree(mockMvc.perform(get("/api/learning/quizzes").session(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        for (JsonNode item : quizzes) {
            if (item.path("id").asLong() == quiz.getId()) {
                return Difficulty.valueOf(item.path("currentDifficulty").asText());
            }
        }
        throw new AssertionError("Premade quiz was not returned");
    }

    private MockHttpSession registerAndLogin(String email, String role) throws Exception {
        mockMvc.perform(post("/api/users/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Test",
                                "lastName", "User",
                                "email", email,
                                "password", "correct-horse",
                                "role", role))))
                .andExpect(status().isCreated());

        return (MockHttpSession) mockMvc.perform(post("/api/users/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "correct-horse"))))
                .andExpect(status().isOk())
                .andReturn()
                .getRequest()
                .getSession(false);
    }
}
