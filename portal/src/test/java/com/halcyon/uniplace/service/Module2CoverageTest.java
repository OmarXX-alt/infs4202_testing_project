package com.halcyon.uniplace.service;

import com.halcyon.uniplace.domain.Application;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Company;
import com.halcyon.uniplace.domain.CompanyStatus;
import com.halcyon.uniplace.domain.Interview;
import com.halcyon.uniplace.domain.Posting;
import com.halcyon.uniplace.domain.Student;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.engine.EngineClient;
import com.halcyon.uniplace.engine.EngineDtos.EligibilityResult;
import com.halcyon.uniplace.engine.EngineDtos.MatchResult;
import com.halcyon.uniplace.engine.EngineDtos.SlotRequest;
import com.halcyon.uniplace.engine.EngineDtos.SlotResult;
import com.halcyon.uniplace.repository.InterviewRepository;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import com.halcyon.uniplace.KnownDefect;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Module 2 requirements added after the PR #1 review: APP-05, APP-10, POS-02, INT-04 and INT-05 (Portal side).
 * White-box: each test targets a branch read in ApplicationService, PostingService or InterviewService; expected
 * results come from the Requirements. The Engine is mocked.
 */
@DisplayName("Module 2: duplicate submission, lists, posting dates, interviews (Portal, white-box)")
class Module2CoverageTest extends IntegrationTest {

    static final String LETTER = "I am applying because this internship matches my studies in information systems "
            + "and my experience with databases in two course projects.";

    @Autowired ApplicationService service;
    @Autowired PostingService postingService;
    @Autowired InterviewService interviewService;
    @Autowired InterviewRepository interviews;
    @MockBean EngineClient engine;

    Company company;
    Posting posting;
    Student student;
    User studentUser;
    User recruiter;

    @BeforeEach
    void setUp() {
        company = company("QTech", CompanyStatus.APPROVED);
        posting = openPosting(company, "Backend Intern", List.of("Java", "SQL"), 2);
        student = student("3.20", List.of("Java", "SQL"));
        studentUser = studentUser(student);
        recruiter = recruiter(company);
        validDocuments(student);
        when(engine.checkEligibility(any())).thenReturn(EligibilityResult.ok());
        when(engine.match(any())).thenReturn(new MatchResult(70, List.of("Java", "SQL"), List.of(), List.of()));
        when(engine.validateSlot(any())).thenReturn(new SlotResult(true, List.of()));
    }

    // ------------------------------------------------------------------ APP-05 one application per submission

    @Test
    @DisplayName("TC-APP-039 [APP-05] submitting the same form again (refresh, retry) creates no second application")
    void resubmissionIsRefused() {
        service.submit(studentUser, posting.getId(), LETTER);

        assertThrows(BusinessRuleException.class, () -> service.submit(studentUser, posting.getId(), LETTER));
        assertEquals(1, applications.count());
    }

    @Tag(KnownDefect.TAG) // issue #53
    @Test
    @DisplayName("TC-APP-040 [APP-05] two submissions at the same time (double click) create exactly one application (defect #53)")
    void concurrentDoubleSubmitCreatesOne() throws Exception {
        // The Engine call sits between the duplicate check and the insert; slowing it widens the window a double
        // click falls into in production (the eligibility call takes tens of milliseconds over HTTP).
        when(engine.checkEligibility(any())).thenAnswer(inv -> {
            Thread.sleep(300);
            return EligibilityResult.ok();
        });
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = pool.submit(() -> {
                go.await();
                return service.submit(studentUser, posting.getId(), LETTER);
            });
            Future<?> second = pool.submit(() -> {
                go.await();
                return service.submit(studentUser, posting.getId(), LETTER);
            });
            go.countDown();
            for (Future<?> f : List.of(first, second)) {
                try {
                    f.get(10, TimeUnit.SECONDS);
                } catch (java.util.concurrent.ExecutionException expectedForOneOfThem) {
                    // one of the two may be refused; that is the expected outcome
                }
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, applications.count(), "applications stored for one student and one posting");
    }

    // ------------------------------------------------------------------ APP-10 lists: 20 per page, scoped by role

