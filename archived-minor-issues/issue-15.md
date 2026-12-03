# #15 The motivation letter is lost when a submission is refused for a business rule

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/15
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p3, ui
- Author: ibrahimgit05
- Created: 2026-11-28T14:40:20Z
- Closed: 2026-11-29T16:25:36Z

## Body

**Requirement violated:** USA-06

**Description:**
Only the not-eligible branch puts the letter back on the form (`ra.addFlashAttribute("letter", letter)`). For every other refusal the student's letter (up to 2,000 characters) is discarded.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system with `./start.sh --reset`. All seeded accounts use the password `Uniplace!2026`.
2. Log in as `recruiter.lusail` and **Reject** Amal Al-Kuwari's application to **Health Informatics Intern**.
3. Log in as `student.amal`, open **Health Informatics Intern**, type a motivation letter of at least 100 characters and submit (it is refused).

**Expected result:**
The refusal message is shown and the letter field still contains the text the student typed (USA-06).

**Actual result:**
The letter field is empty. (For comparison, a not-eligible refusal, e.g. `student.yousef` on Customer Experience Intern, keeps the letter.)

**Severity:** Minor
**Priority:** P3
**Category:** ui
**Environment:** macOS 26.3.1, Java 22.0.2, Portal from `bin/uniplace-portal.jar` (`./start.sh --reset --jar`), Engine 1.0.0. Steps executed as the equivalent HTTP requests with curl 8.7.1 on 28/11/2026.
**Evidence:** `ApplicationController.java:71-73` (no `letter` flash attribute in the `BusinessRuleException` branch).
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Requirement-based testing of each refusal branch


## Comments
### OmarXX-alt, 2026-11-30T10:19:55Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, prebuilt Portal `bin/uniplace-portal.jar`, Engine 1.0.0. Fresh start (equivalent of `.\start.cmd --reset --jar`: `portal\data` deleted, Engine and Portal jars started). Browser: Chromium 156 (Claude desktop built-in browser); some steps sent as HTTP requests with curl 8.16.0. 30/11/2026.

**Steps actually run**
1. Fresh reset. `recruiter.lusail` rejected Amal's Health Informatics Intern application.
2. `student.amal` opened Health Informatics Intern, typed a 153-character letter and submitted. The submission was refused.
3. Comparison: in a separate run, a not-eligible refusal (`student.yousef`, Supply Chain Intern) kept the letter ("153 characters").

**Observed result**
After the refusal in step 2 the letter field is empty and the counter reads "0 characters (100 to 2000)". The same happened for the active-limit refusal in #7.

**Evidence:** `issue-9-15-letter-typed.png` (before), `issue-15-letter-empty-after-refusal.png` (after) and `issue-13-yousef-not-eligible-no-reasons.png` (comparison: letter kept)

**Review notes**
- Reproduced as written.
- Note: this issue is currently **closed as not planned**, but the behaviour is still present.
- Severity Minor, P3, category `ui` and USA-06 look right. Not a duplicate.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


