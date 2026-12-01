package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.Role;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.service.BusinessRuleException;
import com.halcyon.uniplace.service.UserService;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-USR-002 (USR-02): a password has at least 10 characters including at least one digit, both when a Coordinator
 * creates a user and when any user changes their password. Boundary values on the length (9, 10, 11) crossed with
 * the digit rule, applied to both entry points of {@link UserService}. Expected results come from USR-02.
 */
@DisplayName("TC-USR-002 [USR-02] password policy on user creation and on password change")
class PasswordPolicyTest extends IntegrationTest {

    static final String CURRENT = "Current123";

    @Autowired UserService service;
    @Autowired PasswordEncoder encoder;

    User user;
    int created;

    @BeforeEach
    void setUp() {
        user = users.save(new User("qa.policy", encoder.encode(CURRENT), Role.STUDENT, "Policy", null));
    }

    // ------------------------------------------------------------------ creation by the Coordinator

    @ParameterizedTest(name = "create refuses \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"Abcdefg12", "123456789", "Abcdefghij", "Abcdefghijk", "          "})
    @DisplayName("TC-USR-002 [USR-02] user creation refuses fewer than 10 characters or no digit")
    void createRefusesWeakPasswords(String password) {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> create(password));
        assertTrue(ex.getMessage().contains("10 characters") && ex.getMessage().contains("digit"),
                "the message names both rules: " + ex.getMessage());
    }

    @ParameterizedTest(name = "create accepts \"{0}\"")
    @ValueSource(strings = {"Abcdefgh12", "1234567890", "Abcdefgh123", "abcdefghi1"})
    @DisplayName("TC-USR-002 [USR-02] user creation accepts 10 or more characters with a digit")
    void createAcceptsValidPasswords(String password) {
        assertDoesNotThrow(() -> create(password));
    }

    // ------------------------------------------------------------------ change by the user

    @ParameterizedTest(name = "change refuses \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"Abcdefg12", "123456789"})
    @DisplayName("TC-USR-002 [USR-02] password change refuses fewer than 10 characters")
    void changeRefusesShortPasswords(String password) {
        assertThrows(BusinessRuleException.class, () -> service.changePassword(user, CURRENT, password));
        assertTrue(encoder.matches(CURRENT, reload().getPasswordHash()), "the stored password is unchanged");
    }

    @Tag(KnownDefect.TAG) // issue #40
    @ParameterizedTest(name = "change refuses \"{0}\"")
    @ValueSource(strings = {"Abcdefghij", "Abcdefghijk", "          "})
    @DisplayName("TC-USR-002 [USR-02] password change refuses a password without a digit (defect #40)")
    void changeRefusesPasswordsWithoutDigit(String password) {
        assertThrows(BusinessRuleException.class, () -> service.changePassword(user, CURRENT, password));
        assertTrue(encoder.matches(CURRENT, reload().getPasswordHash()), "the stored password is unchanged");
    }

    @ParameterizedTest(name = "change accepts \"{0}\"")
    @ValueSource(strings = {"Abcdefgh12", "1234567890", "Abcdefgh123"})
    @DisplayName("TC-USR-002 [USR-02] password change accepts 10 or more characters with a digit")
    void changeAcceptsValidPasswords(String password) {
        assertDoesNotThrow(() -> service.changePassword(user, CURRENT, password));
        assertTrue(encoder.matches(password, reload().getPasswordHash()), "the new password is stored");
    }

    @Test
    @DisplayName("TC-USR-002 [USR-02] password change with a wrong current password changes nothing")
    void changeNeedsTheCurrentPassword() {
        assertThrows(BusinessRuleException.class, () -> service.changePassword(user, "Wrong12345", "Abcdefgh12"));
        assertTrue(encoder.matches(CURRENT, reload().getPasswordHash()));
    }

    private void create(String password) {
        created++;
        service.create("qa.new" + created, password, Role.COORDINATOR, "New user", null, null, null);
    }

    private User reload() {
        return users.findById(user.getId()).orElseThrow();
    }
}
