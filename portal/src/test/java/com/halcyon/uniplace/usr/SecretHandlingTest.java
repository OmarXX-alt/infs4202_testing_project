package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.Role;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.repository.AuditRepository;
import com.halcyon.uniplace.service.SettingsService;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-USR-012 (SEC-04), secrets part: the AI API key and the SMTP password never appear in full in a log line, a
 * page or the audit log. Gray-box canary values: each secret is set to a unique string, then the captured log
 * output, the settings page and the audit entries are searched for it. Logging runs at INFO for the Portal, as
 * in the delivered configuration.
 */
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = "logging.level.com.halcyon.uniplace=INFO")
@DisplayName("TC-USR-012 [SEC-04] secrets are never written in full to the log, a page or the audit log")
class SecretHandlingTest extends IntegrationTest {

    static final String AI_KEY = "CANARY-AIKEY-7f3k9q";
    static final String SMTP_PASSWORD = "CANARY-SMTP-q2w8x4";

    @Autowired MockMvc mvc;
    @Autowired SettingsService settings;
    @Autowired AuditRepository audit;

    @BeforeEach
    void setUp() {
        users.save(new User("qa.coord", "{noop}unused", Role.COORDINATOR, "Coordinator", null));
    }

    private void saveCanaries() throws Exception {
        mvc.perform(post("/coordinator/settings").with(coordinator()).with(csrf())
                        .param(SettingsService.AI_API_KEY, AI_KEY)
                        .param(SettingsService.SMTP_PASSWORD, SMTP_PASSWORD))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("TC-USR-012 [SEC-04] control: both secrets are saved")
    void secretsAreSaved() throws Exception {
        saveCanaries();
        assertEquals(AI_KEY, settings.get(SettingsService.AI_API_KEY));
        assertEquals(SMTP_PASSWORD, settings.get(SettingsService.SMTP_PASSWORD));
    }

    @Test
    @DisplayName("TC-USR-012 [SEC-04] control: the audit log shows the secrets masked")
    void auditLogMasksSecrets() throws Exception {
        saveCanaries();
        String all = audit.findAll().toString() + audit.findAll().stream()
                .map(a -> a.getOldValue() + " " + a.getNewValue()).reduce("", String::concat);
        assertFalse(all.contains(AI_KEY) || all.contains(SMTP_PASSWORD), "audit entries contain a secret in full");
    }

    @Tag(KnownDefect.TAG) // issue #39
    @Test
    @DisplayName("TC-USR-012 [SEC-04] saving a secret does not write it to the log (defect #39)")
    void secretsAreNotLogged(CapturedOutput output) throws Exception {
        saveCanaries();
        assertFalse(output.getAll().contains(AI_KEY), "the AI API key is in the log");
        assertFalse(output.getAll().contains(SMTP_PASSWORD), "the SMTP password is in the log");
    }

    @Tag(KnownDefect.TAG) // issue #39
    @Test
    @DisplayName("TC-USR-012 [SEC-04] the settings page does not return the saved secrets (defect #39)")
    void settingsPageDoesNotReturnSecrets() throws Exception {
        saveCanaries();
        mvc.perform(get("/coordinator/settings").with(coordinator()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(AI_KEY))))
                .andExpect(content().string(not(containsString(SMTP_PASSWORD))));
    }

    private static RequestPostProcessor coordinator() {
        return user("qa.coord").roles("COORDINATOR");
    }
}
