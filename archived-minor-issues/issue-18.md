# #18 Changing the Engine base URL in Settings has no effect until the Portal is restarted

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/18
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p3, configuration
- Author: ibrahimgit05
- Created: 2026-11-28T14:40:31Z
- Closed: 2026-11-29T16:25:42Z

## Body

**Requirement violated:** ADM-01

**Description:**
`EngineClient` reads `settings.engineBaseUrl()` once in its constructor and keeps it in a final field. A new Engine base URL saved by the Coordinator is ignored until restart.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system with `./start.sh --reset`. All seeded accounts use the password `Uniplace!2026`.
2. Log in as `coordinator`, Settings: change **Engine base URL** to `http://127.0.0.1:9/api/v1` (nothing listens there) and save.
3. Log in as `student.yousef` (no CV) and apply with a motivation letter of at least 100 characters to **Supply Chain Intern**.

**Expected result:**
The Portal uses the new URL at once: the Engine cannot be reached and the operation is refused (ADM-01, REL-01).

**Actual result:**
The Portal still calls `http://127.0.0.1:8081`: the Engine answers and the application is refused as not eligible, as before the change. The new URL is used only after a restart.

**Severity:** Minor
**Priority:** P3
**Category:** configuration
**Environment:** macOS 26.3.1, Java 22.0.2, Portal from `bin/uniplace-portal.jar` (`./start.sh --reset --jar`), Engine 1.0.0. Steps executed as the equivalent HTTP requests with curl 8.7.1 on 28/11/2026.
**Evidence:** `EngineClient.java:48-50` `this.baseUrl = settings.engineBaseUrl();` in the constructor.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Configuration testing: change a setting and re-run the dependent operation


## Comments
### OmarXX-alt, 2026-11-30T10:20:01Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, prebuilt Portal `bin/uniplace-portal.jar`, Engine 1.0.0. Fresh start (equivalent of `.\start.cmd --reset --jar`: `portal\data` deleted, Engine and Portal jars started). Portal steps sent as HTTP requests with curl 8.16.0, 30/11/2026.

**Steps actually run**
1. Fresh reset. `coordinator`: `engine.baseUrl=http://127.0.0.1:9/api/v1`. Result: "Settings saved.". The log line is `Setting engine.baseUrl changed from 'http://127.0.0.1:8081/api/v1' to 'http://127.0.0.1:9/api/v1' by coordinator`.
2. `student.yousef` (no CV) applied to Supply Chain Intern.
3. Restarted the Portal without `--reset` (the Engine was still running on 8081) and submitted again.

**Observed result**
- Step 2: "You are not eligible for this posting". The Engine on 8081 answered, so the old URL is still in use.
- Step 3: the Portal now uses the new URL. The log shows `Engine call /eligibility failed: ResourceAccessException`, and the application was **accepted** (Submitted, match score 0). That is the fail-open from #3.

**Evidence:** `issue-18-transcript.txt`

**Review notes**
- Reproduced as written.
- Note: this issue is currently **closed as not planned**, but the defect is still present.
- Severity Minor, P3, category `configuration` and ADM-01 look right. Not a duplicate.
- The Expected result says "the operation is refused (REL-01)". With #3 still open, a working fix for this issue would make the Portal *accept* the application. A tester re-running this after a fix may read that as a failure. Suggest that the expected result depend only on whether the new URL is used, for example by checking the log or the Engine call, not on REL-01.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


