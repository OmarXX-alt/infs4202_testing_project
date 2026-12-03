package com.halcyon.uniplace.off;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Offer;
import com.halcyon.uniplace.service.BusinessRuleException;
import com.halcyon.uniplace.service.NotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.SpyBean;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

/**
 * TC-OFF-012 (OFF-01, SEC-03): the same Issue-offer request sent several times at once creates exactly one offer;
 * every other request gets the normal "already issued" refusal, never an internal error. Idempotency test designed
 * from the check-then-insert in {@code OfferService.issue}: the unique index on the application keeps the data
 * right, but the losing requests fail with a database exception that the web layer shows as HTTP 500. The
 * notification spy holds each request after its insert until all have arrived, so the requests overlap.
 */
@DisplayName("TC-OFF-012 [OFF-01, SEC-03] a double-submitted offer is refused cleanly")
class OfferIdempotencyTest extends OfferTestSupport {

    static final int REQUESTS = 4;

    @SpyBean NotificationService notifications;

    @Test
    @DisplayName("TC-OFF-012 [OFF-01] control: a repeated request after the first is refused with the normal message")
    void sequentialRepeatIsRefused() {
        var a = applicant(ApplicationState.INTERVIEW);
        offerService.issue(recruiter, a.application().getId(), form());
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> offerService.issue(recruiter, a.application().getId(), form()));
        assertEquals("An offer was already issued for this application.", ex.getMessage());
    }

    @Tag(KnownDefect.TAG) // issue #68
    @Test
    @DisplayName("TC-OFF-012 [OFF-01, SEC-03] simultaneous identical requests: one offer, every other request refused normally (defect #68)")
    void simultaneousRequestsAreRefusedCleanly() throws Exception {
        var a = applicant(ApplicationState.INTERVIEW);
        CountDownLatch inside = new CountDownLatch(REQUESTS);
        doAnswer(inv -> {
            inside.countDown();
            inside.await(2, TimeUnit.SECONDS);
            return inv.callRealMethod();
        }).when(notifications).notify(any(), anyString(), anyString());

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        List<Future<Object>> results = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    return offerService.issue(recruiter, a.application().getId(), form());
                } catch (RuntimeException ex) {
                    return ex;
                }
            }));
        }
        start.countDown();
        int issued = 0;
        List<String> errors = new ArrayList<>();
        for (Future<Object> f : results) {
            Object r = f.get(30, TimeUnit.SECONDS);
            if (r instanceof Offer) {
                issued++;
            } else if (!(r instanceof BusinessRuleException)) {
                errors.add(r.getClass().getSimpleName());
            }
        }
        pool.shutdown();
        assertEquals(1, offers.findAll().size(), "offers stored for the application");
        assertEquals(1, issued, "requests that issued the offer");
        assertEquals(List.of(), errors, "requests that failed with an internal error instead of the normal refusal");
    }
}
