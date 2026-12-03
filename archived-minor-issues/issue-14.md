# #14 Refused applications show a generic message instead of the rule that refused them

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/14
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p2, ui
- Author: ibrahimgit05
- Created: 2026-11-28T14:40:16Z
- Closed: 2026-11-29T16:25:34Z

## Body

**Requirement violated:** USA-01

**Description:**
For every business-rule refusal (deadline passed, letter length, duplicate application, active-application limit) `ApplicationController.apply` replaces the service message with "Unable to submit your application. Please check the posting and try again." The specific reason is discarded.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system with `./start.sh --reset`. All seeded accounts use the password `Uniplace!2026`.
2. Log in as `student.amal` (4 counted applications, limit 5). Apply with a motivation letter of at least 100 characters to **Supply Chain Intern** (accepted), then to **Field Operations Intern**.

**Expected result:**
The refusal names the rule and the value, e.g. "You already have 5 active applications, the maximum for students in good standing." (USA-01).

**Actual result:**
"Unable to submit your application. Please check the posting and try again." The same text is shown for the deadline, duplicate and letter-length refusals.

**Severity:** Minor
**Priority:** P2
**Category:** ui
**Environment:** macOS 26.3.1, Java 22.0.2, Portal from `bin/uniplace-portal.jar` (`./start.sh --reset --jar`), Engine 1.0.0. Steps executed as the equivalent HTTP requests with curl 8.7.1 on 28/11/2026.
**Evidence:** `ApplicationController.java:71-73` ignores `ex.getMessage()` for `BusinessRuleException`.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Error guessing over the refusal branches of `submit`


## Comments
### OmarXX-alt, 2026-11-30T10:19:53Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, prebuilt Portal `bin/uniplace-portal.jar`, Engine 1.0.0. Fresh start (equivalent of `.\start.cmd --reset --jar`: `portal\data` deleted, Engine and Portal jars started). Browser: Chromium 156 (Claude desktop built-in browser); some steps sent as HTTP requests with curl 8.16.0. 30/11/2026.

**Steps actually run**
1. Fresh reset. `student.amal` (4 counted applications) applied to Supply Chain Intern (accepted), then to **Field Operations Intern**.
2. Also seen during this review: duplicate application (#9), deadline day (#8, direct POST) and active limit (#7) all give the same text.

**Observed result**
"Unable to submit your application. Please check the posting and try again." The text names neither the rule nor the value. `ApplicationController.java:71-73` replaces `ex.getMessage()` with this fixed text.

**Evidence:** `issue-7-14-field-ops-refused.png` and `issue-9-reapply-refused.png`

**Review notes**
- Reproduced as written.
- Note: this issue is currently **closed as not planned**, but the behaviour is still present.
- Severity Minor, P2, category `ui` and USA-01 look right. Not a duplicate. It shares a code branch with #15 but has a different effect.
- The example refusal in the steps happens only because of #7, as the steps note. A refusal that does not depend on another defect, such as the letter-length rule, would make the test case more stable.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


