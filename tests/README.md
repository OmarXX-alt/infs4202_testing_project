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

## Planned Portal tests: Users and Access Control (`TC-USR`)

These classes are designed but not yet written. They will live in `portal/src/test/java/com/halcyon/uniplace/`, next to the vendor tests, and use JUnit 5, MockMvc and Spring Security Test. Each class names its test case in its documentation. When a class is added, its status changes to Available here.

Run one class from `portal/` with `./mvnw test -Dtest=<ClassName>` (Windows: `.\mvnw.cmd test -Dtest=<ClassName>`). The whole Portal suite runs with `./mvnw test`.

| Class | Test case | Requirement | Level | Status |
| --- | --- | --- | --- | --- |
| `LoginIT` | TC-USR-001 | USR-01 | Integration | Planned |
| `UserServiceTest` | TC-USR-002 | USR-02 | Unit | Planned |
| `LockoutIT` | TC-USR-003 | USR-03 | Integration | Planned |
| `LoginAttemptServiceTest` | TC-USR-004 | USR-03 | Unit | Planned |
| `SessionSecurityTest` | TC-USR-005 | USR-04 | Web slice | Planned |
| `StudentIsolationTest` | TC-USR-006 | USR-05, SEC-05 | Web slice | Planned |
| `RecruiterIsolationTest` | TC-USR-007 | USR-05, SEC-05, POS-05 | Web slice | Planned |
| `RoleRouteMatrixTest` | TC-USR-008 | USR-05, SEC-05 | Web slice | Planned |
| `CsrfMatrixTest` | TC-USR-009 | SEC-02 | Web slice | Planned |
| `OutputEscapingTest` | TC-USR-010 | SEC-07 | Web slice | Planned |
| `DocumentUploadValidationTest` | TC-USR-011 | STU-04, SEC-06 | Unit and web slice | Planned |
| `ErrorPageDisclosureTest`, `SecretMaskingTest` | TC-USR-012 | SEC-03, SEC-04 | Web slice | Planned |
| `PasswordStorageTest` | TC-USR-013 | SEC-01 | Integration | Planned |
| `CoordinatorVisibilityTest`, `DeniedPageUniformityTest` | TC-USR-014 | USR-05, SEC-05 | Web slice | Planned |
| `RoleIntegrityTest` | TC-USR-015 | USR-01 | Web slice | Planned |
