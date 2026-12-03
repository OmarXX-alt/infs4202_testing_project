# #30 Engine /schedule/validate reports back-to-back interviews as overlapping

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/30
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p2, functional
- Author: ibrahimgit05
- Created: 2026-11-28T14:41:19Z
- Closed: 2026-11-29T16:26:06Z

## Body

**Requirement violated:** INT-03

**Description:**
INT-03: back-to-back interviews (one ends exactly when the next starts) are allowed. The Engine reports a conflict with the recruiter's and the student's adjacent interviews.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system: `./start.sh --reset` (Windows `.\start.cmd --reset`). The Engine answers on `http://127.0.0.1:8081/api/v1`.
2. Send a candidate 11:00 to 12:00 next to a recruiter interview 10:00 to 11:00:
```bash
curl -s -X POST http://127.0.0.1:8081/api/v1/schedule/validate -H 'Content-Type: application/json' \
  -d '{"candidate":{"start":"2026-12-06T11:00:00+03:00","end":"2026-12-06T12:00:00+03:00"},"recruiterSlots":[{"start":"2026-12-06T10:00:00+03:00","end":"2026-12-06T11:00:00+03:00"}],"studentSlots":[]}'
```

**Expected result:**
`{"valid":true,"conflicts":[]}`

**Actual result:**
`{"valid":false,"conflicts":["Overlaps with an interview of the recruiter (10:00-11:00)"]}`. Same for an adjacent student interview.

**Severity:** Minor
**Priority:** P2
**Category:** functional
**Environment:** macOS 26.3.1, Java 22.0.2, Engine 1.0.0 started by `./start.sh --reset`, curl 8.7.1, 28/11/2026.
**Evidence:** Automated: `ScheduleContractTest.backToBackRecruiter`, `backToBackStudent`. Test case TC-INT-004.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Boundary value analysis (touching intervals)


## Comments
### OmarXX-alt, 2026-11-30T10:20:23Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, Engine 1.0.0 (`engine/uniplace-engine.jar`) started together with a fresh Portal (`--reset --jar` equivalent), requests sent with curl 8.16.0 to `http://127.0.0.1:8081/api/v1`, 30/11/2026.

**Steps actually run and observed result** (candidate Sunday 2026-12-06 11:00-12:00, +03:00)
```
recruiter slot 10:00-11:00 (touching) -> HTTP 200 {"valid":false,"conflicts":["Overlaps with an interview of the recruiter (10:00-11:00)"]}
student slot 12:00-13:00 (touching)   -> HTTP 200 {"valid":false,"conflicts":["Overlaps with an interview of the student (12:00-13:00)"]}
recruiter slot 10:00-11:01 (real 1-minute overlap, control) -> HTTP 200 {"valid":false,...}  (correct)
```
The contract says "a slot that starts exactly when another ends does not overlap it".

**Evidence:** `engine-api-transcript.txt` (entries "30 ...")

**Review notes**
- Reproduced for both the recruiter's and the student's adjacent slots.
- Note: this issue is currently **closed as not planned**, but the defect is still present.
- Severity Minor, P2, category `functional` and INT-03 look right. Not a duplicate.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


