# #22 Engine /eligibility answers HTTP 500 when a required numeric field is missing

- URL: https://github.com/OmarXX-alt/infs4202_testing_project/issues/22
- State: CLOSED (NOT_PLANNED)
- Labels: severity:minor, priority:p3, functional
- Author: ibrahimgit05
- Created: 2026-11-28T14:40:46Z
- Closed: 2026-11-29T16:25:51Z

## Body

**Requirement violated:** REL-02

**Description:**
REL-02: "It never answers 500 to well-formed JSON"; a missing field must give 400 naming the field. Removing `gpa`, `creditsCompleted`, `priorInternships`, `minGpa` or `minCredits` gives an internal error.

**Steps to reproduce** (from a fresh start of the system: `./start.sh --reset`, Windows `.\start.cmd --reset`; describe dates relative to the day of the start, and list any Settings change as a step):
1. Start the system: `./start.sh --reset` (Windows `.\start.cmd --reset`). The Engine answers on `http://127.0.0.1:8081/api/v1`.
2. Send a request without `gpa`:
```bash
curl -s -X POST http://127.0.0.1:8081/api/v1/eligibility -H 'Content-Type: application/json' \
  -d '{"creditsCompleted":60,"standing":"GOOD","priorInternships":0,"minGpa":2.0,"minCredits":30,"asOf":"2026-03-01","documents":[{"type":"CV","sizeBytes":200000,"mimeType":"application/pdf"},{"type":"TRANSCRIPT","sizeBytes":300000,"mimeType":"application/pdf","issueDate":"2026-01-01"}]}'
```

**Expected result:**
HTTP 400 `{"error":"validation","field":"gpa","message":...}`.

**Actual result:**
HTTP 500 `{"error":"internal","message":"Unexpected error"}`. Same for the other four numeric fields.

**Severity:** Minor
**Priority:** P3
**Category:** functional
**Environment:** macOS 26.3.1, Java 22.0.2, Engine 1.0.0 started by `./start.sh --reset`, curl 8.7.1, 28/11/2026.
**Evidence:** Automated: `EligibilityContractTest.missingRequiredField`. Test case TC-APP-009.
**Discovered by:** Ibrahim Al Shouli (@ibrahimgit05)
**Technique that found it:** Error guessing, equivalence partitioning (one required field missing at a time)


## Comments
### OmarXX-alt, 2026-11-30T10:20:09Z

## Second-engineer review (reproduction attempt)

**Verdict:** Reproduced

**Environment:** Windows 11 Home 10.0.26300, OpenJDK 21.0.9, Engine 1.0.0 (`engine/uniplace-engine.jar`) started together with a fresh Portal (`--reset --jar` equivalent), requests sent with curl 8.16.0 to `http://127.0.0.1:8081/api/v1`, 30/11/2026.

**Steps actually run and observed result**
I removed one numeric field at a time from an otherwise valid `/eligibility` body:
```
without gpa              -> HTTP 500 {"error":"internal","message":"Unexpected error"}
without creditsCompleted -> HTTP 500 {"error":"internal","message":"Unexpected error"}
without priorInternships -> HTTP 500 {"error":"internal","message":"Unexpected error"}
without minGpa           -> HTTP 500 {"error":"internal","message":"Unexpected error"}
without minCredits       -> HTTP 500 {"error":"internal","message":"Unexpected error"}
```
The contract says: "The Engine never answers 500 to well-formed JSON". All five fields are in `required`.

**Evidence:** `engine-api-transcript.txt` (entries "22 ...")

**Review notes**
- Reproduced for all five fields.
- Note: this issue is currently **closed as not planned**, but the defect is still present.
- Severity: section 11.3 lists "breach of an explicit 'never' requirement" under Critical, and REL-02 is worded as a "never". Minor/P3 is defensible because the Portal always sends these fields. The team should record which reading it applies. Category and requirement ID are fine. Not a duplicate.

_Evidence files are kept locally in `m2-review-evidence\` (outside the repository); `gh` cannot attach images to comments, so key text and HTTP responses are quoted above._


