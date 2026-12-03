package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.Company;
import com.halcyon.uniplace.domain.CompanyStatus;
import com.halcyon.uniplace.domain.Posting;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-USR-010 (SEC-07): text entered by users is shown as plain text, never interpreted as HTML. Black-box special
 * values (markup and script payloads), partitioned by output field: company name and posting title.
 */
@AutoConfigureMockMvc
@DisplayName("TC-USR-010 [SEC-07] user-entered text is escaped on every page")
class OutputEscapingTest extends IntegrationTest {

    static final String IMG = "<img src=x onerror=alert(1)>";
    static final String SCRIPT = "\"><script>alert(2)</script>";

    @Autowired MockMvc mvc;

    Posting posting;
    User student;

    @BeforeEach
    void setUp() {
        Company c = company("QTech", CompanyStatus.APPROVED);
        c.setName(IMG);
        companies.save(c);
        posting = openPosting(c, SCRIPT, List.of("Java"), 2);
        student = studentUser(student("3.00", List.of("Java")));
    }

    @Tag(KnownDefect.TAG) // issue #37
    @Test
    @DisplayName("TC-USR-010 [SEC-07] a company name with markup is escaped on the postings list (defect #37)")
    void companyNameIsEscapedOnPostingList() throws Exception {
        mvc.perform(get("/postings").with(asStudent()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(IMG))))
                .andExpect(content().string(containsString("&lt;img src=x onerror=alert(1)&gt;")));
    }

    @Test
    @DisplayName("TC-USR-010 [SEC-07] control: a posting title with a script is escaped on the postings list")
    void postingTitleIsEscapedOnPostingList() throws Exception {
        mvc.perform(get("/postings").with(asStudent()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<script>alert(2)</script>"))));
    }

    @Test
    @DisplayName("TC-USR-010 [SEC-07] control: company name and title are escaped on the posting page")
    void postingPageEscapesBothFields() throws Exception {
        mvc.perform(get("/postings/" + posting.getId()).with(asStudent()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(IMG))))
                .andExpect(content().string(not(containsString("<script>alert(2)</script>"))));
    }

    private RequestPostProcessor asStudent() {
        return user(student.getUsername()).roles("STUDENT");
    }
}
