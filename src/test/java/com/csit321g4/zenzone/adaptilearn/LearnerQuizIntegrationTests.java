package com.csit321g4.zenzone.adaptilearn;

import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Question;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.repository.QuestionRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizAttemptRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizRepository;
import com.csit321g4.zenzone.adaptilearn.repository.UserRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

    @BeforeEach
    void clearLearnerData() {
        attemptRepository.deleteAll();
        userRepository.deleteAll();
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
