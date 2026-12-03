# #10 A match score equal to the shortlist threshold is treated as below it and needs a justification

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/10
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p3, functional
- Author: ibrahimgit05
- Created: 2026-11-28T14:40:00Z
- Closed: 2026-11-29T16:25:29Z

## Body

**Requirement violated:** APP-07

**Description:**
`ApplicationService.shortlist` sets `override = score <= threshold`. APP-07: recruiters shortlist applications whose score is **at least** the threshold; only scores below it need a justification.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system with `./start.sh --reset`. All seeded accounts use the password `Uniplace!2026`.
2. Log in as `coordinator`, Settings: change **Shortlist threshold** to **62** and save.
3. Stop the Portal and start it again without `--reset` (`./start.sh`): needed because threshold changes are only read once (separate configuration defect).
4. Log in as `recruiter.qtech`. Applications for **Backend Developer Intern**: open **Ibrahim Al-Mannai**'s application (match score **62**, Submitted).
5. Leave Justification empty and click Shortlist.

**Expected result:**
The application is shortlisted without a justification, because 62 is at least the threshold 62.

**Actual result:**
Refused: "The match score 62 is below the shortlist threshold 62. Give a justification to shortlist it anyway."

**Severity:** Minor
**Priority:** P3
**Category:** functional
**Environment:** macOS 26.3.1, Java 22.0.2, Portal from `bin/uniplace-portal.jar` (`./start.sh --reset --jar`), Engine 1.0.0. Steps executed as the equivalent HTTP requests with curl 8.7.1 on 28/11/2026.
**Evidence:** `ApplicationService.java:189` `boolean override = a.getMatchScore() <= threshold;`. Automated: `Module2ApplicationRulesTest.scoreEqualToThresholdNeedsNoJustification`, `thresholdNeighbours`. Test case TC-APP-024.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Boundary value analysis (threshold − 1, threshold, threshold + 1)


## Comments
### OmarXX-alt, 2026-11-30T10:19:46Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, prebuilt Portal `bin/uniplace-portal.jar`, Engine 1.0.0. Fresh start (equivalent of `.\start.cmd --reset --jar`: `portal\data` deleted, Engine and Portal jars started). Browser: Chromium 156 (Claude desktop built-in browser); some steps sent as HTTP requests with curl 8.16.0. 30/11/2026.

**Steps actually run**
1. Fresh reset. `coordinator`: `shortlist.threshold=62`. Result: "Settings saved."
2. Restarted the Portal without deleting `portal\data`.
3. `recruiter.qtech` opened Ibrahim Al-Mannai's Backend Developer Intern application (`/applications/103`, match score **62**, Submitted). The form label read "Justification (required when the score is below 62)".
4. Left Justification empty and clicked Shortlist.

**Observed result**
"The match score 62 is below the shortlist threshold 62. Give a justification to shortlist it anyway." The application stayed Submitted.

**Evidence:** `issue-10-score-equals-threshold-refused.png` and `issue-10-transcript.txt`

**Review notes**
- Reproduced exactly as written. The message contradicts itself, which helps a reader see the defect.
- Note: this issue is currently **closed as not planned**, but the defect is still present.
- Severity Minor and P3 are reasonable for a boundary case with a workaround (type a justification). Category `functional` and APP-07 are right. Not a duplicate. Step 3 depends on #17 (restart); that is stated clearly.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


