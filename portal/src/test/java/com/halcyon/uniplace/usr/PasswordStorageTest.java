package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.domain.Role;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.service.UserService;
import com.halcyon.uniplace.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-USR-013 (SEC-01): passwords are stored only as salted hashes. White-box: users are created and changed through
 * {@link UserService} and the stored values are read back from the database. A salted hash uses its own salt for
 * every stored password, so two accounts with the same password must not have the same stored value.
 */
@DisplayName("TC-USR-013 [SEC-01] passwords are stored only as salted hashes")
class PasswordStorageTest extends IntegrationTest {

    /** BCrypt modular-crypt format: $2a$, $2b$ or $2y$, a two-digit cost, then 22 salt and 31 hash characters. */
    static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");
    static final String PASSWORD = "Abcdefgh12";

    @Autowired UserService service;
    @Autowired PasswordEncoder encoder;

    @Test
    @DisplayName("TC-USR-013 [SEC-01] a created user's password is stored as a BCrypt hash, never in plain text")
    void createdPasswordIsAHash() {
        User u = service.create("qa.store1", PASSWORD, Role.COORDINATOR, "Store", null, null, null);
        String stored = users.findById(u.getId()).orElseThrow().getPasswordHash();
        assertTrue(BCRYPT.matcher(stored).matches(), "BCrypt format: " + stored);
        assertFalse(stored.contains(PASSWORD), "the plain password is not part of the stored value");
        assertTrue(encoder.matches(PASSWORD, stored), "the hash verifies the password");
    }

    @Test
    @DisplayName("TC-USR-013 [SEC-01] two users with the same password get different stored hashes (own salt)")
    void samePasswordGivesDifferentHashes() {
        User a = service.create("qa.store1", PASSWORD, Role.COORDINATOR, "A", null, null, null);
        User b = service.create("qa.store2", PASSWORD, Role.RECRUITER, "B", null, null, null);
        assertNotEquals(hashOf(a), hashOf(b));
        assertNotEquals(hashOf(a).substring(0, 29), hashOf(b).substring(0, 29), "different salts");
    }

    @Test
    @DisplayName("TC-USR-013 [SEC-01] a changed password gets a new salted hash")
    void changedPasswordGetsANewHash() {
        User u = service.create("qa.store1", PASSWORD, Role.STUDENT, "Store", null, null, null);
        String before = hashOf(u);
        service.changePassword(users.findById(u.getId()).orElseThrow(), PASSWORD, "Zyxwvuts98");
        String after = hashOf(u);
        assertNotEquals(before, after);
        assertTrue(BCRYPT.matcher(after).matches(), "BCrypt format: " + after);
        assertFalse(after.contains("Zyxwvuts98"));
    }

    @Test
    @DisplayName("TC-USR-013 [SEC-01] no column of the users table holds the plain password")
    void noColumnHoldsThePlainPassword() {
        service.create("qa.store1", PASSWORD, Role.COORDINATOR, "Store", "store@test.qa", null, null);
        for (Map<String, Object> row : jdbc.queryForList("SELECT * FROM USERS")) {
            row.forEach((column, value) -> assertFalse(value != null && value.toString().contains(PASSWORD),
                    "column " + column + " holds the plain password"));
        }
    }

    private String hashOf(User u) {
        return users.findById(u.getId()).orElseThrow().getPasswordHash();
    }
}
