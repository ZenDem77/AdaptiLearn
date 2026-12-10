package com.csit321g4.zenzone.adaptilearn;

import com.csit321g4.zenzone.adaptilearn.entity.Classroom;
import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.entity.Progress;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.entity.QuizAttempt;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.service.LessonDocumentStorageService;
import com.csit321g4.zenzone.adaptilearn.repository.AdaptiveRuleRepository;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthorizationIntegrationTests {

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
    private AdaptiveRuleRepository adaptiveRuleRepository;

    @Autowired
    private ProgressRepository progressRepository;

    @Autowired
    private QuizAttemptRepository attemptRepository;

    @Autowired
    private RememberedAccountRepository rememberedAccountRepository;

    @Autowired
    private LessonDocumentStorageService lessonDocumentStorageService;

    private final List<User> users = new ArrayList<>();
    private final List<Classroom> classrooms = new ArrayList<>();
    private final List<Lesson> lessons = new ArrayList<>();
    private final List<Quiz> quizzes = new ArrayList<>();
    private final List<Progress> progressRecords = new ArrayList<>();
    private final List<QuizAttempt> attempts = new ArrayList<>();
    private final List<String> storedDocumentKeys = new ArrayList<>();

    @AfterEach
    void cleanFixtures() {
        storedDocumentKeys.forEach(lessonDocumentStorageService::delete);
        storedDocumentKeys.clear();
        rememberedAccountRepository.deleteAll();
        adaptiveRuleRepository.deleteAll();
        attemptRepository.deleteAll(attempts);
        progressRepository.deleteAll(progressRecords);
        quizRepository.deleteAll(quizzes);
        lessonRepository.deleteAll(lessons);
        classroomRepository.deleteAll(classrooms);
        users.forEach(user -> userRepository.findById(user.getId()).ifPresent(userRepository::delete));
        attempts.clear();
        progressRecords.clear();
        quizzes.clear();
        lessons.clear();
        classrooms.clear();
        users.clear();
    }

    @Test
    void studentsCanReadOnlyTheirOwnProgressAndAttempts() throws Exception {
        MockHttpSession studentSession = registerAndLogin("scope-student@example.com", Role.STUDENT);
        User student = findUser("scope-student@example.com");
        User otherStudent = register("other-scope-student@example.com", Role.STUDENT);
        MockHttpSession teacherSession = registerAndLogin("scope-teacher@example.com", Role.TEACHER);

        Classroom classroom = createClassroom("scope-classroom", findUser("scope-teacher@example.com"), List.of(student));
        Lesson lesson = createLesson("Scope lesson", findUser("scope-teacher@example.com"), classroom);
        Quiz quiz = createQuiz("Scope quiz", lesson);
        Progress ownProgress = saveProgress(student, lesson);
        Progress otherProgress = saveProgress(otherStudent, lesson);
        QuizAttempt ownAttempt = saveAttempt(student, quiz);
        QuizAttempt otherAttempt = saveAttempt(otherStudent, quiz);

        mockMvc.perform(get("/api/progress").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ownProgress.getId()));
        mockMvc.perform(get("/api/progress").param("userId", student.getId().toString()).session(studentSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/progress").param("userId", otherStudent.getId().toString()).session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/progress/{id}", otherProgress.getId()).session(studentSession))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/attempts").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ownAttempt.getId()));
        mockMvc.perform(get("/api/attempts").param("studentId", otherStudent.getId().toString()).session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/attempts/{id}", otherAttempt.getId()).session(studentSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/progress").session(teacherSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/attempts").session(teacherSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/classrooms")
                        .with(csrf())
                        .session(studentSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Student-created class",
                                "subject", "Math",
                                "joinCode", "student-created-class",
                                "studentIds", List.of(student.getId())))))
                .andExpect(status().isForbidden());
    }

    @Test
    void teachersCanOnlyReadAndManageTheirOwnedClassroomsAndLessons() throws Exception {
        MockHttpSession firstTeacherSession = registerAndLogin("owner-one@example.com", Role.TEACHER);
        User firstTeacher = findUser("owner-one@example.com");
        User secondTeacher = register("owner-two@example.com", Role.TEACHER);
        Classroom firstClassroom = createClassroom("owner-one-class", firstTeacher, List.of());
        Classroom secondClassroom = createClassroom("owner-two-class", secondTeacher, List.of());
        Lesson firstLesson = createLesson("Owner one lesson", firstTeacher, firstClassroom);
        Lesson secondLesson = createLesson("Owner two lesson", secondTeacher, secondClassroom);
        Quiz secondQuiz = createQuiz("Owner two quiz", secondLesson);

        mockMvc.perform(get("/api/classrooms").session(firstTeacherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(firstClassroom.getId()));
        mockMvc.perform(get("/api/classrooms/{id}", secondClassroom.getId()).session(firstTeacherSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/lessons/{id}", secondLesson.getId()).session(firstTeacherSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/quizzes/{id}", secondQuiz.getId()).session(firstTeacherSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/quizzes/{id}/publish", secondQuiz.getId())
                        .with(csrf())
                        .session(firstTeacherSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/lessons/{id}", secondLesson.getId())
                        .with(csrf())
                        .session(firstTeacherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Hijacked lesson",
                                "classroomId", firstClassroom.getId()))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/lessons/{id}", firstLesson.getId()).session(firstTeacherSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/teacher/performance").session(firstTeacherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classroomCount").value(1))
                .andExpect(jsonPath("$.classrooms[0].id").value(firstClassroom.getId()));
    }

    @Test
    void lessonDeletionExplainsLinkedDataAndRequiresTeacher() throws Exception {
        MockHttpSession teacherSession = registerAndLogin("delete-owner@example.com", Role.TEACHER);
        MockHttpSession studentSession = registerAndLogin("delete-student@example.com", Role.STUDENT);
        User teacher = findUser("delete-owner@example.com");
        User student = findUser("delete-student@example.com");
        Classroom classroom = createClassroom("delete-classroom", teacher, List.of(student));
        Lesson lesson = createLesson("Protected lesson", teacher, classroom);
        Quiz quiz = createQuiz("Protected quiz", lesson);
        Progress progress = saveProgress(student, lesson);

        mockMvc.perform(delete("/api/lessons/{id}", lesson.getId())
                        .with(csrf())
                        .session(studentSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/lessons/{id}", lesson.getId())
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString(
                        "linked quizzes and student progress records")));

        assertThat(lessonRepository.existsById(lesson.getId())).isTrue();
        assertThat(quizRepository.existsById(quiz.getId())).isTrue();
        assertThat(progressRepository.existsById(progress.getId())).isTrue();
    }

    @Test
    void lessonPdfUploadAndDownloadAreLimitedToTheLessonClassroom() throws Exception {
        MockHttpSession teacherSession = registerAndLogin("pdf-owner@example.com", Role.TEACHER);
        MockHttpSession studentSession = registerAndLogin("pdf-student@example.com", Role.STUDENT);
        MockHttpSession outsideStudentSession = registerAndLogin("pdf-outside@example.com", Role.STUDENT);
        User teacher = findUser("pdf-owner@example.com");
        User student = findUser("pdf-student@example.com");
        Classroom classroom = createClassroom("pdf-classroom", teacher, List.of(student));
        byte[] pdf = "%PDF-1.7\nlesson material".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        MockMultipartFile lessonPart = new MockMultipartFile(
                "lesson",
                "lesson.json",
                MediaType.APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(Map.of(
                        "title", "PDF lesson",
                        "description", "Lesson with a PDF",
                        "content", "Optional text notes",
                        "classroomId", classroom.getId())));
        MockMultipartFile documentPart = new MockMultipartFile(
                "document",
                "lesson.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                pdf);

        MvcResult createResult = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/lessons")
                        .file(lessonPart)
                        .file(documentPart)
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentFileName").value("lesson.pdf"))
                .andExpect(jsonPath("$.documentStorageKey").doesNotExist())
                .andReturn();
        long lessonId = objectMapper.readTree(createResult.getResponse().getContentAsString()).path("id").asLong();
        Lesson savedLesson = lessonRepository.findById(lessonId).orElseThrow();
        lessons.add(savedLesson);
        storedDocumentKeys.add(savedLesson.getDocumentStorageKey());

        mockMvc.perform(get("/api/lessons/{id}/document", lessonId).session(studentSession))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("inline")))
                .andExpect(content().bytes(pdf));
        mockMvc.perform(get("/api/lessons/{id}/document", lessonId)
                        .param("download", "true")
                        .session(teacherSession))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")));
        mockMvc.perform(get("/api/lessons/{id}/document", lessonId).session(outsideStudentSession))
                .andExpect(status().isNotFound());

        MockMultipartFile updatedLessonPart = new MockMultipartFile(
                "lesson",
                "lesson.json",
                MediaType.APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(Map.of(
                        "title", "Updated PDF lesson",
                        "description", "Lesson with a PDF",
                        "content", "Updated text notes",
                        "classroomId", classroom.getId())));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/lessons/{id}", lessonId)
                        .file(updatedLessonPart)
                        .param("removeDocument", "false")
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentFileName").value("lesson.pdf"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/lessons/{id}", lessonId)
                        .file(updatedLessonPart)
                        .param("removeDocument", "true")
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .with(csrf())
                        .session(teacherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentFileName").value(org.hamcrest.Matchers.nullValue()));
        mockMvc.perform(get("/api/lessons/{id}/document", lessonId).session(studentSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void adaptiveRulesAreTeacherOwnedSnapshotBasedAndDefaultIsReadOnly() throws Exception {
        MockHttpSession ownerSession = registerAndLogin("rule-owner@example.com", Role.TEACHER);
        MockHttpSession otherSession = registerAndLogin("rule-other@example.com", Role.TEACHER);
        User owner = findUser("rule-owner@example.com");
        Classroom classroom = createClassroom("rule-owner-class", owner, List.of());
        Lesson lesson = createLesson("Rule owner lesson", owner, classroom);
        Quiz quiz = createQuiz("Rule owner quiz", lesson);

        mockMvc.perform(post("/api/adaptive-rules")
                        .with(csrf())
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Invalid range",
                                "lowerThreshold", 75,
                                "upperThreshold", 40))))
                .andExpect(status().isBadRequest());

        String createdRule = mockMvc.perform(post("/api/adaptive-rules")
                        .with(csrf())
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Careful progression",
                                "lowerThreshold", 40,
                                "upperThreshold", 75))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.defaultRule").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long ruleId = objectMapper.readTree(createdRule).path("id").asLong();

        mockMvc.perform(get("/api/adaptive-rules").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(0))
                .andExpect(jsonPath("$[0].defaultRule").value(true));
        mockMvc.perform(get("/api/adaptive-rules").session(otherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(put("/api/adaptive-rules/{id}", ruleId)
                        .with(csrf())
                        .session(otherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createdRule))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/adaptive-rules/{id}", ruleId)
                        .with(csrf())
                        .session(otherSession))
                .andExpect(status().isNotFound());

        quiz.setAdaptiveRuleId(ruleId);
        quiz.setAdaptiveRuleName("Careful progression");
        quiz.setLowerScoreThreshold(40.0);
        quiz.setUpperScoreThreshold(75.0);
        quizRepository.save(quiz);

        mockMvc.perform(put("/api/adaptive-rules/{id}", ruleId)
                        .with(csrf())
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Updated progression",
                                "lowerThreshold", 45,
                                "upperThreshold", 85))))
                .andExpect(status().isOk());
        Quiz unchangedSnapshot = quizRepository.findById(quiz.getId()).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(unchangedSnapshot.getLowerScoreThreshold()).isEqualTo(40.0);
        org.assertj.core.api.Assertions.assertThat(unchangedSnapshot.getUpperScoreThreshold()).isEqualTo(75.0);

        mockMvc.perform(delete("/api/adaptive-rules/{id}", ruleId)
                        .with(csrf())
                        .session(ownerSession))
                .andExpect(status().isNoContent());
        Quiz defaultedQuiz = quizRepository.findById(quiz.getId()).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(defaultedQuiz.getAdaptiveRuleId()).isZero();
        org.assertj.core.api.Assertions.assertThat(defaultedQuiz.getAdaptiveRuleName()).isEqualTo("Default rule");
        org.assertj.core.api.Assertions.assertThat(defaultedQuiz.getLowerScoreThreshold()).isEqualTo(60.0);
        org.assertj.core.api.Assertions.assertThat(defaultedQuiz.getUpperScoreThreshold()).isEqualTo(80.0);

        mockMvc.perform(put("/api/adaptive-rules/0")
                        .with(csrf())
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Cannot change",
                                "lowerThreshold", 40,
                                "upperThreshold", 75))))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/adaptive-rules/0")
                        .with(csrf())
                        .session(ownerSession))
                .andExpect(status().isForbidden());
    }

    private User register(String email, Role role) throws Exception {
        mockMvc.perform(post("/api/users/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Scope",
                                "lastName", role.name(),
                                "email", email,
                                "password", "correct-horse",
                                "role", role.name()))))
                .andExpect(status().isCreated());
        User user = findUser(email);
        users.add(user);
        return user;
    }

    private MockHttpSession registerAndLogin(String email, Role role) throws Exception {
        register(email, role);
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

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email).orElseThrow();
    }

    private Classroom createClassroom(String name, User owner, List<User> students) {
        Classroom classroom = new Classroom();
        classroom.setName(name);
        classroom.setSubject("Mathematics");
        classroom.setJoinCode(name);
        classroom.setOwner(owner);
        classroom.setStudents(students);
        classroom = classroomRepository.save(classroom);
        classrooms.add(classroom);
        return classroom;
    }

    private Lesson createLesson(String title, User teacher, Classroom classroom) {
        Lesson lesson = new Lesson();
        lesson.setTitle(title);
        lesson.setTeacher(teacher);
        lesson.setClassroom(classroom);
        lesson = lessonRepository.save(lesson);
        lessons.add(lesson);
        return lesson;
    }

    private Quiz createQuiz(String title, Lesson lesson) {
        Quiz quiz = new Quiz();
        quiz.setTitle(title);
        quiz.setLesson(lesson);
        quiz = quizRepository.save(quiz);
        quizzes.add(quiz);
        return quiz;
    }

    private Progress saveProgress(User student, Lesson lesson) {
        Progress progress = new Progress();
        progress.setUser(student);
        progress.setLesson(lesson);
        progress.setStatus("IN_PROGRESS");
        progress.setSkillLevel(75);
        progress.setCompletionTime(90);
        progress = progressRepository.save(progress);
        progressRecords.add(progress);
        return progress;
    }

    private QuizAttempt saveAttempt(User student, Quiz quiz) {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setStudent(student);
        attempt.setQuiz(quiz);
        attempt.setDifficulty(Difficulty.MEDIUM);
        attempt.setCorrectCount(1);
        attempt.setTotalQuestions(1);
        attempt.setScorePercent(100);
        attempt.setLearnerSubmission(true);
        attempt = attemptRepository.save(attempt);
        attempts.add(attempt);
        return attempt;
    }
}
