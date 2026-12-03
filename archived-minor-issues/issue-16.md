# #16 Withdraw application and Reject run immediately, without a confirmation

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/16
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p3, ui
- Author: ibrahimgit05
- Created: 2026-11-28T14:40:23Z
- Closed: 2026-11-29T16:25:38Z

## Body

**Requirement violated:** USA-05

**Description:**
USA-05 lists withdraw and reject as irreversible actions that must ask for confirmation. Their forms in `applications/view.html` have no `data-confirm` attribute (unlike Decline offer and Suspend company), so one click runs them.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system with `./start.sh --reset`. All seeded accounts use the password `Uniplace!2026`.
2. Log in as `student.amal`, open the **Health Informatics Intern** application and click **Withdraw application**.
3. Log in as `recruiter.qtech`, open any Submitted application to **Backend Developer Intern** and click **Reject**.

**Expected result:**
A confirmation is asked before each action runs (USA-05).

**Actual result:**
Both actions run at once ("Your application was withdrawn." / state Rejected), with no confirmation.

**Severity:** Minor
**Priority:** P3
**Category:** ui
**Environment:** macOS 26.3.1, Java 22.0.2, Portal from `bin/uniplace-portal.jar` (`./start.sh --reset --jar`), Engine 1.0.0. Steps executed as the equivalent HTTP requests with curl 8.7.1 on 28/11/2026.
**Evidence:** `templates/applications/view.html:85` (withdraw form) and `:127` (reject form) have no `data-confirm`; `:61` (decline) and `coordinator/companies.html:18` (suspend) do.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Requirement checklist review of the application screen


## Comments
### OmarXX-alt, 2026-11-30T10:19:57Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, prebuilt Portal `bin/uniplace-portal.jar`, Engine 1.0.0. Fresh start (equivalent of `.\start.cmd --reset --jar`: `portal\data` deleted, Engine and Portal jars started). Browser: Chromium 156 (Claude desktop built-in browser); some steps sent as HTTP requests with curl 8.16.0. 30/11/2026.

**Steps actually run**
1. Fresh reset. `student.amal` opened the Health Informatics Intern application (`/applications/1`) and clicked **Withdraw application**.
2. `recruiter.qtech` opened Shaikha Al-Ansari's Submitted Backend Developer Intern application (`/applications/64`) and clicked **Reject**.
3. Inspected the forms in the page: `/applications/1/withdraw` and `/applications/64/reject` have no `data-confirm` attribute. In `view.html:61` the Decline form has one, and so does Suspend in `coordinator/companies.html:18`.

**Observed result**
No confirmation was shown. The actions ran at once with "Your application was withdrawn." (state Withdrawn) and "Application rejected." (state Rejected).

**Evidence:** `issue-16-before-withdraw.png`, `issue-16-withdrawn-no-confirm.png`, `issue-16-before-reject.png` and `issue-16-rejected-no-confirm.png`

**Review notes**
- Reproduced as written.
- Note: this issue is currently **closed as not planned**, but the behaviour is still present.
- Severity Minor, P3, category `ui` and USA-05 look right. Not a duplicate.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


