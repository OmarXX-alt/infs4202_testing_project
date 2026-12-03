package com.halcyon.uniplace.off;

import com.halcyon.uniplace.domain.Application;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Company;
import com.halcyon.uniplace.domain.CompanyStatus;
import com.halcyon.uniplace.domain.Posting;
import com.halcyon.uniplace.domain.Student;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.engine.EngineClient;
import com.halcyon.uniplace.engine.EngineDtos.AllowanceLine;
import com.halcyon.uniplace.engine.EngineDtos.AllowanceResult;
import com.halcyon.uniplace.repository.OfferRepository;
import com.halcyon.uniplace.service.OfferForm;
import com.halcyon.uniplace.service.OfferService;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Shared fixture for the Portal offer-flow tests (TC-OFF-002 to TC-OFF-012): one approved company with a recruiter,
 * one open posting (QAR 3,000, 40 h, three months) and a factory for students with an application in a given
 * state. The Engine is replaced by a mock that returns a fixed statement unless a test says otherwise.
 */
abstract class OfferTestSupport extends IntegrationTest {

    @Autowired protected OfferService offerService;
    @Autowired protected OfferRepository offers;
    @MockBean protected EngineClient engine;

    protected Company company;
    protected Posting posting;
    protected User recruiter;

    @BeforeEach
    void offerFixture() {
        company = company("QTech", CompanyStatus.APPROVED);
        posting = openPosting(company, "QA Automation Intern", List.of("Java"), 1);
        recruiter = recruiter(company);
        when(engine.allowance(any())).thenReturn(new AllowanceResult(new BigDecimal("9000.00"),
                List.of(new AllowanceLine("Total", new BigDecimal("9000.00")))));
    }

    /** A student with a user account and an application to {@link #posting} in the given state. */
    protected Applicant applicant(ApplicationState state) {
        Student s = student("3.20", List.of("Java"));
        User u = studentUser(s);
        return new Applicant(u, application(s, posting, state, 70));
    }

    protected OfferForm form() {
        OfferForm f = new OfferForm();
        f.setMonthlyAllowance(posting.getMonthlyAllowance());
        f.setStartDate(posting.getStartDate());
        f.setEndDate(posting.getEndDate());
        f.setWeeklyHours(posting.getWeeklyHours());
        return f;
    }

    protected Application reload(Application a) {
        return applications.findById(a.getId()).orElseThrow();
    }

    protected record Applicant(User user, Application application) {
    }
}
