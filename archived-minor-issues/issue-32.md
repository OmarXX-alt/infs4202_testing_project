# #32 Vendor test ApplicationServiceTest.withdrawnApplicationsRemainInHistoryCount asserts that WITHDRAWN applications are active

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/32
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p2, tests
- Author: ibrahimgit05
- Created: 2026-11-28T14:41:27Z
- Closed: 2026-11-29T16:26:11Z

## Body

**Requirement violated:** APP-02 (defect in the shipped test suite)

**Description:**
The test creates 4 WITHDRAWN and 1 SUBMITTED application and asserts `countActive` = 5. APP-02 defines active as SUBMITTED, SHORTLISTED, INTERVIEW or OFFERED, so the correct value is 1. The test locks in the counting defect.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. `cd portal && ./mvnw test -Dtest=ApplicationServiceTest#withdrawnApplicationsRemainInHistoryCount`
2. Read `portal/src/test/java/com/halcyon/uniplace/service/ApplicationServiceTest.java:122-129`.

**Expected result:**
The test asserts `assertEquals(1, service.countActive(student))`.

**Actual result:**
It asserts `assertEquals(5, service.countActive(student));` and passes.

**Severity:** Minor
**Priority:** P2
**Category:** tests
**Environment:** macOS 26.3.1, Java 22.0.2, `cd portal && ./mvnw test` (Maven wrapper from the repository).
**Evidence:** `ApplicationServiceTest.java:122-129`. Our `Module2ApplicationRulesTest.onlyActiveStatesCount` asserts the requirement and fails.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Review of the vendor tests against the Requirements (test oracle check)


## Comments
### OmarXX-alt, 2026-11-30T10:20:27Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, Maven wrapper from the repository (`portal\mvnw.cmd`, offline), checkout of `omar/TC-OFF-execution` (vendor test files are the same as on `ibrahim/TC-APP-module2`), 30/11/2026.

**Steps actually run**
1. `portal\mvnw.cmd -o -B test -Dtest=ApplicationServiceTest#withdrawnApplicationsRemainInHistoryCount`
2. Read `ApplicationServiceTest.java:121-129`.

**Observed result**
- `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, then `BUILD SUCCESS`.
- The test creates 4 WITHDRAWN and 1 SUBMITTED application, then asserts `assertEquals(5, service.countActive(student));` (line 128). APP-02 counts only SUBMITTED, SHORTLISTED, INTERVIEW and OFFERED, so the correct value is 1.

**Evidence:** `issue-31-32-33-maven-output.txt`

**Review notes**
- Reproduced.
- Note: this issue is currently **closed as not planned**.
- Severity Minor, P2 and category `tests` look right. Related product defect: #7. Not a duplicate. As for #31, consider citing MAINT-01 as well.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


