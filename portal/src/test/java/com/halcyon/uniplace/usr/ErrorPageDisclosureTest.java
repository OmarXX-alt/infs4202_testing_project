package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.Role;
import com.halcyon.uniplace.domain.Student;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-USR-012 (SEC-03): error pages never show stack traces, SQL, class names or other internal details. Gray-box,
 * forced faults. Runs against the real embedded server, because only the servlet container renders the error
 * page, and with the delivered {@code src/main/resources/application.properties} loaded, because the test copy of
 * that file (which replaces it on the test class path) does not contain the {@code server.error.*} settings.
 * Only the database, seeding, scheduler and upload settings are overridden for the test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "file:src/main/resources/application.properties", properties = {
        "spring.datasource.url=jdbc:h2:mem:uniplace-errors;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "uniplace.seed.enabled=false",
        "uniplace.scheduler.enabled=false",
        "uniplace.upload-dir=./target/test-uploads",
        "logging.level.root=WARN"})
@DisplayName("TC-USR-012 [SEC-03] error pages show no internal details")
class ErrorPageDisclosureTest extends IntegrationTest {

    static final String PASSWORD = "Password123";
    static final String HTML = "text/html,application/xhtml+xml";
    static final Pattern CSRF = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    /** Text that only appears when internals leak: exception and Java type names, stack frames, framework packages. */
    static final List<String> INTERNALS = List.of(
            "Exception", "java.lang.", "\tat ", "at org.", "at com.halcyon", "org.springframework", "\"trace\"");

    /** Requests that fail inside the application. */
    enum Fault { NON_NUMERIC_PATH_ID, NON_NUMERIC_PAGE_PARAMETER, UNKNOWN_ENUM_VALUE, NON_NUMERIC_PATH_ID_AS_JSON }

    @LocalServerPort int port;
    @Autowired PasswordEncoder encoder;

    Portal studentBrowser;
    Portal coordinatorBrowser;

    @BeforeEach
    void signIn() throws Exception {
        Student s = student("3.00", List.of("Java"));
        User su = studentUser(s);
        su.setPasswordHash(encoder.encode(PASSWORD));
        users.save(su);
        users.save(new User("qa.coord", encoder.encode(PASSWORD), Role.COORDINATOR, "Coordinator", null));
        studentBrowser = new Portal().signIn(su.getUsername());
        coordinatorBrowser = new Portal().signIn("qa.coord");
    }

    @Tag(KnownDefect.TAG) // issue #38
    @ParameterizedTest(name = "{0}")
    @EnumSource(Fault.class)
    @DisplayName("TC-USR-012 [SEC-03] a request that fails inside the application shows no internals (defect #38)")
    void applicationErrorShowsNoInternals(Fault fault) throws Exception {
        HttpResponse<String> r = switch (fault) {
            case NON_NUMERIC_PATH_ID -> studentBrowser.get("/applications/abc", HTML);
            case NON_NUMERIC_PAGE_PARAMETER -> studentBrowser.get("/notifications?page=abc", HTML);
            case UNKNOWN_ENUM_VALUE -> coordinatorBrowser.postWithToken("/coordinator/users", "/coordinator/users",
                    Map.of("username", "qa.role.x", "password", "Abcdefgh12", "role", "ADMIN", "displayName", "X"));
            case NON_NUMERIC_PATH_ID_AS_JSON -> studentBrowser.get("/applications/abc", "application/json");
        };
        assertTrue(r.statusCode() >= 400, "an error status: " + r.statusCode());
        assertNoInternals(r);
    }

    @Tag(KnownDefect.TAG) // issue #38
    @Test
    @DisplayName("TC-USR-012 [SEC-02, SEC-03] a POST refused for a missing CSRF token shows the denied page (403) without internals (defect #38)")
    void refusedTokenShowsDeniedPageWithoutInternals() throws Exception {
        HttpResponse<String> r = studentBrowser.post("/student/profile",
                Map.of("fullName", "Changed", "email", "changed@test.qa"), HTML);
        assertEquals(403, r.statusCode(), "status of a request refused for its token");
        assertNoInternals(r);
    }

    @Test
    @DisplayName("TC-USR-012 [SEC-03] control: a missing record shows the not-found page without internals")
    void notFoundPageShowsNoInternals() throws Exception {
        HttpResponse<String> r = studentBrowser.get("/postings/999999", HTML);
        assertEquals(404, r.statusCode());
        assertNoInternals(r);
    }

    private static void assertNoInternals(HttpResponse<String> r) {
        String body = r.body();
        for (String marker : INTERNALS) {
            assertFalse(body.contains(marker), "the response (status " + r.statusCode() + ") contains \""
                    + marker.replace("\t", "\\t") + "\": " + excerpt(body, marker));
        }
    }

    private static String excerpt(String body, String marker) {
        int i = body.indexOf(marker);
        return body.substring(Math.max(0, i - 60), Math.min(body.length(), i + 120)).replaceAll("\\s+", " ");
    }

    /** A minimal browser: keeps the session cookie, never follows redirects, reads CSRF tokens from forms. */
    class Portal {

        final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NEVER).build();

        Portal signIn(String username) throws Exception {
            HttpResponse<String> r = postWithToken("/login", "/login", Map.of("username", username, "password", PASSWORD));
            assertEquals("/dashboard", URI.create(r.headers().firstValue("Location").orElse("")).getPath(),
                    "sign-in of " + username);
            return this;
        }

        HttpResponse<String> get(String path, String accept) throws IOException, InterruptedException {
            return http.send(HttpRequest.newBuilder(uri(path)).header("Accept", accept).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> post(String path, Map<String, String> form, String accept)
                throws IOException, InterruptedException {
            return http.send(HttpRequest.newBuilder(uri(path)).header("Accept", accept)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(encode(form))).build(), HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> postWithToken(String path, String tokenPage, Map<String, String> form)
                throws IOException, InterruptedException {
            Matcher m = CSRF.matcher(get(tokenPage, HTML).body());
            assertTrue(m.find(), "a CSRF token on " + tokenPage);
            Map<String, String> withToken = new LinkedHashMap<>(form);
            withToken.put("_csrf", m.group(1));
            return post(path, withToken, HTML);
        }

        private URI uri(String path) {
            return URI.create("http://127.0.0.1:" + port + path);
        }

        private String encode(Map<String, String> form) {
            return form.entrySet().stream()
                    .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                            + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                    .collect(Collectors.joining("&"));
        }
    }
}