    @Test
    @DisplayName("TC-APP-041 [APP-10] lists are paginated at 20 and scoped by role, with filters by state, posting and company")
    void listsArePaginatedAndScoped() {
        Company other = company("Gulf Bank", CompanyStatus.APPROVED);
        Posting otherPosting = openPosting(other, "Finance Intern", List.of("Excel"), 2);
        for (int i = 0; i < 21; i++) {
            Posting p = openPosting(company, "Posting " + i, List.of("Java"), 1);
            application(student, p, i % 2 == 0 ? ApplicationState.SUBMITTED : ApplicationState.SHORTLISTED, 60);
        }
        Student someoneElse = student("3.00", List.of("Excel"));
        application(someoneElse, otherPosting, ApplicationState.SUBMITTED, 50);

        Page<Application> first = service.forStudent(student, 0);
        Page<Application> second = service.forStudent(student, 1);
        Page<Application> recruiterView = service.forRecruiter(recruiter, null, null, 0);
        Page<Application> coordinatorAll = service.pageForCoordinator(null, null, null, 1);
        Page<Application> byCompany = service.pageForCoordinator(null, null, other.getId(), 0);
        Page<Application> byState = service.pageForCoordinator(ApplicationState.SHORTLISTED, null, null, 0);
        Page<Application> byPosting = service.pageForCoordinator(null, otherPosting.getId(), null, 0);

        assertAll(
                () -> assertEquals(20, first.getNumberOfElements(), "student page 1"),
                () -> assertEquals(1, second.getNumberOfElements(), "student page 2"),
                () -> assertEquals(21, first.getTotalElements(), "student sees only own applications"),
                () -> assertEquals(21, recruiterView.getTotalElements(), "recruiter sees only own company"),
                () -> assertEquals(20, recruiterView.getNumberOfElements(), "recruiter page size"),
                () -> assertEquals(22, coordinatorAll.getTotalElements(), "coordinator sees all"),
                () -> assertEquals(2, coordinatorAll.getNumberOfElements(), "coordinator page 2"),
                () -> assertEquals(1, byCompany.getTotalElements(), "filter by company"),
                () -> assertEquals(10, byState.getTotalElements(), "filter by state"),
                () -> assertEquals(1, byPosting.getTotalElements(), "filter by posting"));
    }

    // ------------------------------------------------------------------ POS-02 posting dates and duration

