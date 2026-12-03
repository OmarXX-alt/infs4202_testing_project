package com.halcyon.uniplace.off;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.ApplicationState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-OFF-002 (OFF-01, USA-01): issuing an offer validates the allowance (0 to the posting's 3,000.00), the weekly
 * hours (10 to 40, whole hours) and the dates (inside the posting period, end not before start); every invalid
 * value is refused, no offer is created, and the message names the field as the form labels it. Black-box
 * boundary values and invalid partitions, one field at a time, sent through the real form endpoint.
 */
@AutoConfigureMockMvc
@DisplayName("TC-OFF-002 [OFF-01, USA-01] offer terms are validated with clear messages")
class OfferIssueValidationTest extends OfferTestSupport {

    /** Internal names that must not reach the user (USA-01). */
    static final List<String> INTERNAL = List.of("monthlyAllowance", "weeklyHours", "startDate", "endDate", "posting.");

    @Autowired MockMvc mvc;

    /** field, value; "end-before-start" and "start-before-posting" are computed from the posting dates. */
    static final String INVALID = """
            monthlyAllowance, -0.01
            monthlyAllowance, 3000.01
            monthlyAllowance, abc
            weeklyHours, 9
            weeklyHours, 41
            weeklyHours, 20.5
            startDate, start-before-posting
            endDate, end-before-start
            startDate, 20/12/2026
            """;

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(textBlock = INVALID)
    @DisplayName("TC-OFF-002 [OFF-01] every invalid value is refused and no offer is created")
    void invalidValueIsRefused(String field, String value) throws Exception {
        var a = applicant(ApplicationState.INTERVIEW);
        String error = issue(a.application().getId(), field, value);
        assertNotNull(error, "an error message");
        assertTrue(offers.findByApplication(a.application()).isEmpty(), "no offer created");
        assertEquals(ApplicationState.INTERVIEW, reload(a.application()).getState());
    }

    @Tag(KnownDefect.TAG) // issue #69
    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(textBlock = INVALID)
    @DisplayName("TC-OFF-002 [USA-01] the refusal names the field as the form labels it, not by its internal name (defect #69)")
    void messageUsesFormLabels(String field, String value) throws Exception {
        var a = applicant(ApplicationState.INTERVIEW);
        String error = issue(a.application().getId(), field, value);
        assertNotNull(error, "an error message");
        for (String internal : INTERNAL) {
            assertFalse(error.contains(internal), "message \"" + error + "\" contains \"" + internal + "\"");
        }
    }

    @Test
    @DisplayName("TC-OFF-002 [OFF-01] control: the lower limits (0.00, 10 h, one-day period) are accepted")
    void lowerLimitsAreAccepted() throws Exception {
        var a = applicant(ApplicationState.INTERVIEW);
        mvc.perform(base(a.application().getId())
                        .param("monthlyAllowance", "0").param("weeklyHours", "10")
                        .param("startDate", posting.getStartDate().toString())
                        .param("endDate", posting.getStartDate().toString()))
                .andExpect(status().is3xxRedirection());
        assertTrue(offers.findByApplication(a.application()).isPresent());
    }

    @Test
    @DisplayName("TC-OFF-002 [OFF-01] control: the upper limits (3000.00, 40 h, the posting period) are accepted; a second offer is refused")
    void upperLimitsAreAcceptedOnce() throws Exception {
        var a = applicant(ApplicationState.INTERVIEW);
        assertEquals(null, issue(a.application().getId(), "monthlyAllowance", "3000.00"));
        String second = issue(a.application().getId(), "monthlyAllowance", "3000.00");
        assertEquals("An offer was already issued for this application.", second);
    }

    /** Sends the default valid terms with one field replaced; returns the flash error, or null on success. */
    private String issue(Long applicationId, String field, String value) throws Exception {
        String start = posting.getStartDate().toString();
        String end = posting.getEndDate().toString();
        String allowance = "3000.00";
        String hours = "40";
        switch (field) {
            case "monthlyAllowance" -> allowance = value;
            case "weeklyHours" -> hours = value;
            case "startDate" -> start = "start-before-posting".equals(value)
                    ? posting.getStartDate().minusDays(1).toString() : value;
            case "endDate" -> {
                start = posting.getStartDate().plusDays(10).toString();
                end = posting.getStartDate().plusDays(9).toString();
            }
            default -> throw new IllegalArgumentException(field);
        }
        var result = mvc.perform(base(applicationId).param("monthlyAllowance", allowance).param("weeklyHours", hours)
                        .param("startDate", start).param("endDate", end))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        return (String) result.getFlashMap().get("error");
    }

    private MockHttpServletRequestBuilder base(Long applicationId) {
        return post("/applications/" + applicationId + "/offer")
                .with(user(recruiter.getUsername()).roles("RECRUITER")).with(csrf());
    }
}
