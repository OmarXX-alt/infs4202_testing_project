package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.Application;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Company;
import com.halcyon.uniplace.domain.CompanyStatus;
import com.halcyon.uniplace.domain.DocumentType;
import com.halcyon.uniplace.domain.Posting;
import com.halcyon.uniplace.domain.Role;
import com.halcyon.uniplace.domain.Student;
import com.halcyon.uniplace.domain.StudentDocument;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.service.DocumentService;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.file.Files;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-USR-007 (USR-05, SEC-05, POS-05): a recruiter sees and changes only the records of their own company. Gray-box:
 * requests go straight to record URLs of another company, as a tampered link would. Equivalence classes and
 * decision table: own company, another company, no company; read and write; coordinator as control.
 */
@AutoConfigureMockMvc
@DisplayName("TC-USR-007 [USR-05, SEC-05, POS-05] a recruiter cannot read or change another company's records")
class RecruiterIsolationTest extends IntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired DocumentService documentService;

    User qtech;
    User noCompany;
    Posting qtechPosting;
    Posting gulfPosting;
    Application gulfApplication;
    Student outsider;
    StudentDocument outsiderCv;

    @BeforeEach
    void setUp() throws Exception {
        Company qtechCompany = company("QTech", CompanyStatus.APPROVED);
        Company gulfBank = company("Gulf Bank", CompanyStatus.APPROVED);
        qtech = recruiter(qtechCompany);
        recruiter(gulfBank);
        noCompany = users.save(new User("recruiter.newco", "{noop}unused", Role.RECRUITER, "No Company", "n@test.qa"));
        users.save(new User("qa.coord", "{noop}unused", Role.COORDINATOR, "Coordinator", null));
        qtechPosting = openPosting(qtechCompany, "QTech Own Posting", List.of("Java"), 2);
        gulfPosting = openPosting(gulfBank, "Gulf Bank Risk Intern", List.of("Python"), 2);
        Student applicant = student("3.20", List.of("Python"));
        gulfApplication = application(applicant, gulfPosting, ApplicationState.SUBMITTED, 65);
        outsider = student("3.50", List.of("Excel"));
        validDocuments(outsider);
        outsiderCv = documents.findAll().stream()
                .filter(d -> d.getStudent().getId().equals(outsider.getId()) && d.getType() == DocumentType.CV)
                .findFirst().orElseThrow();
        var file = documentService.pathOf(outsiderCv);
        Files.createDirectories(file.getParent());
        Files.write(file, "%PDF-1.4\n%test CV\n".getBytes());
    }

    @Test
    @DisplayName("TC-USR-007 [USR-05] another company's candidate list is refused")
    void otherCompanysCandidateListIsDenied() throws Exception {
        mvc.perform(get("/recruiter/postings/" + gulfPosting.getId() + "/candidates").with(as(qtech)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/recruiter/postings/" + gulfPosting.getId() + "/candidates").with(as(noCompany)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-USR-007 [POS-05] another company's posting edit page is refused")
    void otherCompanysEditPageIsDenied() throws Exception {
        mvc.perform(get("/recruiter/postings/" + gulfPosting.getId() + "/edit").with(as(qtech)))
                .andExpect(status().isForbidden());
    }

    @Tag(KnownDefect.TAG) // issue #34
    @Test
    @DisplayName("TC-USR-007 [USR-05, SEC-05] another company's application is refused (defect #34)")
    void otherCompanysApplicationIsDenied() throws Exception {
        mvc.perform(get("/applications/" + gulfApplication.getId()).with(as(qtech)))
                .andExpect(status().isForbidden());
    }

    @Tag(KnownDefect.TAG) // issue #34
    @Test
    @DisplayName("TC-USR-007 [USR-05, SEC-05] a recruiter without a company cannot read any application (defect #34)")
    void recruiterWithoutCompanyCannotReadApplications() throws Exception {
        mvc.perform(get("/applications/" + gulfApplication.getId()).with(as(noCompany)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-USR-007 [USR-05] control: the coordinator downloads the stored CV")
    void coordinatorDownloadsDocument() throws Exception {
        mvc.perform(get("/documents/" + outsiderCv.getId()).with(user("qa.coord").roles("COORDINATOR")))
                .andExpect(status().isOk());
    }

    @Tag(KnownDefect.TAG) // issue #35
    @Test
    @DisplayName("TC-USR-007 [USR-05, SEC-05] the CV of a student who never applied to the company is refused (defect #35)")
    void documentOfNonApplicantIsDenied() throws Exception {
        mvc.perform(get("/documents/" + outsiderCv.getId()).with(as(qtech)))
                .andExpect(status().isForbidden());
    }

    @Tag(KnownDefect.TAG) // issue #36
    @Test
    @DisplayName("TC-USR-007 [POS-05, USR-05] updating another company's posting is refused and changes nothing (defect #36)")
    void otherCompanysPostingCannotBeChanged() throws Exception {
        mvc.perform(postingUpdate(gulfPosting, "Changed by QTech").with(as(qtech)).with(csrf()))
                .andExpect(status().isForbidden());
        assertEquals("Gulf Bank Risk Intern", postings.findById(gulfPosting.getId()).orElseThrow().getTitle());
    }

    @Test
    @DisplayName("TC-USR-007 [POS-05] control: a recruiter updates their own company's posting")
    void ownPostingCanBeChanged() throws Exception {
        mvc.perform(postingUpdate(qtechPosting, "QTech Own Posting v2").with(as(qtech)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertEquals("QTech Own Posting v2", postings.findById(qtechPosting.getId()).orElseThrow().getTitle());
    }

    @Test
    @DisplayName("TC-USR-007 [USR-05] control: the coordinator reads any application")
    void coordinatorReadsAnyApplication() throws Exception {
        mvc.perform(get("/applications/" + gulfApplication.getId()).with(user("qa.coord").roles("COORDINATOR")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Gulf Bank Risk Intern")));
    }

    private MockHttpServletRequestBuilder postingUpdate(Posting p, String title) {
        return post("/recruiter/postings/" + p.getId())
                .param("title", title)
                .param("description", p.getDescription())
                .param("requiredSkills", String.join(", ", p.getRequiredSkills()))
                .param("niceToHaveSkills", "")
                .param("minGpa", p.getMinGpa().toPlainString())
                .param("minCredits", String.valueOf(p.getMinCredits()))
                .param("seats", String.valueOf(p.getSeats()))
                .param("deadline", p.getDeadline().toString())
                .param("startDate", p.getStartDate().toString())
                .param("endDate", p.getEndDate().toString())
                .param("weeklyHours", String.valueOf(p.getWeeklyHours()))
                .param("monthlyAllowance", p.getMonthlyAllowance().toPlainString());
    }

    private static RequestPostProcessor as(User recruiter) {
        return user(recruiter.getUsername()).roles("RECRUITER");
    }
}
