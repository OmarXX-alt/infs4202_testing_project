# #33 Vendor test EngineClientTest.engineUnavailableDegradesGracefully asserts that an Engine failure makes the student eligible

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/33
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p2, tests
- Author: ibrahimgit05
- Created: 2026-11-28T14:41:31Z
- Closed: 2026-11-29T16:26:13Z

## Body

**Requirement violated:** REL-01 (defect in the shipped test suite)

**Description:**
The test stubs `/eligibility` with HTTP 503 and asserts `r.eligible()` is true with no reasons. REL-01: the Portal never treats a student as eligible when the Engine did not answer. The test enforces the fail-open defect.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. `cd portal && ./mvnw test -Dtest=EngineClientTest#engineUnavailableDegradesGracefully`
2. Read `portal/src/test/java/com/halcyon/uniplace/engine/EngineClientTest.java:102-109`.

**Expected result:**
The test expects the call to be refused (an exception or a not-eligible result), never `eligible = true`.

**Actual result:**
It asserts `assertTrue(r.eligible()); assertTrue(r.reasons().isEmpty());` and passes.

**Severity:** Minor
**Priority:** P2
**Category:** tests
**Environment:** macOS 26.3.1, Java 22.0.2, `cd portal && ./mvnw test` (Maven wrapper from the repository).
**Evidence:** `EngineClientTest.java:102-109`. Our `Module2EngineIntegrationTest.eligibilityFailsClosed` asserts the requirement and fails.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Review of the vendor tests against the Requirements (test oracle check)


## Comments
### OmarXX-alt, 2026-11-30T10:20:29Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, Maven wrapper from the repository (`portal\mvnw.cmd`, offline), checkout of `omar/TC-OFF-execution` (vendor test files are the same as on `ibrahim/TC-APP-module2`), 30/11/2026.

**Steps actually run**
1. `portal\mvnw.cmd -o -B test -Dtest=EngineClientTest#engineUnavailableDegradesGracefully`
2. Read `portal/src/test/java/com/halcyon/uniplace/engine/EngineClientTest.java:101-109`.

**Observed result**
- `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, then `BUILD SUCCESS`. The run logged `Engine call /eligibility failed: ServiceUnavailable`.
- The test stubs `/api/v1/eligibility` with HTTP 503, then asserts `assertTrue(r.eligible()); assertTrue(r.reasons().isEmpty());` (lines 107-108). This enforces the fail-open behaviour that REL-01 forbids.

**Evidence:** `issue-31-32-33-maven-output.txt`

**Review notes**
- Reproduced.
- Note: this issue is currently **closed as not planned**.
- Severity Minor, P2 and category `tests` look right. Related product defect: #3, which I also reproduced in the running system. Not a duplicate. As for #31, consider citing MAINT-01 as well.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


