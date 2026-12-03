# #29 Engine /schedule/validate accepts interviews that end after 18:00

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/29
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p2, functional
- Author: ibrahimgit05
- Created: 2026-11-28T14:41:15Z
- Closed: 2026-11-29T16:26:04Z

## Body

**Requirement violated:** INT-02

**Description:**
INT-02: an interview must end by 18:00. The Engine accepts 17:30 to 18:30 (and ends at 18:01 or 18:59).

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system: `./start.sh --reset` (Windows `.\start.cmd --reset`). The Engine answers on `http://127.0.0.1:8081/api/v1`.
2. Send (Sunday 17:30 to 18:30, Doha time):
```bash
curl -s -X POST http://127.0.0.1:8081/api/v1/schedule/validate -H 'Content-Type: application/json' \
  -d '{"candidate":{"start":"2026-12-06T17:30:00+03:00","end":"2026-12-06T18:30:00+03:00"},"recruiterSlots":[],"studentSlots":[]}'
```

**Expected result:**
`"valid":false` with a conflict about the 18:00 end.

**Actual result:**
`{"valid":true,"conflicts":[]}`

**Severity:** Minor
**Priority:** P2
**Category:** functional
**Environment:** macOS 26.3.1, Java 22.0.2, Engine 1.0.0 started by `./start.sh --reset`, curl 8.7.1, 28/11/2026.
**Evidence:** Automated: `ScheduleContractTest.workingHours`. Test case TC-INT-002.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Boundary value analysis (end 18:00, 18:01, 18:59)


## Comments
### OmarXX-alt, 2026-11-30T10:20:22Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, Engine 1.0.0 (`engine/uniplace-engine.jar`) started together with a fresh Portal (`--reset --jar` equivalent), requests sent with curl 8.16.0 to `http://127.0.0.1:8081/api/v1`, 30/11/2026.

**Steps actually run and observed result** (Sunday 2026-12-06, +03:00, no other slots)
```
17:30-18:30 -> HTTP 200 {"valid":true,"conflicts":[]}
17:00-18:01 -> HTTP 200 {"valid":true,"conflicts":[]}
17:00-18:00 -> HTTP 200 {"valid":true,"conflicts":[]}   (control: valid, as expected)
```
The contract says a slot "ends at or before 18:00 on the same day".

**Evidence:** `engine-api-transcript.txt` (entries "29 ...")

**Review notes**
- Reproduced. I did not test 18:59 separately, but 18:01 and 18:30 are both accepted.
- Note: this issue is currently **closed as not planned**, but the defect is still present.
- Severity Minor, P2, category `functional` and INT-02 look right. Not a duplicate.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


