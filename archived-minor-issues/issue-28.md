# #28 Engine /schedule/validate refuses a 120-minute interview

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/28
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p3, functional
- Author: ibrahimgit05
- Created: 2026-11-28T14:41:11Z
- Closed: 2026-11-29T16:26:01Z

## Body

**Requirement violated:** INT-01, INT-02

**Description:**
Interviews last 15 to 120 minutes. A 120-minute slot (Sunday 10:00 to 12:00) is refused; 119 minutes is accepted.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system: `./start.sh --reset` (Windows `.\start.cmd --reset`). The Engine answers on `http://127.0.0.1:8081/api/v1`.
2. Send (2026-12-06 is a Sunday):
```bash
curl -s -X POST http://127.0.0.1:8081/api/v1/schedule/validate -H 'Content-Type: application/json' \
  -d '{"candidate":{"start":"2026-12-06T10:00:00+03:00","end":"2026-12-06T12:00:00+03:00"},"recruiterSlots":[],"studentSlots":[]}'
```

**Expected result:**
`{"valid":true,"conflicts":[]}`

**Actual result:**
`{"valid":false,"conflicts":["Duration must be between 15 and 120 minutes"]}`

**Severity:** Minor
**Priority:** P3
**Category:** functional
**Environment:** macOS 26.3.1, Java 22.0.2, Engine 1.0.0 started by `./start.sh --reset`, curl 8.7.1, 28/11/2026.
**Evidence:** Automated: `ScheduleContractTest.durationBoundary`. Test case TC-INT-001.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Boundary value analysis (14, 15, 119, 120, 121 minutes)


## Comments
### OmarXX-alt, 2026-11-30T10:20:20Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, Engine 1.0.0 (`engine/uniplace-engine.jar`) started together with a fresh Portal (`--reset --jar` equivalent), requests sent with curl 8.16.0 to `http://127.0.0.1:8081/api/v1`, 30/11/2026.

**Steps actually run and observed result** (Sunday 2026-12-06, +03:00, no other slots)
```
10:00-12:00 (120 min) -> HTTP 200 {"valid":false,"conflicts":["Duration must be between 15 and 120 minutes"]}
10:00-11:59 (119 min) -> HTTP 200 {"valid":true,"conflicts":[]}
10:00-12:01 (121 min) -> HTTP 200 {"valid":false,"conflicts":["Duration must be between 15 and 120 minutes"]}
```
The contract says "lasts 15 to 120 minutes", and the Engine's own message says "between 15 and 120", so 120 must be valid.

**Evidence:** `engine-api-transcript.txt` (entries "28 ...")

**Review notes**
- Reproduced exactly.
- Note: this issue is currently **closed as not planned**, but the defect is still present.
- Severity Minor and category `functional` look right. The IDs INT-01/INT-02 are fine. Priority: P3 here but P2 for the sibling boundary issues #29 and #30. Consider aligning them unless the difference is intended. Not a duplicate.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


