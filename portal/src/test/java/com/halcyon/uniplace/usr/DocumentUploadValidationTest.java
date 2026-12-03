package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.DocumentType;
import com.halcyon.uniplace.domain.Student;
import com.halcyon.uniplace.domain.StudentDocument;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.service.BusinessRuleException;
import com.halcyon.uniplace.service.DocumentService;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

import java.io.ByteArrayOutputStream;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-USR-011 (STU-04, SEC-06): CV at most 2 MB and transcript at most 5 MB, PDF only, safe stored names, and every
 * refusal shown as a normal page with a clear message. Boundary values on the size (1 MB = 1,048,576 bytes, as
 * implemented; clarification C-09), equivalence partitions on file type and name. The service rules run in the
 * Spring context; the request-size refusal is checked on the real embedded server with the delivered
 * {@code application.properties}, because only the servlet container enforces the multipart limit.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "file:src/main/resources/application.properties", properties = {
        "spring.datasource.url=jdbc:h2:mem:uniplace-uploads;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "uniplace.seed.enabled=false",
        "uniplace.scheduler.enabled=false",
        "uniplace.upload-dir=./target/test-uploads",
        "logging.level.root=WARN"})
@DisplayName("TC-USR-011 [STU-04, SEC-06] document upload limits, type and names")
class DocumentUploadValidationTest extends IntegrationTest {

    static final String PASSWORD = "Password123";
    static final Pattern CSRF = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired DocumentService service;
    @Autowired PasswordEncoder encoder;
    @LocalServerPort int port;

    Student student;
    User studentUser;

    @BeforeEach
    void setUp() {
        student = student("3.00", List.of("Java"));
        studentUser = studentUser(student);
        studentUser.setPasswordHash(encoder.encode(PASSWORD));
        users.save(studentUser);
    }

    @ParameterizedTest(name = "{0} of {1} bytes accepted")
    @CsvSource({"CV, 2000000", "CV, 2097152", "TRANSCRIPT, 5000000", "TRANSCRIPT, 5242880"})
    @DisplayName("TC-USR-011 [STU-04] sizes at or below the limit are accepted")
    void sizesAtTheLimitAreAccepted(DocumentType type, int bytes) {
        StudentDocument d = service.upload(student, type, pdf("doc.pdf", bytes), today().minusDays(1));
        assertEquals(bytes, d.getSizeBytes());
    }

    @ParameterizedTest(name = "{0} of {1} bytes refused")
    @CsvSource({"CV, 2097153", "TRANSCRIPT, 5242881"})
    @DisplayName("TC-USR-011 [STU-04] one byte over the limit is refused with a size message and nothing is stored")
    void oneByteOverIsRefused(DocumentType type, int bytes) {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.upload(student, type, pdf("doc.pdf", bytes), today().minusDays(1)));
        assertTrue(ex.getMessage().contains("MB"), ex.getMessage());
        assertTrue(documents.findByStudentAndType(student, type).isEmpty());
    }

    @Test
    @DisplayName("TC-USR-011 [STU-04, SEC-06] a text file renamed .pdf is refused as not a PDF")
    void renamedTextFileIsRefused() {
        MockMultipartFile text = new MockMultipartFile("file", "cv.pdf", "application/pdf",
                "plain notes, not a PDF".getBytes(StandardCharsets.UTF_8));
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.upload(student, DocumentType.CV, text, null));
        assertTrue(ex.getMessage().contains("PDF"), ex.getMessage());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"../../evil.pdf", "..\\..\\evil.pdf", "<b>cv</b>.pdf"})
    @DisplayName("TC-USR-011 [SEC-06] stored and displayed names contain no path segments or markup")
    void unsafeNamesAreSanitised(String name) {
        StudentDocument d = service.upload(student, DocumentType.CV, pdf(name, 1000), null);
        assertFalse(d.getOriginalName().contains("/") || d.getOriginalName().contains("\\")
                || d.getOriginalName().contains("<") || d.getOriginalName().contains(".."), d.getOriginalName());
    }

    @Test
    @DisplayName("TC-USR-011 [STU-04] a second CV replaces the first")
    void secondCvReplacesFirst() {
        service.upload(student, DocumentType.CV, pdf("one.pdf", 1000), null);
        service.upload(student, DocumentType.CV, pdf("two.pdf", 1000), null);
        assertEquals(1, documents.findAll().stream()
                .filter(d -> d.getStudent().getId().equals(student.getId()) && d.getType() == DocumentType.CV).count());
    }

    @Tag(KnownDefect.TAG) // issue #67
    @Test
    @DisplayName("TC-USR-011 [STU-04, USA-01] a 7 MB transcript is refused with a normal page that explains the size limit (defect #67)")
    void oversizedRequestShowsSizeMessage() throws Exception {
        HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        String token = token(http, "/login");
        HttpResponse<String> login = http.send(HttpRequest.newBuilder(uri("/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=" + enc(studentUser.getUsername())
                        + "&password=" + enc(PASSWORD) + "&_csrf=" + enc(token))).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, login.statusCode(), "sign-in");

        String boundary = "----uniplace" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        part(body, boundary, "_csrf", token(http, "/student/profile"));
        part(body, boundary, "type", "TRANSCRIPT");
        part(body, boundary, "issueDate", today().minusDays(1).toString());
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"t.pdf\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(pdfBytes(7 * 1024 * 1024));
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpResponse<String> r = http.send(HttpRequest.newBuilder(uri("/student/documents"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(),
                HttpResponse.BodyHandlers.ofString());
        assertTrue(r.body().contains("MB"), "status " + r.statusCode() + ", page explains the limit; body was: \""
                + r.body().substring(0, Math.min(200, r.body().length())) + "\"");
    }

    private String token(HttpClient http, String page) throws Exception {
        Matcher m = CSRF.matcher(http.send(HttpRequest.newBuilder(uri(page)).GET().build(),
                HttpResponse.BodyHandlers.ofString()).body());
        assertTrue(m.find(), "a CSRF token on " + page);
        return m.group(1);
    }

    private static void part(ByteArrayOutputStream out, String boundary, String name, String value) {
        out.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value
                + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    static MockMultipartFile pdf(String name, int bytes) {
        return new MockMultipartFile("file", name, "application/pdf", pdfBytes(bytes));
    }

    static byte[] pdfBytes(int bytes) {
        byte[] b = new byte[bytes];
        Arrays.fill(b, (byte) ' ');
        byte[] head = "%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(head, 0, b, 0, Math.min(head.length, bytes));
        return b;
    }
}
