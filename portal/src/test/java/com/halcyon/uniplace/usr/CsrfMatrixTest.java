package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.Application;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Company;
import com.halcyon.uniplace.domain.CompanyStatus;
import com.halcyon.uniplace.domain.Posting;
import com.halcyon.uniplace.domain.Role;
import com.halcyon.uniplace.domain.Student;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.service.SettingsService;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-USR-009 (SEC-02): every form that changes data is protected against cross-site request forgery. Each
 * data-changing POST of every role is sent without a CSRF token and with an invalid one (special values); the
 * expected result is a refusal (HTTP 403) and no change of the state the form would change. The settings form is
 * not an exception (SEC-02 names no exception), so it has its own test.
 */
@AutoConfigureMockMvc
@DisplayName("TC-USR-009 [SEC-02] every data-changing request without a valid CSRF token is refused")
class CsrfMatrixTest extends IntegrationTest {

    enum Token { MISSING, INVALID }

    enum Form {
        STUDENT_PROFILE, PASSWORD_CHANGE, APPLY, WITHDRAW, DOCUMENT_UPLOAD,
        POSTING_CREATE, POSTING_UPDATE, POSTING_CLOSE, COMPANY_UPDATE, APPLICATION_REJECT,
        USER_CREATE, COMPANY_APPROVE, ACCOUNT_UNLOCK, DATA_GENERATOR, LOGIN
    }

    /** A request and a reading of the state it would change. */
    record Case(RequestPostProcessor principal, MockHttpServletRequestBuilder request, Supplier<Object> state) {
    }

    @Autowired MockMvc mvc;
    @Autowired PasswordEncoder encoder;
    @Autowired SettingsService settings;

    Student student;
    User studentUser;
    User recruiter;
    User coordinator;
    User locked;
    Company company;
    Company pending;
    Posting posting;
    Posting otherPosting;
    Application application;

    @BeforeEach
    void setUp() {
        company = company("QTech", CompanyStatus.APPROVED);
        pending = company("Desert Bloom", CompanyStatus.PENDING);
        posting = openPosting(company, "Backend Intern", List.of("Java"), 2);
        otherPosting = openPosting(company, "Data Intern", List.of("SQL"), 2);
        student = student("3.20", List.of("Java"));
        studentUser = studentUser(student);
        studentUser.setPasswordHash(encoder.encode("Current123"));
        users.save(studentUser);
        validDocuments(student);
        application = application(student, posting, ApplicationState.SUBMITTED, 70);
        recruiter = recruiter(company);
        coordinator = users.save(new User("qa.coord", "{noop}unused", Role.COORDINATOR, "Coordinator", null));
        locked = new User("qa.locked", "{noop}unused", Role.RECRUITER, "Locked", null);
        locked.setLockedUntil(LocalDateTime.now(clock).plusMinutes(10));
        locked = users.save(locked);
    }

    static Stream<Arguments> everyFormAndToken() {
        return Arrays.stream(Form.values())
                .flatMap(f -> Arrays.stream(Token.values()).map(t -> Arguments.of(f, t)));
    }

    @ParameterizedTest(name = "{0} with {1} token")
    @MethodSource("everyFormAndToken")
    @DisplayName("TC-USR-009 [SEC-02] a data-changing POST without a valid token is refused with 403 and changes nothing")
    void requestWithoutValidTokenIsRefused(Form form, Token token) throws Exception {
        Case c = caseFor(form);
        Object before = c.state().get();
        MockHttpServletRequestBuilder request = c.request();
        if (c.principal() != null) {
            request.with(c.principal());
        }
        if (token == Token.INVALID) {
            request.with(csrf().useInvalidToken());
        }
        mvc.perform(request).andExpect(status().isForbidden());
        assertEquals(before, c.state().get(), form + ": state after the refused request");
    }

