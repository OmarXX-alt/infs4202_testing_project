package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.Application;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Company;
import com.halcyon.uniplace.domain.CompanyStatus;
import com.halcyon.uniplace.domain.DocumentType;
import com.halcyon.uniplace.domain.Posting;
import com.halcyon.uniplace.domain.Student;
import com.halcyon.uniplace.domain.StudentDocument;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-USR-006 (USR-05, SEC-05): a Student sees and changes only their own data; any other access returns the
 * access-denied page and reveals nothing about the record. Gray-box: requests go straight to record URLs with
 * another student's identifier, as a tampered link would. Equivalence classes: own record, another student's
 * record, a record that does not exist.
 */
@AutoConfigureMockMvc
@DisplayName("TC-USR-006 [USR-05, SEC-05] a student cannot read or change another student's data")
class StudentIsolationTest extends IntegrationTest {

    static final long MISSING_ID = 999_999L;

    @Autowired MockMvc mvc;

    Student amal;
    Student omar;
    User amalUser;
    Application amalApplication;
    Application omarApplication;
    StudentDocument omarCv;

    @BeforeEach
    void setUp() {
        Company company = company("QTech", CompanyStatus.APPROVED);
        Posting amalPosting = openPosting(company, "Amal Posting Title", List.of("Java"), 2);
        Posting omarPosting = openPosting(company, "Omar Posting Title", List.of("SQL"), 2);
        amal = student("3.40", List.of("Java"));
        omar = student("2.90", List.of("SQL"));
        amalUser = studentUser(amal);
        studentUser(omar);
        validDocuments(omar);
        amalApplication = application(amal, amalPosting, ApplicationState.SUBMITTED, 70);
        omarApplication = application(omar, omarPosting, ApplicationState.SUBMITTED, 60);
        omarCv = documents.findAll().stream()
                .filter(d -> d.getStudent().getId().equals(omar.getId()) && d.getType() == DocumentType.CV)
                .findFirst().orElseThrow();
    }

    @Test
    @DisplayName("TC-USR-006 [USR-05] control: a student opens their own application")
    void ownApplicationIsVisible() throws Exception {
        mvc.perform(get("/applications/" + amalApplication.getId()).with(amal()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Amal Posting Title")));
    }

    @Tag(KnownDefect.TAG) // issue #34
    @Test
    @DisplayName("TC-USR-006 [USR-05, SEC-05] another student's application returns the denied page with none of its data (defect #34)")
    void otherStudentsApplicationIsDenied() throws Exception {
        mvc.perform(get("/applications/" + omarApplication.getId()).with(amal()))
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString(omar.getFullName()))))
                .andExpect(content().string(not(containsString("Omar Posting Title"))))
                .andExpect(content().string(not(containsString(omarApplication.getLetter()))));
    }

    @Test
    @DisplayName("TC-USR-006 [USR-05, SEC-05] another student's document returns the denied page")
    void otherStudentsDocumentIsDenied() throws Exception {
        mvc.perform(get("/documents/" + omarCv.getId()).with(amal()))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Access denied")));
    }

    @Test
    @DisplayName("TC-USR-006 [USR-05, SEC-05] withdrawing another student's application is refused and changes nothing")
    void otherStudentsApplicationCannotBeWithdrawn() throws Exception {
        mvc.perform(post("/applications/" + omarApplication.getId() + "/withdraw").with(amal()).with(csrf()))
                .andExpect(status().isForbidden());
        assertEquals(ApplicationState.SUBMITTED,
                applications.findById(omarApplication.getId()).orElseThrow().getState());
    }

    @Test
    @DisplayName("TC-USR-006 [USR-05] the student's application list shows only their own applications")
    void listShowsOnlyOwnApplications() throws Exception {
        mvc.perform(get("/applications").with(amal()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Amal Posting Title")))
                .andExpect(content().string(not(containsString("Omar Posting Title"))));
    }

    @Tag(KnownDefect.TAG) // defect under verification, D12 (not yet filed); clarification C-04
    @Test
    @DisplayName("TC-USR-006 [USR-05] a forbidden document and a missing one give the same response (defect under verification, D12)")
    void forbiddenAndMissingRecordsLookTheSame() throws Exception {
        MvcResult forbidden = mvc.perform(get("/documents/" + omarCv.getId()).with(amal())).andReturn();
        MvcResult missing = mvc.perform(get("/documents/" + MISSING_ID).with(amal())).andReturn();
        assertEquals(forbidden.getResponse().getStatus(), missing.getResponse().getStatus(),
                "status of a forbidden record versus a missing record");
    }

    private RequestPostProcessor amal() {
        return user(amalUser.getUsername()).roles("STUDENT");
    }
}