    private PostingForm form(LocalDate deadline, LocalDate start, LocalDate end) {
        PostingForm f = postingService.newForm();
        f.setTitle("Data Intern");
        f.setDescription("Work with the data team.");
        f.setRequiredSkills("SQL");
        f.setDeadline(deadline);
        f.setStartDate(start);
        f.setEndDate(end);
        return f;
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            // case | deadline offset (days from today) | start offset | end = start + weeks | + months | + days | accepted
            "deadline yesterday                     | -1 | 30 | 0 | 3 | 0  | false",
            "deadline today                         |  0 | 30 | 0 | 3 | 0  | true",
            "start on the deadline                  | 10 | 10 | 0 | 3 | 0  | false",
            "start the day after the deadline       | 10 | 11 | 0 | 3 | 0  | true",
            "4 weeks less one day                   | 10 | 30 | 4 | 0 | -1 | false",
            "exactly 4 weeks                        | 10 | 30 | 4 | 0 | 0  | true",
            "exactly 6 months                       | 10 | 30 | 0 | 6 | 0  | true",
            "6 months and one day                   | 10 | 30 | 0 | 6 | 1  | false"
    })
    @DisplayName("TC-APP-042 [POS-02] deadline today or later, start after the deadline, duration 4 weeks to 6 months (BVA)")
    void postingDates(String name, int deadline, int start, int weeks, int months, int days, boolean accepted) {
        LocalDate s = today().plusDays(start);
        PostingForm f = form(today().plusDays(deadline), s, s.plusWeeks(weeks).plusMonths(months).plusDays(days));
        if (accepted) {
            assertDoesNotThrow(() -> postingService.create(recruiter, f));
        } else {
            assertThrows(BusinessRuleException.class, () -> postingService.create(recruiter, f));
        }
    }

    // ------------------------------------------------------------------ INT-04 cancel, one reschedule

    private Interview schedule(Application a, int daysAhead) {
        return interviewService.schedule(recruiter, a.getId(), today().plusDays(daysAhead), LocalTime.of(10, 0),
                LocalTime.of(11, 0), "Room 4");
    }

    @Test
    @DisplayName("TC-INT-007 [INT-04] a cancelled interview returns the application to SHORTLISTED")
    void cancelReturnsToShortlisted() {
        Application a = application(student, posting, ApplicationState.SHORTLISTED, 70);
        Interview i = schedule(a, 5);

        interviewService.cancel(recruiter, i.getId());

        assertEquals(ApplicationState.SHORTLISTED, applications.findById(a.getId()).orElseThrow().getState());
    }

    @Test
    @DisplayName("TC-INT-008 [INT-04] a student may request one reschedule; a second request is refused")
    void oneRescheduleOnly() {
        Application a = application(student, posting, ApplicationState.SHORTLISTED, 70);
        schedule(a, 5);

        assertDoesNotThrow(() -> interviewService.requestReschedule(studentUser, a.getId(), "Exam that day"));
        assertThrows(BusinessRuleException.class,
                () -> interviewService.requestReschedule(studentUser, a.getId(), "Again"));
    }

    @Tag(KnownDefect.TAG) // documented in docs/test-cases.md, not reported (Minor)
    @Test
    @DisplayName("TC-INT-009 [INT-04] a recruiter's own cancellation does not use up the student's one reschedule (documented, not reported)")
    void recruiterCancellationDoesNotUseTheStudentsReschedule() {
        Application a = application(student, posting, ApplicationState.SHORTLISTED, 70);
        Interview first = schedule(a, 5);
        interviewService.cancel(recruiter, first.getId());   // the recruiter cancels on their own initiative
        schedule(a, 8);                                       // and invites the student again

        assertDoesNotThrow(() -> interviewService.requestReschedule(studentUser, a.getId(), "Exam that day"),
                "the student has not requested a reschedule yet");
    }

    // ------------------------------------------------------------------ INT-05 slot validation inputs

    @Test
    @DisplayName("TC-INT-010 [INT-05] the slot check sends the recruiter's and the student's active interviews to the Engine")
    void slotCheckSendsExistingInterviews() {
        Posting second = openPosting(company, "Data Intern", List.of("SQL"), 1);
        Company other = company("Gulf Bank", CompanyStatus.APPROVED);
        Posting elsewhere = openPosting(other, "Finance Intern", List.of("Excel"), 1);
        User otherRecruiter = recruiter(other);

        Student peer = student("3.00", List.of("Java"));
        Application peerApp = application(peer, second, ApplicationState.SHORTLISTED, 70);
        schedule(peerApp, 3);                                             // recruiter's interview with someone else
        Application atOtherCompany = application(student, elsewhere, ApplicationState.SHORTLISTED, 70);
        interviewService.schedule(otherRecruiter, atOtherCompany.getId(), today().plusDays(4), LocalTime.of(9, 0),
                LocalTime.of(10, 0), "Tower 2");                          // student's interview at another company
        Application cancelledApp = application(peer, posting, ApplicationState.SHORTLISTED, 70);
        Interview cancelled = schedule(cancelledApp, 6);
        interviewService.cancel(recruiter, cancelled.getId());           // cancelled: must not be sent

        Application a = application(student, posting, ApplicationState.SHORTLISTED, 70);
        ArgumentCaptor<SlotRequest> sent = ArgumentCaptor.forClass(SlotRequest.class);
        schedule(a, 7);
        verify(engine, org.mockito.Mockito.atLeastOnce()).validateSlot(sent.capture());
        SlotRequest last = sent.getValue();

        assertAll(
                () -> assertEquals(1, last.recruiterSlots.size(), "recruiter's active interviews"),
                () -> assertEquals(1, last.studentSlots.size(), "student's active interviews"),
                () -> assertTrue(last.candidate != null, "candidate slot"));
    }

    @Tag(KnownDefect.TAG) // issue #52
    @Test
    @DisplayName("TC-INT-011 [INT-02, INT-05] slot times are sent with the campus offset (+03:00), so working hours are checked in Doha time (defect #52)")
    void slotTimesCarryTheCampusOffset() throws Exception {
        Application a = application(student, posting, ApplicationState.SHORTLISTED, 70);
        ArgumentCaptor<SlotRequest> sent = ArgumentCaptor.forClass(SlotRequest.class);
        schedule(a, 7);
        verify(engine).validateSlot(sent.capture());

        // engine/openapi.yaml: "a date-time without an offset is interpreted as UTC"
        // serialised the way EngineClient does it (Jackson2ObjectMapperBuilder, dates as ISO-8601 text)
        String json = org.springframework.http.converter.json.Jackson2ObjectMapperBuilder.json()
                .featuresToDisable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build().writeValueAsString(sent.getValue().candidate);
        assertTrue(json.contains("T10:00:00+03:00"), "candidate slot sent as " + json);
    }
}
