package com.halcyon.uniplace.usr;

import com.halcyon.uniplace.KnownDefect;
import com.halcyon.uniplace.domain.User;
import com.halcyon.uniplace.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-USR-013 (SEC-01) for the demonstration data: the Portal starts with seeding enabled (the delivered default,
 * {@code uniplace.seed.enabled=true}) and every seeded account must have its own salted hash. Runs in its own
 * context because the shared {@code IntegrationTest} base class empties the database before each test. The seeder
 * tolerates a missing Engine, so nothing needs to be running.
 */
@SpringBootTest(properties = "uniplace.seed.enabled=true")
@DisplayName("TC-USR-013 [SEC-01] seeded accounts are stored with their own salted hash")
class SeededPasswordStorageTest {

    @Autowired UserRepository users;

    @Test
    @DisplayName("TC-USR-013 [SEC-01] the demonstration data creates accounts")
    void seedingCreatesAccounts() {
        assertTrue(users.count() >= 10, "seeded accounts: " + users.count());
    }

    @Tag(KnownDefect.TAG) // defect under verification, D13 (not yet filed)
    @Test
    @DisplayName("TC-USR-013 [SEC-01] no two seeded accounts share a stored hash (defect under verification, D13)")
    void seededAccountsHaveDistinctHashes() {
        List<User> all = users.findAll();
        Map<String, Long> perHash = all.stream()
                .collect(Collectors.groupingBy(User::getPasswordHash, Collectors.counting()));
        long shared = perHash.values().stream().filter(n -> n > 1).mapToLong(Long::longValue).sum();
        assertEquals(0, shared, shared + " of " + all.size() + " seeded accounts share a stored hash with another");
    }
}
