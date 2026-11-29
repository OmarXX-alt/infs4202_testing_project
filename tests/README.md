# Automated tests

Say here how to run each suite, from a fresh clone, one command per suite. The Portal's unit and integration
tests live in `portal/src/test` and run with `cd portal` and `./mvnw test` (Windows: `.\mvnw.cmd test`). Suggested
folders for the other suites:

| Folder | Suite |
| --- | --- |
| `tests/api/` | Engine API tests (black-box) |
| `tests/e2e/` | End-to-end tests (for example Playwright) |
| `tests/performance/` | Performance scripts and results (JMeter `.jmx` or k6) |
| `tests/ai-eval/` | AI Assistant evaluation scripts and raw outputs |

Every test names the requirement and the designed test case it implements.

## Portal tests: Users and Access Control (`TC-USR`)

Team tests for Module 1 live in `portal/src/test/java/com/halcyon/uniplace/usr/` and use JUnit 5, MockMvc and Spring Security Test. Each test names its test case and requirement in its `@DisplayName`; the cases are in `docs/test-cases.md`. Expected results come from the Requirements, never from the current behaviour.

**Known-defect tag.** A test that fails because of a reported defect carries `@Tag(KnownDefect.TAG)` (`known-defect`) and names its issue in the `@DisplayName`, for example "(defect #34)"; a defect not yet filed is named "(defect under verification, Dn)". `portal/pom.xml` excludes this tag by default, so `./mvnw test` and the CI Tests workflow stay green and fail only on unexpected breakage. When a defect is fixed its test passes; then remove the tag.

Prerequisites: JDK 17 or later. Nothing needs to be running: the Engine is not used, and `ErrorPageDisclosureTest` starts the Portal on a random local port by itself.

| Purpose | Command (from `portal/`, macOS / Linux) |
| --- | --- |
| Module 1 tests that must pass | `./mvnw test -Dtest='com/halcyon/uniplace/usr/*'` |
| Module 1 known-defect tests (each failure proves a defect) | `./mvnw test -Dtest='com/halcyon/uniplace/usr/*' -Dgroups=known-defect -DexcludedGroups=none -Dmaven.test.failure.ignore=true` |
| One class | `./mvnw test -Dtest=CsrfMatrixTest` |
| Whole Portal suite, as in CI | `./mvnw test -Dmaven.test.failure.ignore=true` |

Windows: use `.\mvnw.cmd` and quote every property, for example `.\mvnw.cmd test "-Dtest=com/halcyon/uniplace/usr/*" "-Dgroups=known-defect" "-DexcludedGroups=none"`. Results: `portal/target/surefire-reports/`.

| Class | Test case | Requirement | Level / view | Tests (pass + known-defect) | Defects proven | Status |
| --- | --- | --- | --- | --- | --- | --- |
| `PasswordPolicyTest` | TC-USR-002 | USR-02 | Service / white-box | 19 + 3 | #40 | Available |
| `StudentIsolationTest` | TC-USR-006 | USR-05, SEC-05 | Integration, MockMvc / gray-box | 4 + 2 | #34, D12 (under verification) | Available |
| `CsrfMatrixTest` | TC-USR-009 | SEC-02 | Integration, MockMvc / gray-box | 30 + 2 | D4 (under verification) | Available |
| `ErrorPageDisclosureTest` | TC-USR-012 | SEC-03 | Integration, embedded server with the delivered configuration / gray-box | 1 + 5 | #38 | Available |
| `PasswordStorageTest` | TC-USR-013 | SEC-01 | Integration, service and repository / white-box | 4 + 0 | | Available |
| `SeededPasswordStorageTest` | TC-USR-013 | SEC-01 | Integration, seeded context / white-box | 1 + 1 | D13 (under verification) | Available |
| `LoginIT` | TC-USR-001 | USR-01 | Integration | | | Planned |
| `LockoutIT` | TC-USR-003 | USR-03 | Integration | | | Planned |
| `LoginAttemptServiceTest` | TC-USR-004 | USR-03 | Unit | | | Planned |
| `SessionSecurityTest` | TC-USR-005 | USR-04 | Integration, MockMvc | | | Planned |
| `RecruiterIsolationTest` | TC-USR-007 | USR-05, SEC-05, POS-05 | Integration, MockMvc | | | Planned |
| `RoleRouteMatrixTest` | TC-USR-008 | USR-05, SEC-05 | Integration, MockMvc | | | Planned |
| `OutputEscapingTest` | TC-USR-010 | SEC-07 | Integration, MockMvc | | | Planned |
| `DocumentUploadValidationTest` | TC-USR-011 | STU-04, SEC-06 | Service and embedded server | | | Planned |
| `SecretHandlingTest` | TC-USR-012 | SEC-04 | Integration, MockMvc | | | Planned |
| `CoordinatorVisibilityTest`, `DeniedPageUniformityTest` | TC-USR-014 | USR-05, SEC-05 | Integration, MockMvc | | | Planned |
| `RoleIntegrityTest` | TC-USR-015 | USR-01 | Integration, MockMvc | | | Planned |

Planned class names follow the usual Surefire includes (`*Test`); classes listed as `*IT` are renamed to `*Test` when written, because Surefire does not run `*IT` classes by default.
