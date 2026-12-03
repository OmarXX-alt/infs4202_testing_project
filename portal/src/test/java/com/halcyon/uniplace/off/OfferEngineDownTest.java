package com.halcyon.uniplace.off;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.ApplicationState;
import com.halcyon.uniplace.domain.Offer;
import com.halcyon.uniplace.domain.OfferStatus;
import com.halcyon.uniplace.engine.EngineClient;
import com.halcyon.uniplace.engine.EngineDtos.AllowanceLine;
import com.halcyon.uniplace.engine.EngineDtos.AllowanceResult;
import com.halcyon.uniplace.engine.EngineRequestMapper;
import com.halcyon.uniplace.engine.EngineUnavailableException;
import com.halcyon.uniplace.service.SettingsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * TC-OFF-011 (OFF-06, REL-01, OFF-05): accepting an offer while the Engine is down keeps the acceptance and leaves
 * the statement empty; Recalculate while down changes nothing; once the Engine is back, Recalculate fills the
 * statement. Failure injection designed from {@code tryComputeAllowance}. The request sent to the Engine is
 * checked against the allowance contract with WireMock in place of the Engine: it must carry the configured
 * monthly cap.
 */
@WireMockTest
@DisplayName("TC-OFF-011 [OFF-06, REL-01, OFF-05] offers when the Engine is down, and the allowance request")
class OfferEngineDownTest extends OfferTestSupport {

    @Autowired SettingsService settings;
    @Autowired EngineRequestMapper mapper;

    @Test
    @DisplayName("TC-OFF-011 [OFF-06, REL-01] accepting while the Engine is down keeps the acceptance without a statement")
    void acceptanceIsKeptWhenEngineIsDown() {
        when(engine.allowance(any())).thenThrow(new EngineUnavailableException());
        var a = applicant(ApplicationState.INTERVIEW);
        Offer o = offerService.issue(recruiter, a.application().getId(), form());

        offerService.accept(a.user(), o.getId());

        Offer saved = offers.findById(o.getId()).orElseThrow();
        assertEquals(OfferStatus.ACCEPTED, saved.getStatus());
        assertEquals(ApplicationState.ACCEPTED, reload(a.application()).getState());
        assertEquals(1, postings.findById(posting.getId()).orElseThrow().getSeatsTaken());
        assertNull(saved.getAllowanceTotal());
    }

    @Test
    @DisplayName("TC-OFF-011 [OFF-06, REL-01] Recalculate while down changes nothing; after the restart it fills the statement")
    void recalculateAfterRestartFillsStatement() {
        when(engine.allowance(any())).thenThrow(new EngineUnavailableException());
        var a = applicant(ApplicationState.INTERVIEW);
        Offer o = offerService.issue(recruiter, a.application().getId(), form());
        offerService.accept(a.user(), o.getId());

        assertThrows(EngineUnavailableException.class, () -> offerService.recalculate(o.getId()));
        assertNull(offers.findById(o.getId()).orElseThrow().getAllowanceTotal());

        Mockito.reset(engine);
        when(engine.allowance(any())).thenReturn(new AllowanceResult(new BigDecimal("9000.00"),
                List.of(new AllowanceLine("Total", new BigDecimal("9000.00")))));
        offerService.recalculate(o.getId());
        assertEquals(0, new BigDecimal("9000.00").compareTo(offers.findById(o.getId()).orElseThrow().getAllowanceTotal()));
    }

    @Tag(KnownDefect.TAG) // issue #70
    @Test
    @DisplayName("TC-OFF-011 [OFF-05] the allowance request carries the monthly cap configured in Settings (defect #70)")
    void allowanceRequestCarriesConfiguredCap(WireMockRuntimeInfo wm) {
        settings.set(SettingsService.MONTHLY_CAP, "1000");
        var a = applicant(ApplicationState.INTERVIEW);
        Offer o = offerService.issue(recruiter, a.application().getId(), form());
        stubFor(post(urlEqualTo("/api/v1/allowance")).willReturn(aResponse().withHeader("Content-Type", "application/json")
                .withBody("{\"total\": 9000.00, \"lines\": []}")));
        SettingsService pointToWireMock = Mockito.mock(SettingsService.class);
        when(pointToWireMock.engineBaseUrl()).thenReturn("http://127.0.0.1:" + wm.getHttpPort() + "/api/v1");
        EngineClient client = new EngineClient(RestClient.builder(), pointToWireMock);

        client.allowance(mapper.toAllowanceRequest(o, 0));

        verify(postRequestedFor(urlEqualTo("/api/v1/allowance"))
                .withRequestBody(equalToJson("{\"monthlyCap\": 1000}", true, true)));
    }
}