    @Tag(KnownDefect.TAG) // defect under verification, D4 (not yet filed)
    @ParameterizedTest(name = "settings with {0} token")
    @EnumSource(Token.class)
    @DisplayName("TC-USR-009 [SEC-02] a Settings change without a valid token is refused and changes nothing (defect under verification, D4)")
    void settingsChangeWithoutValidTokenIsRefused(Token token) throws Exception {
        String before = settings.get(SettingsService.SMTP_FROM);
        MockHttpServletRequestBuilder request = post("/coordinator/settings")
                .param(SettingsService.SMTP_FROM, "csrf-probe@attacker.example")
                .with(as(coordinator, "COORDINATOR"));
        if (token == Token.INVALID) {
            request.with(csrf().useInvalidToken());
        }
        mvc.perform(request).andExpect(status().isForbidden());
        assertEquals(before, settings.get(SettingsService.SMTP_FROM), "smtp.from after the refused request");
    }

    private Case caseFor(Form form) {
        RequestPostProcessor asStudent = as(studentUser, "STUDENT");
        RequestPostProcessor asRecruiter = as(recruiter, "RECRUITER");
        RequestPostProcessor asCoordinator = as(coordinator, "COORDINATOR");
        return switch (form) {
            case STUDENT_PROFILE -> new Case(asStudent, post("/student/profile")
                    .param("fullName", "Changed Name").param("email", "changed@test.qa").param("skills", "Go"),
                    () -> students.findById(student.getId()).orElseThrow().getFullName());
            case PASSWORD_CHANGE -> new Case(asStudent, post("/account/password")
                    .param("current", "Current123").param("next", "Changed123").param("confirm", "Changed123"),
                    () -> users.findById(studentUser.getId()).orElseThrow().getPasswordHash());
            case APPLY -> new Case(asStudent, post("/postings/" + otherPosting.getId() + "/apply")
                    .param("letter", "x".repeat(150)),
                    () -> applications.count());
            case WITHDRAW -> new Case(asStudent, post("/applications/" + application.getId() + "/withdraw"),
                    () -> applications.findById(application.getId()).orElseThrow().getState());
            case DOCUMENT_UPLOAD -> new Case(asStudent, multipart("/student/documents")
                    .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", "%PDF-1.4\n%%EOF".getBytes()))
                    .param("type", "CV"),
                    () -> documents.count() + ":" + documents.findAll().stream().map(d -> d.getStoredName()).sorted().toList());
            case POSTING_CREATE -> new Case(asRecruiter, post("/recruiter/postings").param("title", "Forged posting"),
                    () -> postings.count());
            case POSTING_UPDATE -> new Case(asRecruiter, post("/recruiter/postings/" + posting.getId())
                    .param("title", "Forged title"),
                    () -> postings.findById(posting.getId()).orElseThrow().getTitle());
            case POSTING_CLOSE -> new Case(asRecruiter, post("/recruiter/postings/" + posting.getId() + "/close"),
                    () -> postings.findById(posting.getId()).orElseThrow().getStatus());
            case COMPANY_UPDATE -> new Case(asRecruiter, post("/recruiter/company")
                    .param("name", "Forged Co").param("sector", "Technology").param("contactEmail", "f@test.qa"),
                    () -> companies.findById(company.getId()).orElseThrow().getName());
            case APPLICATION_REJECT -> new Case(asRecruiter, post("/applications/" + application.getId() + "/reject"),
                    () -> applications.findById(application.getId()).orElseThrow().getState());
            case USER_CREATE -> new Case(asCoordinator, post("/coordinator/users")
                    .param("username", "forged.user").param("password", "Abcdefgh12")
                    .param("role", "COORDINATOR").param("displayName", "Forged"),
                    () -> users.count());
            case COMPANY_APPROVE -> new Case(asCoordinator, post("/coordinator/companies/" + pending.getId() + "/approve"),
                    () -> companies.findById(pending.getId()).orElseThrow().getStatus());
            case ACCOUNT_UNLOCK -> new Case(asCoordinator, post("/coordinator/users/" + locked.getId() + "/unlock"),
                    () -> users.findById(locked.getId()).orElseThrow().getLockedUntil());
            case DATA_GENERATOR -> new Case(asCoordinator, post("/coordinator/tools/generate").param("count", "1"),
                    () -> applications.count());
            case LOGIN -> new Case(null, post("/login")
                    .param("username", studentUser.getUsername()).param("password", "Current123"),
                    () -> users.findById(studentUser.getId()).orElseThrow().getFailedAttempts());
        };
    }

    private static RequestPostProcessor as(User u, String role) {
        return user(u.getUsername()).roles(role);
    }
}
