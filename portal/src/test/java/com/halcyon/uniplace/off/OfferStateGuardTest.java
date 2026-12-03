package com.halcyon.uniplace.off;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Offer;
import com.halcyon.uniplace.domain.OfferStatus;
import com.halcyon.uniplace.service.BusinessRuleException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-OFF-003 (OFF-01, APP-06): an offer can be issued only on an application in INTERVIEW. State-transition testing
 * at service level over the other states of the application state machine; for each, the request is refused, the
 * state is unchanged and no offer exists. Gray-box: the form is hidden on the page, so the service is called as a
 * forged POST would call it.
 */
@DisplayName("TC-OFF-003 [OFF-01, APP-06] offers are issued only from INTERVIEW")
class OfferStateGuardTest extends OfferTestSupport {

    @Test
    @DisplayName("TC-OFF-003 [OFF-01] control: an offer is issued on an INTERVIEW application")
    void offerFromInterviewIsIssued() {
        var a = applicant(ApplicationState.INTERVIEW);
        Offer o = offerService.issue(recruiter, a.application().getId(), form());
        assertEquals(OfferStatus.PENDING, o.getStatus());
        assertEquals(ApplicationState.OFFERED, reload(a.application()).getState());
    }

    @Tag(KnownDefect.TAG) // issue #46
    @ParameterizedTest(name = "from {0}")
    @EnumSource(value = ApplicationState.class, names = {"SUBMITTED", "SHORTLISTED", "REJECTED", "WITHDRAWN"})
    @DisplayName("TC-OFF-003 [OFF-01, APP-06] an offer on an application not in INTERVIEW is refused and changes nothing (defect #46)")
    void offerFromOtherStateIsRefused(ApplicationState state) {
        var a = applicant(state);
        assertThrows(BusinessRuleException.class, () -> offerService.issue(recruiter, a.application().getId(), form()));
        assertEquals(state, reload(a.application()).getState());
        assertTrue(offers.findByApplication(a.application()).isEmpty());
    }
}
