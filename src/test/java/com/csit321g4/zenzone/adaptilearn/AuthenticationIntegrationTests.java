package com.csit321g4.zenzone.adaptilearn;

import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.entity.RememberedAccount;
import com.csit321g4.zenzone.adaptilearn.repository.RememberedAccountRepository;
import com.csit321g4.zenzone.adaptilearn.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthenticationIntegrationTests {

    private static final String REMEMBERED_COOKIE = "ADAPTILEARN_REMEMBERED_DEVICE";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RememberedAccountRepository rememberedAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void clearUsers() {
        rememberedAccountRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void registrationHashesPasswordAndIgnoresSubmittedRewardPoints() throws Exception {
        mockMvc.perform(post("/api/users/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "  Ada ",
                                  "lastName": " Student ",
                                  "email": "ADA@example.com",
                                  "password": "correct-horse",
                                  "role": "STUDENT",
                                  "rewardPoints": 999
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.lastName").value("Student"))
                .andExpect(jsonPath("$.rewardPoints").value(0));

        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        assertThat(user.getFullName()).isEqualTo("Ada Student");
        assertThat(user.getFirstName()).isEqualTo("Ada");
        assertThat(user.getLastName()).isEqualTo("Student");
        assertThat(user.getEmail()).isEqualTo("ada@example.com");
        assertThat(user.getPassword()).isNotEqualTo("correct-horse");
        assertThat(passwordEncoder.matches("correct-horse", user.getPassword())).isTrue();
    }

    @Test
    void loginProtectsApiAndLogoutInvalidatesSession() throws Exception {
        registerStudent();

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());

        MvcResult loginResult = mockMvc.perform(post("/api/users/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ada@example.com","password":"correct-horse"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"));
        mockMvc.perform(get("/api/users").session(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/logout").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void invalidCredentialsAreRejected() throws Exception {
        registerStudent();

        mockMvc.perform(post("/api/users/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ada@example.com","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void accountSwitchIsLimitedToAccountsAuthenticatedInTheSameSession() throws Exception {
        registerStudent();
        registerAccount("teacher@example.com", "Tara Teacher", "TEACHER");
        registerAccount("other@example.com", "Other Student", "STUDENT");

        MvcResult studentLogin = mockMvc.perform(post("/api/users/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ada@example.com","password":"correct-horse"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) studentLogin.getRequest().getSession(false);

        mockMvc.perform(get("/api/auth/accounts").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fullName").value("Ada Student"))
                .andExpect(jsonPath("$[0].email").value("ada@example.com"));

        MvcResult teacherLogin = mockMvc.perform(post("/api/users/login")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"teacher@example.com","password":"correct-horse"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TEACHER"))
                .andReturn();
        session = (MockHttpSession) teacherLogin.getRequest().getSession(false);

        mockMvc.perform(get("/api/auth/accounts").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].fullName").value("Tara Teacher"))
                .andExpect(jsonPath("$[1].email").value("teacher@example.com"));

        mockMvc.perform(post("/api/auth/switch")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"other@example.com"}
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/auth/switch")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ada@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT"));

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"));

        mockMvc.perform(post("/api/auth/logout").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void rememberedAccountsCanBeListedWithoutAnAuthenticatedSession() throws Exception {
        mockMvc.perform(get("/api/auth/remembered-accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rememberedAccountsRemainSelectableAfterLogoutWithoutPasswords() throws Exception {
        registerStudent();
        registerAccount("teacher@example.com", "Tara Teacher", "TEACHER");

        MvcResult studentLogin = login("ada@example.com", null);
        Cookie rememberedCookie = rememberedCookie(studentLogin);
        MockHttpSession session = (MockHttpSession) studentLogin.getRequest().getSession(false);
        assertThat(rememberedAccountRepository.findAll()).hasSize(1);
        assertThat(rememberedAccountRepository.findAll().get(0).getDeviceTokenHash())
                .isNotEqualTo(rememberedCookie.getValue());

        MvcResult teacherLogin = login("teacher@example.com", session, rememberedCookie);
        rememberedCookie = rememberedCookie(teacherLogin);
        session = (MockHttpSession) teacherLogin.getRequest().getSession(false);

        MvcResult logoutResult = mockMvc.perform(post("/api/auth/logout")
                        .with(csrf())
                        .cookie(rememberedCookie)
                        .session(session))
                .andExpect(status().isNoContent())
                .andReturn();
        assertThat(session.isInvalid()).isTrue();
        assertThat(logoutResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .noneMatch(cookie -> cookie.startsWith(REMEMBERED_COOKIE + "=")
                        && cookie.contains("Max-Age=0"));

        mockMvc.perform(get("/api/auth/remembered-accounts").cookie(rememberedCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].fullName").value("Ada Student"))
                .andExpect(jsonPath("$[1].email").value("teacher@example.com"));

        Long studentId = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow().getId();
        mockMvc.perform(post("/api/auth/remembered-login")
                        .cookie(rememberedCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":%d}
                                """.formatted(studentId)))
                .andExpect(status().isForbidden());

        MvcResult rememberedLogin = mockMvc.perform(post("/api/auth/remembered-login")
                        .with(csrf())
                        .cookie(rememberedCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":%d}
                                """.formatted(studentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andReturn();

        MockHttpSession rememberedSession =
                (MockHttpSession) rememberedLogin.getRequest().getSession(false);
        mockMvc.perform(get("/api/auth/me").session(rememberedSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"));

        mockMvc.perform(post("/api/auth/remembered-login")
                        .with(csrf())
                        .cookie(rememberedCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":999999}
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/auth/remembered-accounts/{userId}", studentId)
                        .with(csrf())
                        .cookie(rememberedCookie))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/auth/remembered-accounts").cookie(rememberedCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void expiredRememberedAccountCannotBeListedOrUsedToSignIn() throws Exception {
        registerStudent();
        MvcResult loginResult = login("ada@example.com", null);
        Cookie rememberedCookie = rememberedCookie(loginResult);
        Long studentId = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow().getId();
        RememberedAccount rememberedAccount = rememberedAccountRepository.findAll().get(0);
        rememberedAccount.setExpiresAt(Instant.now().minusSeconds(1));
        rememberedAccountRepository.save(rememberedAccount);

        mockMvc.perform(get("/api/auth/remembered-accounts").cookie(rememberedCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/auth/remembered-login")
                        .with(csrf())
                        .cookie(rememberedCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":%d}
                                """.formatted(studentId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void csrfEndpointIssuesCookieAndTokenForBrowserRequests() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpServletResponse response = csrfResult.getResponse();
        String token = response.getContentAsString()
                .replace("{\"token\":\"", "")
                .replace("\"}", "");

        assertThat(token).isNotBlank();
        assertThat(response.getCookie("XSRF-TOKEN")).isNotNull();
        mockMvc.perform(post("/api/users/register")
                        .cookie(response.getCookie("XSRF-TOKEN"))
                        .header("X-XSRF-TOKEN", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Browser",
                                  "lastName": "Student",
                                  "email": "browser@example.com",
                                  "password": "correct-horse",
                                  "role": "STUDENT"
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void registrationValidationReturnsClearFieldErrors() throws Exception {
        mockMvc.perform(post("/api/users/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "",
                                  "lastName": "",
                                  "email": "not-an-email",
                                  "password": "short",
                                  "role": "STUDENT"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Please correct the highlighted fields."))
                .andExpect(jsonPath("$.fieldErrors.firstName").value("First name is required."))
                .andExpect(jsonPath("$.fieldErrors.lastName").value("Last name is required."))
                .andExpect(jsonPath("$.fieldErrors.email").value("Enter a valid email address."))
                .andExpect(jsonPath("$.fieldErrors.password").value("Password must be between 8 and 72 characters."));
    }

    private void registerStudent() throws Exception {
        mockMvc.perform(post("/api/users/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Ada",
                                  "lastName": "Student",
                                  "email": "ada@example.com",
                                  "password": "correct-horse",
                                  "role": "STUDENT"
                                }
                                """))
                .andExpect(status().isCreated());
    }

    private MvcResult login(String email, MockHttpSession session, Cookie... cookies) throws Exception {
        var request = post("/api/users/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"correct-horse"}
                        """.formatted(email));
        if (session != null) request.session(session);
        if (cookies.length > 0) request.cookie(cookies);
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn();
    }

    private Cookie rememberedCookie(MvcResult result) {
        String header = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(value -> value.startsWith(REMEMBERED_COOKIE + "="))
                .findFirst()
                .orElseThrow();
        int cookieEnd = header.indexOf(';');
        String value = header.substring(REMEMBERED_COOKIE.length() + 1, cookieEnd);
        assertThat(header).contains("HttpOnly", "SameSite=Lax", "Path=/api", "Max-Age=2592000");
        return new Cookie(REMEMBERED_COOKIE, value);
    }

    private void registerAccount(String email, String fullName, String role) throws Exception {
        String[] name = fullName.split(" ", 2);
        mockMvc.perform(post("/api/users/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "%s",
                                  "lastName": "%s",
                                  "email": "%s",
                                  "password": "correct-horse",
                                  "role": "%s"
                                }
                                """.formatted(name[0], name[1], email, role)))
                .andExpect(status().isCreated());
    }
}
