package com.halcyon.uniplace.off;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Offer;
import com.halcyon.uniplace.domain.OfferStatus;
import com.halcyon.uniplace.repository.NotificationRepository;
import com.halcyon.uniplace.service.BusinessRuleException;
import com.halcyon.uniplace.service.SettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * TC-OFF-009 (OFF-02, OFF-03, NOT-04): the student has the configured response window from the moment of issue;
 * an answer after it is refused; an unanswered offer expires when the window has passed; one reminder is sent in
 * the last 24 hours. State-transition testing (Pending to Accepted or Expired) with boundary values on time, using
 * a controllable clock instead of waiting for the scheduler. Issue time 29/11/2026 18:32 (Asia/Qatar), as in the
 * manual run.
 */
@DisplayName("TC-OFF-009 [OFF-02, OFF-03, NOT-04] the offer response window, expiry and reminder")
class OfferExpiryTest extends OfferTestSupport {

    static final ZoneId QATAR = ZoneId.of("Asia/Qatar");
    static final Instant ISSUE = LocalDateTime.of(2026, 11, 29, 18, 32).atZone(QATAR).toInstant();

    @TestConfiguration
    static class ClockOverride {
        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock(ISSUE, QATAR);
        }
    }

    @Autowired MutableClock time;
    @Autowired SettingsService settings;
    @Autowired NotificationRepository notifications;

    @BeforeEach
    void resetClock() {
        time.set(ISSUE);
        settings.set(SettingsService.OFFER_RESPONSE_HOURS, "72");
    }

    @Tag(KnownDefect.TAG) // issue #42
    @Test
    @DisplayName("TC-OFF-009 [OFF-02] the answer-by time is the issue time plus 72 hours (defect #42)")
    void respondByIsIssuePlusWindow() {
        var a = applicant(ApplicationState.INTERVIEW);
        Offer o = offerService.issue(recruiter, a.application().getId(), form());
        assertEquals(LocalDateTime.of(2026, 12, 2, 18, 32), o.getRespondBy());
    }

    @Tag(KnownDefect.TAG) // issue #43
    @Test
    @DisplayName("TC-OFF-009 [OFF-02, OFF-03] an acceptance after the answer-by time is refused (defect #43)")
    void acceptanceAfterDeadlineIsRefused() {
        var a = applicant(ApplicationState.INTERVIEW);
        Offer o = offerService.issue(recruiter, a.application().getId(), form());
        time.set(ISSUE.plus(Duration.ofHours(73)));
        assertThrows(BusinessRuleException.class, () -> offerService.accept(a.user(), o.getId()));
        assertEquals(OfferStatus.PENDING, offers.findById(o.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("TC-OFF-009 [OFF-02] control: an unanswered offer expires after the window; the application is Withdrawn")
    void unansweredOfferExpires() {
        var a = applicant(ApplicationState.INTERVIEW);
        Offer o = offerService.issue(recruiter, a.application().getId(), form());
        time.set(ISSUE.plus(Duration.ofHours(73)));
        assertEquals(1, offerService.expireOverdue());
        assertEquals(OfferStatus.EXPIRED, offers.findById(o.getId()).orElseThrow().getStatus());
        assertEquals(ApplicationState.WITHDRAWN, reload(a.application()).getState());
    }

    @Tag(KnownDefect.TAG) // issue #47
    @Test
    @DisplayName("TC-OFF-009 [NOT-04] the reminder is sent once per offer, not at every scheduler run (defect #47)")
    void reminderIsSentOnce() {
        var a = applicant(ApplicationState.INTERVIEW);
        offerService.issue(recruiter, a.application().getId(), form());
        time.set(ISSUE.plus(Duration.ofHours(50)));
        assertEquals(1, offerService.sendReminders(), "first scheduler run");
        time.set(ISSUE.plus(Duration.ofHours(50)).plus(Duration.ofMinutes(10)));
        assertEquals(0, offerService.sendReminders(), "next scheduler run, 10 minutes later");
    }

    @Test
    @DisplayName("TC-OFF-009 [NOT-04] control: no reminder outside the last 24 hours")
    void noReminderEarly() {
        var a = applicant(ApplicationState.INTERVIEW);
        offerService.issue(recruiter, a.application().getId(), form());
        time.set(ISSUE.plus(Duration.ofHours(1)));
        assertEquals(0, offerService.sendReminders());
    }

    /** A clock the test moves by hand. */
    static final class MutableClock extends Clock {
        private volatile Instant now;
        private final ZoneId zone;

        MutableClock(Instant now, ZoneId zone) {
            this.now = now;
            this.zone = zone;
        }

        void set(Instant instant) {
            now = instant;
        }

        @Override public ZoneId getZone() { return zone; }
        @Override public Clock withZone(ZoneId z) { return new MutableClock(now, z); }
        @Override public Instant instant() { return now; }
    }
}
