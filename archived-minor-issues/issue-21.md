# #21 Engine /eligibility accepts out-of-domain values (GPA 4.01, GPA -0.01, standing EXCELLENT) with HTTP 200

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/21
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p3, functional
- Author: ibrahimgit05
- Created: 2026-11-28T14:40:43Z
- Closed: 2026-11-29T16:25:49Z

## Body

**Requirement violated:** REL-02

**Description:**
REL-02 and the contract: invalid input returns 400 with a JSON body naming the field; a GPA above 4.00 or below 0 is a validation error, and standing is GOOD or PROBATION. The Engine evaluates these values as normal input.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system: `./start.sh --reset` (Windows `.\start.cmd --reset`). The Engine answers on `http://127.0.0.1:8081/api/v1`.
2. Send each request:
```bash
curl -s -X POST http://127.0.0.1:8081/api/v1/eligibility -H 'Content-Type: application/json' \
  -d '{"gpa":4.01,"creditsCompleted":60,"standing":"GOOD","priorInternships":0,"minGpa":2.0,"minCredits":30,"asOf":"2026-03-01","documents":[{"type":"CV","sizeBytes":200000,"mimeType":"application/pdf"},{"type":"TRANSCRIPT","sizeBytes":300000,"mimeType":"application/pdf","issueDate":"2026-01-01"}]}'
```
```bash
curl -s -X POST http://127.0.0.1:8081/api/v1/eligibility -H 'Content-Type: application/json' \
  -d '{"gpa":-0.01,"creditsCompleted":60,"standing":"GOOD","priorInternships":0,"minGpa":0,"minCredits":30,"asOf":"2026-03-01","documents":[{"type":"CV","sizeBytes":200000,"mimeType":"application/pdf"},{"type":"TRANSCRIPT","sizeBytes":300000,"mimeType":"application/pdf","issueDate":"2026-01-01"}]}'
```
```bash
curl -s -X POST http://127.0.0.1:8081/api/v1/eligibility -H 'Content-Type: application/json' \
  -d '{"gpa":3.0,"creditsCompleted":60,"standing":"EXCELLENT","priorInternships":0,"minGpa":2.0,"minCredits":30,"asOf":"2026-03-01","documents":[{"type":"CV","sizeBytes":200000,"mimeType":"application/pdf"},{"type":"TRANSCRIPT","sizeBytes":300000,"mimeType":"application/pdf","issueDate":"2026-01-01"}]}'
```

**Expected result:**
HTTP 400 `{"error":"validation","field":"gpa",...}` (and `"field":"standing"` for the third request).

**Actual result:**
HTTP 200: `{"eligible":true,"reasons":[]}` for GPA 4.01 and for standing EXCELLENT; `{"eligible":false,"reasons":["GPA -0.01 is below the minimum 0"]}` for GPA -0.01.

**Severity:** Minor
**Priority:** P3
**Category:** functional
**Environment:** macOS 26.3.1, Java 22.0.2, Engine 1.0.0 started by `./start.sh --reset`, curl 8.7.1, 28/11/2026.
**Evidence:** Automated: `EligibilityContractTest.outOfDomainValues`. Test case TC-APP-008.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Equivalence partitioning (invalid classes), boundary value analysis


## Comments
### OmarXX-alt, 2026-11-30T10:20:07Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, Engine 1.0.0 (`engine/uniplace-engine.jar`) started together with a fresh Portal (`--reset --jar` equivalent), requests sent with curl 8.16.0 to `http://127.0.0.1:8081/api/v1`, 30/11/2026.

**Steps actually run and observed result** (same bodies as the issue)
```
gpa 4.01                -> HTTP 200 {"eligible":true,"reasons":[]}
gpa -0.01 (minGpa 0)    -> HTTP 200 {"eligible":false,"reasons":["GPA -0.01 is below the minimum 0"]}
standing "EXCELLENT"    -> HTTP 200 {"eligible":true,"reasons":[]}
```
The contract schema has `gpa: minimum 0, maximum 4` and `standing: enum [GOOD, PROBATION]`. Invalid input must give 400 `ValidationError`.

**Evidence:** `engine-api-transcript.txt` (entries "21 ...")

**Review notes**
- Reproduced exactly.
- Note: this issue is currently **closed as not planned**, but the defect is still present.
- Severity Minor, P3 and REL-02 look right. Category `functional` is fine, though the defect concerns input validation and reliability. Not a duplicate of #22: that issue covers missing fields, this one covers out-of-range values.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


