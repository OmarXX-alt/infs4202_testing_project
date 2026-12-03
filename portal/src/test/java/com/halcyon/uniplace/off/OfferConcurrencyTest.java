package com.halcyon.uniplace.off;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Offer;
import com.halcyon.uniplace.domain.OfferStatus;
import com.halcyon.uniplace.engine.EngineDtos.AllowanceLine;
import com.halcyon.uniplace.engine.EngineDtos.AllowanceResult;
import com.halcyon.uniplace.service.BusinessRuleException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * TC-OFF-008 (OFF-04, PERF-03): when several students accept offers for a one-seat posting at the same moment,
 * exactly one acceptance succeeds and the others are told the seats are taken. White-box concurrency test designed
 * from {@code OfferService.accept}, which checks {@code seatsLeft()} and increments the counter without a lock. To
 * make the race deterministic, the Engine mock holds every acceptance inside its transaction (after the seat check,
 * before the commit) until all have arrived or two seconds have passed.
 */
@DisplayName("TC-OFF-008 [OFF-04, PERF-03] concurrent acceptances never oversell a posting")
class OfferConcurrencyTest extends OfferTestSupport {

    static final int STUDENTS = 4;

    @Test
    @DisplayName("TC-OFF-008 [OFF-04] control: a second acceptance after the first is refused")
    void sequentialSecondAcceptanceIsRefused() {
        var first = applicant(ApplicationState.INTERVIEW);
        var second = applicant(ApplicationState.INTERVIEW);
        Offer o1 = offerService.issue(recruiter, first.application().getId(), form());
        Offer o2 = offerService.issue(recruiter, second.application().getId(), form());
        offerService.accept(first.user(), o1.getId());
        BusinessRuleException ex = org.junit.jupiter.api.Assertions.assertThrows(BusinessRuleException.class,
                () -> offerService.accept(second.user(), o2.getId()));
        assertEquals("All seats of QA Automation Intern are already taken.", ex.getMessage());
    }

    @Tag(KnownDefect.TAG) // issue #44
    @Test
    @DisplayName("TC-OFF-008 [OFF-04, PERF-03] parallel acceptances on a one-seat posting: exactly one succeeds (defect #44)")
    void parallelAcceptancesTakeOneSeat() throws Exception {
        List<Applicant> students = new ArrayList<>();
        List<Offer> issued = new ArrayList<>();
        for (int i = 0; i < STUDENTS; i++) {
            Applicant a = applicant(ApplicationState.INTERVIEW);
            students.add(a);
            issued.add(offerService.issue(recruiter, a.application().getId(), form()));
        }
        CountDownLatch inside = new CountDownLatch(STUDENTS);
        when(engine.allowance(any())).thenAnswer(inv -> {
            inside.countDown();
            inside.await(2, TimeUnit.SECONDS);
            return new AllowanceResult(new BigDecimal("9000.00"), List.of(new AllowanceLine("Total", new BigDecimal("9000.00"))));
        });

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(STUDENTS);
        List<Future<Object>> results = new ArrayList<>();
        for (int i = 0; i < STUDENTS; i++) {
            Applicant a = students.get(i);
            Long offerId = issued.get(i).getId();
            results.add(pool.submit(() -> {
                start.await();
                try {
                    return offerService.accept(a.user(), offerId);
                } catch (RuntimeException ex) {
                    return ex;
                }
            }));
        }
        start.countDown();
        int accepted = 0;
        for (Future<Object> f : results) {
            Object r = f.get(30, TimeUnit.SECONDS);
            if (r instanceof Offer) {
                accepted++;
            } else {
                assertInstanceOf(BusinessRuleException.class, r, "a refusal, not an error: " + r);
            }
        }
        pool.shutdown();

        long acceptedOffers = offers.findAll().stream().filter(o -> o.getStatus() == OfferStatus.ACCEPTED).count();
        long acceptedApplications = applications.findAll().stream()
                .filter(a -> a.getState() == ApplicationState.ACCEPTED).count();
        assertEquals(1, accepted, "acceptances that succeeded");
        assertEquals(1, acceptedOffers, "offers in state Accepted");
        assertEquals(1, acceptedApplications, "applications in state Accepted on a one-seat posting");
    }
}
