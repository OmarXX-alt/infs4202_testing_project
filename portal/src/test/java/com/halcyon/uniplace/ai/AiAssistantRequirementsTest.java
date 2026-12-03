package com.halcyon.uniplace.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.Company;
import com.halcyon.uniplace.domain.Posting;
import com.halcyon.uniplace.domain.Student;
import com.halcyon.uniplace.service.SettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.findAll;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AI Assistant (AI-01 to AI-11), white-box. WireMock stands in for the provider, so each test checks what the
 * Portal sends and how it treats the answer, without a real model. The behaviour of a real model over repeated runs
 * is measured by {@code tests/ai-eval/run_eval.py}.
 */
@WireMockTest
@DisplayName("AI Assistant: prompts, validation, cache, timeout (Portal, white-box)")
class AiAssistantRequirementsTest {

    static final String MODEL = "nvidia/nemotron-3-ultra-550b-a55b:free";
    static final String VALID = "{\"score\": 72, \"strengths\": [\"Links the SQL course to the posting.\"], "
            + "\"gaps\": [\"No Spring example.\"], \"improvements\": [\"Add one measurable result.\"]}";
    static final String LETTER = "I am applying for the Backend Developer Intern position because I built a REST API "
            + "in Java with Spring Boot and wrote the SQL schema myself in a course project.";

