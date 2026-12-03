# #31 Vendor test ApplicationServiceTest.probationStudentUsesStandardLimit asserts the wrong probation limit (5)

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/31
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p2, tests
- Author: ibrahimgit05
- Created: 2026-11-28T14:41:23Z
- Closed: 2026-11-29T16:26:08Z

## Body

**Requirement violated:** APP-02 (defect in the shipped test suite)

**Description:**
The shipped test asserts that a student with GPA 1.80 (PROBATION) gets limit 5. APP-02 says 2. The test passes only because of the String/enum comparison defect in `activeLimitFor`, so it hides that defect and will fail when it is fixed.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. `cd portal && ./mvnw test -Dtest=ApplicationServiceTest#probationStudentUsesStandardLimit`
2. Read `portal/src/test/java/com/halcyon/uniplace/service/ApplicationServiceTest.java:107-110`.

**Expected result:**
The test asserts `assertEquals(2, service.activeLimitFor(weak))` (APP-02: probation limit 2 from Settings).

**Actual result:**
It asserts `assertEquals(5, service.activeLimitFor(weak));` and passes.

**Severity:** Minor
**Priority:** P2
**Category:** tests
**Environment:** macOS 26.3.1, Java 22.0.2, `cd portal && ./mvnw test` (Maven wrapper from the repository).
**Evidence:** `ApplicationServiceTest.java:107-110`. Our `Module2ApplicationRulesTest.probationLimitIsTwo` asserts the requirement and fails.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Review of the vendor tests against the Requirements (test oracle check)


## Comments
### OmarXX-alt, 2026-11-30T10:20:25Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, Maven wrapper from the repository (`portal\mvnw.cmd`, offline), checkout of `omar/TC-OFF-execution` (vendor test files are the same as on `ibrahim/TC-APP-module2`), 30/11/2026.

**Steps actually run**
1. `portal\mvnw.cmd -o -B test -Dtest=ApplicationServiceTest#probationStudentUsesStandardLimit` (offline; the Maven dependencies were already cached).
2. Read `portal/src/test/java/com/halcyon/uniplace/service/ApplicationServiceTest.java:106-110`.

**Observed result**
- `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, then `BUILD SUCCESS`.
- Line 109 is `assertEquals(5, service.activeLimitFor(weak));` for a student with GPA 1.80 (PROBATION). APP-02 sets the probation limit to 2 (Settings `limits.active.probation=2`). The test passes only because of #6.

**Evidence:** `issue-31-32-33-maven-output.txt`

**Review notes**
- Reproduced.
- Note: this issue is currently **closed as not planned**.
- Severity Minor, P2 and category `tests` look right. Not a duplicate of #6: #6 is the product defect, this is the vendor test that hides it. Linking the two would help.
- Requirement field: section 6 of the strategy maps the vendor-test findings to MAINT-01/MAINT-02 (H-48, H-49). Consider citing MAINT-01 alongside APP-02.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


