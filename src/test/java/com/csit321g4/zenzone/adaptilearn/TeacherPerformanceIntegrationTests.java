package com.csit321g4.zenzone.adaptilearn;

import com.csit321g4.zenzone.adaptilearn.entity.Classroom;
import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.entity.Progress;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.entity.QuizAttempt;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.ClassroomRepository;
import com.csit321g4.zenzone.adaptilearn.repository.LessonRepository;
import com.csit321g4.zenzone.adaptilearn.repository.ProgressRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizAttemptRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizRepository;
import com.csit321g4.zenzone.adaptilearn.repository.RememberedAccountRepository;
import com.csit321g4.zenzone.adaptilearn.repository.UserRepository;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TeacherPerformanceIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ClassroomRepository classroomRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private QuizRepository quizRepository;

    @Autowired
    private QuizAttemptRepository attemptRepository;

    @Autowired
    private ProgressRepository progressRepository;

    @Autowired
    private RememberedAccountRepository rememberedAccountRepository;

    private final List<User> fixtureUsers = new ArrayList<>();
    private final List<Progress> fixtureProgress = new ArrayList<>();
    private Classroom fixtureClassroom;
    private Classroom secondFixtureClassroom;
    private Lesson fixtureLesson;
    private Lesson secondFixtureLesson;
    private Quiz fixtureQuiz;
    private Quiz secondFixtureQuiz;

    @AfterEach
    void cleanFixtures() {
        rememberedAccountRepository.deleteAll();
        progressRepository.deleteAll(fixtureProgress);
        fixtureProgress.clear();
        if (secondFixtureQuiz != null) {
            attemptRepository.deleteAll(attemptRepository.findByQuizId(secondFixtureQuiz.getId()));
            quizRepository.delete(secondFixtureQuiz);
            secondFixtureQuiz = null;
        }
        if (fixtureQuiz != null) {
            attemptRepository.deleteAll(attemptRepository.findByQuizId(fixtureQuiz.getId()));
            quizRepository.delete(fixtureQuiz);
            fixtureQuiz = null;
        }
        if (secondFixtureLesson != null) {
            lessonRepository.delete(secondFixtureLesson);
            secondFixtureLesson = null;
        }
        if (fixtureLesson != null) {
            lessonRepository.delete(fixtureLesson);
            fixtureLesson = null;
        }
        if (secondFixtureClassroom != null) {
            classroomRepository.delete(secondFixtureClassroom);
            secondFixtureClassroom = null;
        }
        if (fixtureClassroom != null) {
            classroomRepository.delete(fixtureClassroom);
            fixtureClassroom = null;
        }
        fixtureUsers.forEach(user -> userRepository.findById(user.getId()).ifPresent(userRepository::delete));
        fixtureUsers.clear();
    }

    @Test
    void teacherSeesClassScoresAndAtRiskLearnersButStudentsCannotAccessTheReport() throws Exception {
        MockHttpSession teacherSession = registerAndLogin("report-teacher@example.com", "TEACHER");
        User teacher = userRepository.findByEmailIgnoreCase("report-teacher@example.com").orElseThrow();
        User strugglingStudent = register("struggling@example.com", "STUDENT");
        User onTrackStudent = register("on-track@example.com", "STUDENT");
        User inactiveStudent = register("inactive@example.com", "STUDENT");

        fixtureClassroom = new Classroom();
        fixtureClassroom.setName("Year 7 Mathematics");
        fixtureClassroom.setSubject("Mathematics");
        fixtureClassroom.setJoinCode("report-test-class");
        fixtureClassroom.setOwner(teacher);
        fixtureClassroom.setStudents(List.of(strugglingStudent, onTrackStudent, inactiveStudent));
        fixtureClassroom = classroomRepository.save(fixtureClassroom);

        fixtureLesson = new Lesson();
        fixtureLesson.setTitle("Fractions");
        fixtureLesson.setTeacher(teacher);
        fixtureLesson.setClassroom(fixtureClassroom);
        fixtureLesson = lessonRepository.save(fixtureLesson);

        fixtureQuiz = new Quiz();
        fixtureQuiz.setTitle("Fractions report test");
        fixtureQuiz.setLesson(fixtureLesson);
        fixtureQuiz = quizRepository.save(fixtureQuiz);

        secondFixtureClassroom = new Classroom();
        secondFixtureClassroom.setName("Year 8 Mathematics");
        secondFixtureClassroom.setSubject("Mathematics");
        secondFixtureClassroom.setJoinCode("report-test-class-2");
        secondFixtureClassroom.setOwner(teacher);
        secondFixtureClassroom.setStudents(List.of(strugglingStudent));
        secondFixtureClassroom = classroomRepository.save(secondFixtureClassroom);

        secondFixtureLesson = new Lesson();
        secondFixtureLesson.setTitle("Algebra");
        secondFixtureLesson.setTeacher(teacher);
        secondFixtureLesson.setClassroom(secondFixtureClassroom);
        secondFixtureLesson = lessonRepository.save(secondFixtureLesson);

        secondFixtureQuiz = new Quiz();
        secondFixtureQuiz.setTitle("Algebra report test");
        secondFixtureQuiz.setLesson(secondFixtureLesson);
        secondFixtureQuiz = quizRepository.save(secondFixtureQuiz);

        saveProgress(strugglingStudent, fixtureLesson, 55.0);
        saveProgress(strugglingStudent, secondFixtureLesson, 95.0);
        saveAttempt(fixtureQuiz, strugglingStudent, 50.0, true);
        saveAttempt(fixtureQuiz, onTrackStudent, 85.0, true);
        saveAttempt(fixtureQuiz, strugglingStudent, 10.0, false);
        saveAttempt(secondFixtureQuiz, strugglingStudent, 90.0, true);

        mockMvc.perform(get("/api/teacher/performance").session(teacherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classroomCount").value(2))
                .andExpect(jsonPath("$.studentCount").value(4))
                .andExpect(jsonPath("$.attemptsCount").value(3))
                .andExpect(jsonPath("$.averageScore").value(75.0))
                .andExpect(jsonPath("$.atRiskCount").value(1))
                .andExpect(jsonPath("$.inactiveCount").value(1))
                .andExpect(jsonPath("$.classrooms[0].name").value("Year 7 Mathematics"))
                .andExpect(jsonPath("$.classrooms[0].students[0].status").value("AT_RISK"))
                .andExpect(jsonPath("$.classrooms[0].students[1].status").value("NO_ACTIVITY"))
                .andExpect(jsonPath("$.classrooms[0].students[2].status").value("ON_TRACK"))
                .andExpect(jsonPath("$.classrooms[0].students[0].averageSkill").value(55.0))
                .andExpect(jsonPath("$.classrooms[1].name").value("Year 8 Mathematics"))
                .andExpect(jsonPath("$.classrooms[1].students[0].averageScore").value(90.0))
                .andExpect(jsonPath("$.classrooms[1].students[0].averageSkill").value(95.0))
                .andExpect(jsonPath("$.classrooms[1].students[0].status").value("ON_TRACK"));

        MockHttpSession studentSession = login("struggling@example.com");
        mockMvc.perform(get("/api/teacher/performance").session(studentSession))
                .andExpect(status().isForbidden());
    }

    private User register(String email, String role) throws Exception {
        mockMvc.perform(post("/api/users/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", email.substring(0, email.indexOf('@')),
                                "lastName", "Learner",
                                "email", email,
                                "password", "correct-horse",
                                "role", role))))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        fixtureUsers.add(user);
        return user;
    }

    private MockHttpSession registerAndLogin(String email, String role) throws Exception {
        register(email, role);
        return login(email);
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "correct-horse"))))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private void saveAttempt(Quiz quiz, User student, double score, boolean learnerSubmission) {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setStudent(student);
        attempt.setQuiz(quiz);
        attempt.setDifficulty(Difficulty.MEDIUM);
        attempt.setCorrectCount((int) score);
        attempt.setTotalQuestions(100);
        attempt.setScorePercent(score);
        attempt.setLearnerSubmission(learnerSubmission);
        attemptRepository.save(attempt);
    }

    private void saveProgress(User student, Lesson lesson, double skillLevel) {
        Progress progress = new Progress();
        progress.setUser(student);
        progress.setLesson(lesson);
        progress.setStatus("IN_PROGRESS");
        progress.setSkillLevel(skillLevel);
        progress.setCompletionTime(120);
        fixtureProgress.add(progressRepository.save(progress));
    }
}