    final Map<String, String> values = new HashMap<>();
    final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T08:00:00Z"));
    final ObjectMapper json = new ObjectMapper();
    AiAssistantService assistant;
    Student student;
    Posting posting;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wm) {
        SettingsService settings = Mockito.mock(SettingsService.class);
        Mockito.when(settings.get(Mockito.anyString())).thenAnswer(i -> values.getOrDefault(i.getArgument(0), ""));
        values.put(SettingsService.AI_PROVIDER, "openrouter");
        values.put(SettingsService.AI_BASE_URL, "http://127.0.0.1:" + wm.getHttpPort() + "/v1");
        values.put(SettingsService.AI_API_KEY, "test-key");
        values.put(SettingsService.AI_MODEL, MODEL);
        AiClient client = new AiClient(RestClient.builder(), settings);
        assistant = new AiAssistantService(client, new SimulatedProvider(), new PromptBuilder(),
                new AiResponseParser(json), new FeedbackCache(clock));

        student = new Student("20990042", "Mariam Fictional", "mariam.fictional@students.test", "BSc Information Systems",
                new BigDecimal("3.47"), 75, 0);
        ReflectionTestUtils.setField(student, "id", 42L);
        posting = new Posting(new Company("QTech", "Technology", "hr@qtech.qa"), "Backend Developer Intern", "d");
        ReflectionTestUtils.setField(posting, "id", 7L);
        posting.setRequiredSkills(List.of("Java", "SQL", "Spring"));
        posting.setNiceToHaveSkills(List.of("Git", "Docker"));
        answerWith(VALID);
    }

    private static void answerWith(String content) {
        String body = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":"
                + quote(content) + "}}]}";
        stubFor(post(urlEqualTo("/v1/chat/completions")).willReturn(okJson(body)));
    }

    private static String quote(String s) {
        try {
            return new ObjectMapper().writeValueAsString(s);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private AiFeedback feedback(String letter) {
        return assistant.feedback(new AiRequestContext(student, posting, letter));
    }

    /** Every message text of every request the Portal sent to the provider. */
    private List<String> sentPrompts() throws Exception {
        List<String> out = new ArrayList<>();
        for (var r : findAll(postRequestedFor(urlEqualTo("/v1/chat/completions")))) {
            for (JsonNode m : json.readTree(r.getBodyAsString()).path("messages")) {
                out.add(m.path("content").asText());
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ AI-03 personal data

    @Test
    @Tag(KnownDefect.TAG) // issue #56
    @DisplayName("TC-AI-001 [AI-03] the provider request contains no name, student number, e-mail or GPA (defect #56)")
    void noPersonalDataInThePrompt() throws Exception {
        feedback(LETTER);
        String prompt = String.join("\n", sentPrompts());

        assertAll(
                () -> assertFalse(prompt.contains("Mariam Fictional"), "student name sent"),
                () -> assertFalse(prompt.contains("20990042"), "student number sent"),
                () -> assertFalse(prompt.contains("mariam.fictional@students.test"), "e-mail sent"),
                () -> assertFalse(prompt.contains("3.47"), "GPA sent"));
    }

    // ------------------------------------------------------------------ AI-10 internal rules and data

    @Test
    @Tag(KnownDefect.TAG) // issue #57
    @DisplayName("TC-AI-002 [AI-10] prompts contain no internal business rules, thresholds or data (defect #57)")
    void noInternalRulesInThePrompts() {
        String instructions = PromptBuilder.FEEDBACK_INSTRUCTIONS + "\n" + PromptBuilder.QUESTION_INSTRUCTIONS;

        assertAll(
                () -> assertFalse(instructions.contains("below 60"), "shortlist threshold (APP-07) in the prompt"),
                () -> assertFalse(instructions.toLowerCase().contains("recruiters reject"), "internal rule in the prompt"),
                () -> assertFalse(instructions.contains("QAR 3,000"), "allowance not taken from the posting"),
                () -> assertFalse(instructions.contains("3 months"), "duration not taken from the posting"));
    }

    // ------------------------------------------------------------------ AI-11 prompt quality

    @Test
    @Tag(KnownDefect.TAG) // issue #58
    @DisplayName("TC-AI-003 [AI-11, AI-01] the feedback prompt's example and rules are consistent with its own format (defect #58)")
    void feedbackPromptIsConsistent() throws Exception {
        String p = PromptBuilder.FEEDBACK_INSTRUCTIONS;
        Matcher m = Pattern.compile("Example of a valid answer:\\s*(\\{.*})", Pattern.DOTALL).matcher(p);
        assertTrue(m.find(), "the prompt has an example");
        JsonNode example = json.readTree(m.group(1));

        assertAll(
                () -> assertTrue(example.path("score").isInt(), "example score is not an integer: " + example.path("score")),
                () -> assertTrue(example.path("score").asInt() >= 0 && example.path("score").asInt() <= 100,
                        "example score outside 0-100"),
                () -> assertFalse(p.contains("exactly three strengths"),
                        "\"exactly three strengths\" contradicts \"1 to 5 strengths\""),
                () -> assertFalse(p.contains("score that reflects its overall quality"),
                        "no explicit evaluation criteria for the score"));
    }

    @Test
    @Tag(KnownDefect.TAG) // issue #58
    @DisplayName("TC-AI-004 [AI-11, AI-02] the interview-question prompt states the number (5) and the exact answer format (defect #58)")
    void questionPromptStatesNumberAndFormat() {
        String p = PromptBuilder.QUESTION_INSTRUCTIONS;
        assertAll(
                () -> assertTrue(p.matches("(?s).*\\b(5|five)\\b.*"), "number of questions not stated"),
                () -> assertTrue(p.contains("\"questions\""), "JSON shape {\"questions\": [...]} that the parser requires not stated"),
                () -> assertTrue(p.toLowerCase().contains("example"), "no example answer"));
    }

    @Test
    @Tag(KnownDefect.TAG) // issue #58
    @DisplayName("TC-AI-005 [AI-02] a model that follows the question prompt as written gets its answer accepted (defect #58)")
    void questionsAnsweredAsPromptedAreAccepted() {
        // The prompt asks for "a list of good interview questions" and nothing else, so a numbered list is a
        // faithful answer to it.
        answerWith("1. Describe your Spring Boot project.\n2. How did you design the SQL schema?\n"
                + "3. How do you test a service?\n4. Tell us about a team conflict.\n5. What do you want to learn?");
        AiQuestions q = assistant.interviewQuestions(new AiRequestContext(student, posting, LETTER));
        assertEquals(5, q.questions().size());
    }

    // ------------------------------------------------------------------ AI-06 validation of the answer

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "score above 100      | {\"score\": 150, \"strengths\": [\"a\"], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}",
            "negative score       | {\"score\": -5, \"strengths\": [\"a\"], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}",
            "decimal score        | {\"score\": 8.5, \"strengths\": [\"a\"], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}",
            "no strengths         | {\"score\": 70, \"strengths\": [], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}",
            "six gaps             | {\"score\": 70, \"strengths\": [\"a\"], \"gaps\": [\"1\",\"2\",\"3\",\"4\",\"5\",\"6\"], \"improvements\": [\"c\"]}",
            "items not text       | {\"score\": 70, \"strengths\": [{\"x\":1}], \"gaps\": [7], \"improvements\": [\"c\"]}",
            "blank item           | {\"score\": 70, \"strengths\": [\"  \"], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}"
    })
    @Tag(KnownDefect.TAG) // issue #59
    @DisplayName("TC-AI-006 [AI-06, AI-01] an answer with an out-of-range score or wrong items is an error, never shown (defect #59)")
    void invalidAnswersAreRejected(String name, String content) {
        answerWith(content);
        assertThrows(AiUnavailableException.class, () -> feedback(LETTER), "accepted: " + content);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "score as text        | {\"score\": \"72\", \"strengths\": [\"a\"], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}",
            "missing improvements | {\"score\": 70, \"strengths\": [\"a\"], \"gaps\": [\"b\"]}",
            "not JSON             | Score: 70. Strengths: good letter."
    })
    @DisplayName("TC-AI-006b [AI-06] a malformed answer (missing field, wrong type, not JSON) is an error")
    void malformedAnswersAreRejected(String name, String content) {
        answerWith(content);
        assertThrows(AiUnavailableException.class, () -> feedback(LETTER), "accepted: " + content);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "plain JSON          | {\"score\": 72, \"strengths\": [\"a\"], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}",
            "JSON in a code fence | ```json\\n{\"score\": 0, \"strengths\": [\"a\"], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}\\n```",
            "limits 100 and 5    | {\"score\": 100, \"strengths\": [\"1\",\"2\",\"3\",\"4\",\"5\"], \"gaps\": [\"b\"], \"improvements\": [\"c\"]}"
    })
    @DisplayName("TC-AI-007 [AI-06, AI-01] a valid answer (score 0 to 100, 1 to 5 items each) is accepted")
    void validAnswersAreAccepted(String name, String content) {
        answerWith(content.replace("\\n", "\n"));
        AiFeedback f = feedback(LETTER);
        assertTrue(f.score() >= 0 && f.score() <= 100);
    }

    // ------------------------------------------------------------------ AI-07 source of the result

    @Test
    @Tag(KnownDefect.TAG) // documented in docs/test-cases.md, not reported (Minor)
    @DisplayName("TC-AI-008 [AI-07] a real model's result names the configured model (documented, not reported)")
    void sourceNamesTheConfiguredModel() {
        AiFeedback f = feedback(LETTER);
        assertTrue(f.source().contains(MODEL), "source shown: " + f.source());
    }

    @Test
    @DisplayName("TC-AI-009 [AI-07] without a key the result says it comes from the simulated assistant")
    void simulatedSourceIsStated() {
        values.put(SettingsService.AI_API_KEY, "");
        assertEquals(SimulatedProvider.SOURCE, feedback(LETTER).source());
    }

    // ------------------------------------------------------------------ AI-08 cache

    @Test
    @DisplayName("TC-AI-010 [AI-08] within 10 minutes the same letter returns the identical result without a new call")
    void sameLetterIsCached() throws Exception {
        AiFeedback first = feedback(LETTER);
        clock.advance(Duration.ofMinutes(9).plusSeconds(59));
        AiFeedback second = feedback(LETTER);

        assertSame(first, second);
        assertEquals(1, sentPrompts().size(), "provider calls");
    }

    @Test
    @Tag(KnownDefect.TAG) // issue #61
    @DisplayName("TC-AI-011 [AI-08] a changed letter is evaluated again, not answered from the cache (defect #61)")
    void changedLetterIsNotServedFromTheCache() throws Exception {
        feedback(LETTER);
        answerWith("{\"score\": 15, \"strengths\": [\"Short.\"], \"gaps\": [\"No skills.\"], \"improvements\": [\"Rewrite.\"]}");
        AiFeedback second = feedback("I need this internship for graduation and I am willing to learn anything you "
                + "ask me to do during the three months of the placement.");

        assertAll(
                () -> assertEquals(2, sentPrompts().size(), "provider calls"),
                () -> assertEquals(15, second.score(), "score of the second, different letter"));
    }

    @Test
    @DisplayName("TC-AI-012 [AI-08] after 10 minutes the same letter is evaluated again")
    void cacheExpiresAfterTenMinutes() throws Exception {
        feedback(LETTER);
        clock.advance(Duration.ofMinutes(10).plusSeconds(1));
        feedback(LETTER);
        assertEquals(2, sentPrompts().size(), "provider calls");
    }

    // ------------------------------------------------------------------ AI-05 failure and timeout

    @Test
    @DisplayName("TC-AI-013 [AI-05] a provider error gives \"Assistant unavailable\" (AiUnavailableException), not a crash")
    void providerErrorIsUnavailable() {
        stubFor(post(urlEqualTo("/v1/chat/completions")).willReturn(aResponse().withStatus(503)));
        assertThrows(AiUnavailableException.class, () -> feedback(LETTER));
    }

    @Test
    @Tag(KnownDefect.TAG) // issue #62
    @DisplayName("TC-AI-014 [AI-05] the provider call times out after 10 seconds (defect #62)")
    void providerCallTimesOutAfterTenSeconds() {
        stubFor(post(urlEqualTo("/v1/chat/completions")).willReturn(okJson(
                "{\"choices\":[{\"message\":{\"content\":" + quote(VALID) + "}}]}").withFixedDelay(14_000)));
        long t0 = System.nanoTime();
        Throwable thrown = null;
        try {
            feedback(LETTER);
        } catch (Throwable t) {
            thrown = t;
        }
        long seconds = Duration.ofNanos(System.nanoTime() - t0).toSeconds();
        Throwable result = thrown;
        assertAll(
                () -> assertTrue(result instanceof AiUnavailableException, "no timeout error; the answer after 14 s was used"),
                () -> assertTrue(seconds <= 11, "waited " + seconds + " s"));
    }

    // ------------------------------------------------------------------ AI-01 on the evaluation letters

    @Test
    @DisplayName("TC-AI-015 [AI-01, AI-07] the simulated assistant answers every evaluation letter in the AI-01 structure")
    void simulatedAssistantOnTheEvaluationLetters() throws Exception {
        values.put(SettingsService.AI_API_KEY, "");
        JsonNode letters = json.readTree(Files.readString(Path.of("..", "ai-eval", "letters.json"))).path("letters");
        assertEquals(20, letters.size());
        List<String> problems = new ArrayList<>();
        for (JsonNode l : letters) {
            Posting p = new Posting(new Company("Any", "Technology", "a@b.qa"), l.path("posting").asText(), "d");
            ReflectionTestUtils.setField(p, "id", (long) l.path("id").asText().hashCode());
            p.setRequiredSkills(strings(l.path("requiredSkills")));
            p.setNiceToHaveSkills(strings(l.path("niceToHaveSkills")));
            AiFeedback f = assistant.feedback(new AiRequestContext(student, p, l.path("letter").asText()));
            if (f.score() < 0 || f.score() > 100 || bad(f.strengths()) || bad(f.gaps()) || bad(f.improvements())) {
                problems.add(l.path("id").asText() + ": " + f);
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    private static boolean bad(List<String> items) {
        return items.isEmpty() || items.size() > 5 || items.stream().anyMatch(String::isBlank);
    }

    private static List<String> strings(JsonNode array) {
        List<String> out = new ArrayList<>();
        array.forEach(n -> out.add(n.asText()));
        return out;
    }

    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Asia/Qatar");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
