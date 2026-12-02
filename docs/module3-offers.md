# Module 3: Offers (Portal offer flow). Overview, Scenarios and Test Cases

| | |
|---|---|
| **Module** | Offers and Allowance (priority 3 in the module plan, test-case prefix `TC-OFF`); this note covers the **Portal offer flow** only |
| **Governing document** | `docs/test-strategy-v1.0.md`, sections 6.3, 8 and 9 |
| **Date** | 29 Nov 2026 |
| **Status** | 12 test cases designed and executed on 29 Nov 2026 on two fresh `--reset` starts: 5 Pass, 7 Fail. 9 defects observed (2 Critical, 4 Major, 3 Minor), written up as D-OFF-1 to D-OFF-9 (section 8). The six Critical and Major ones are filed as GitHub issues #42 to #47; the three Minor ones, first kept as drafts, were filed on 2 Dec 2026 as #68 to #70 (also collected on a private review page, shared on request: https://claude.ai/artifact/QGMksWkCoFEnStJSQ9VHVt). The authoritative case and traceability records are in `docs/test-cases.md`; this note holds the module overview, scenarios and design rationale. |

## 1. System overview for this module

### 1.1 What the module covers

A recruiter issues an offer on an application, the student accepts or declines it within the response window, unanswered offers expire, and an accepted offer takes a seat on the posting and gets an allowance statement. The offer flow runs in the Portal; the Engine is only called for the allowance statement (`POST /allowance`).

**Out of scope here:** the allowance formula itself (OFF-05 worst-case boundary combinations against an independent oracle; Engine contract tests), the placement-agreement penalty (OFF-07 late days), load tests and restart durability. Those stay with the Engine contract and non-functional work in the test plan. Where a test case here showed a wrong statement on a Portal page, the observation is recorded.

```mermaid
stateDiagram-v2
    [*] --> INTERVIEW: application reaches interview
    INTERVIEW --> OFFERED: recruiter issues offer (OFF-01)
    OFFERED --> ACCEPTED: student accepts, seat left (OFF-03, OFF-04)
    OFFERED --> REJECTED: student declines (OFF-03)
    OFFERED --> WITHDRAWN: offer expires (OFF-02) / student withdraws
    note right of OFFERED
      Offer: PENDING -> ACCEPTED | DECLINED | EXPIRED
      respond by = issued + response window (72 h)
    end note
```

### 1.2 Components under test

| Component | Responsibility | Source reference |
|---|---|---|
| `ApplicationController` | `POST /applications/{id}/offer` (issue), `POST /offers/{id}/accept`, `POST /offers/{id}/decline`; offer card on `applications/view.html` | `web/ApplicationController.java:198-256` |
| `OfferService` | Issue validation, response deadline, accept (seat check, FILLED), decline, expiry, reminders, allowance statement | `service/OfferService.java:80-273` |
| `ApplicationStateMachine` | Allowed application transitions (only `INTERVIEW` → `OFFERED`) | `service/ApplicationStateMachine.java:23-30` |
| `MaintenanceScheduler` | Every 10 minutes: close postings, expire offers, send reminders | `service/MaintenanceScheduler.java:20-25` |
| `CoordinatorController` | Recalculate statement, record agreement | `web/CoordinatorController.java:198-220` |
| `SettingsController` | Offer response time (hours); only negative values refused | `web/SettingsController.java:132-140` |
| Engine | `POST /allowance` | `engine/openapi.yaml` `/allowance` |

### 1.3 Requirements in scope

The Requirements document is the oracle. Summaries below follow the strategy (sections 6.2, 7 and the boundary table) and the requirement IDs cited in the Portal source.

| ID | Requirement (summary) |
|---|---|
| OFF-01 | The recruiter of the posting's company issues an offer to an applicant at the interview stage. Terms: monthly allowance from 0 up to the posting's allowance, dates inside the posting's internship dates (end not before start), weekly hours 10 to 40. One offer per application. Not possible while the company is not approved. |
| OFF-02 | The student must answer within the response window: 72 hours from issue (Settings). An unanswered offer expires and the application is withdrawn. |
| OFF-03 | Only the student who received the offer accepts or declines it, once. Accept gives ACCEPTED, decline gives REJECTED; the company's recruiters are notified. |
| OFF-04 | An offer can be accepted only while the posting has a seat left; the last seat sets the posting to FILLED. Seats are never oversold (also PERF-03, concurrent acceptance). |
| OFF-05 | Allowance statement: base, transport supplement at 30 or more weekly hours, monthly cap 5,000, late-documents penalty (formula in `openapi.yaml`). Observed only. |
| OFF-06 | The statement is computed when the offer is accepted; if the Engine is down the acceptance is not lost and the statement can be computed later (REL-01). |
| USA-01 | Validation messages name the field as the form labels it and say what to enter. |
| SEC-03, SEC-05 | Error pages show no internals; offer actions enforce ownership on the server. |

### 1.4 Test accounts and environment

- Start: `.\start.cmd --reset --jar` (equivalent: delete `portal/data`, start the Engine, then the prebuilt Portal from `portal/`). Portal `127.0.0.1:8080`, Engine `127.0.0.1:8081`.
- Seeded password: `Uniplace!2026`. Accounts used: `recruiter.qtech`, `recruiter.gulfbank`, `recruiter.pearl`, `recruiter.lusail`, `recruiter.dohaenergy`, `recruiter.newco`, `coordinator`, and students `amal`, `omar`, `ibrahim`, `sara`, `mubarak`, `tamim`, `lulwa2`, `jawaher2`, `salem`, `noor`, `ibrahim3`, `shaikha2` (all `student.` + name).
- Seed data relevant to offers (`DataSeeder.java:222-241`): pending offer to `student.amal` (application 3, Software Support Intern, 2 seats); two pending offers on the one-seat Sustainability Reporting Intern (applications 7 and 8); QA Automation Intern (posting 2) has 1 seat and three INTERVIEW applications (31, 39, 48).
- Requests were driven with a Python `requests` session per user (browser `Accept` header, CSRF token read from the page), the same way the Module 1 cases used curl.

### 1.5 What needs to be tested (summary)

1. **Issue:** only the right recruiter, only at the interview stage, only with terms inside the posting, once per application.
2. **Respond:** the deadline is 72 hours after issue; only the receiving student answers, once; accept and decline move the application correctly and notify the company.
3. **Seats:** no acceptance without a seat, including when students accept at the same moment.
4. **Expiry:** unanswered offers expire at the deadline and not before; nothing can be accepted after it.
5. **Statement:** computed on acceptance, and recoverable when the Engine was down.

### 1.6 Leads from the system analysis (unverified until reproduced on a fresh start)

| Lead | Behaviour to verify | Case |
|---|---|---|
| H-13 | Response deadline truncated to the start of a day | TC-OFF-004, 009 |
| H-14 | Seat check and increment are not atomic | TC-OFF-008 |
| H-36 | Transport and cap boundaries differ from the contract | TC-OFF-011 (observed) |
| N-03 | Allowance statement silently empty when the Engine is down at acceptance | TC-OFF-011 |
| Code reading | `OfferService.issue` sets `OFFERED` directly and never checks the application state (`OfferService.java:121`); the form is only hidden in the template (`view.html:111`) | TC-OFF-003 |
| Code reading | `OfferService.accept` never compares now with `respondBy`; expiry depends on the 10-minute scheduler | TC-OFF-009 |
| Code reading | One-offer check is check-then-insert (`OfferService.java:116`) | TC-OFF-012 |

## 2. Test scenarios

Scenarios were derived from the offer use cases: *Issue an offer* (recruiter), *Respond to an offer* (student: accept or decline), *Offer expires* (system) and *Compute the allowance statement* (system, coordinator recalculation). Each use case gives a main path and the alternative and exception paths below.

| ID | Scenario | Use case path | Requirement | Risk | Test cases |
|---|---|---|---|---|---|
| S1 | A recruiter issues an offer to an interviewed applicant; the student sees it and is notified | Issue: main | OFF-01 | High | TC-OFF-001 |
| S2 | Offer terms outside the posting's limits, or missing, are refused with a clear message | Issue: invalid terms | OFF-01, USA-01 | High | TC-OFF-002 |
| S3 | An offer cannot be issued before the interview stage or on a closed application | Issue: wrong state | OFF-01, APP-06 | Critical | TC-OFF-003 |
| S4 | The student gets exactly the response window from the moment of issue | Respond: deadline | OFF-02 | High | TC-OFF-004 |
| S5 | The student accepts within the window: placement confirmed, seat taken, company notified, statement shown | Respond: accept | OFF-03, OFF-04, OFF-06 | Critical | TC-OFF-005 |
| S6 | The student declines (or withdraws); the offer cannot be answered again | Respond: decline | OFF-03 | Medium | TC-OFF-006 |
| S7 | When the last seat is taken, other pending offers cannot be accepted | Respond: no seat | OFF-04 | Critical | TC-OFF-007 |
| S8 | Students accepting at the same moment never oversell a posting | Respond: concurrent | OFF-04, PERF-03 | Critical | TC-OFF-008 |
| S9 | An unanswered offer expires at the deadline, not before, and cannot be accepted after it | Expiry | OFF-02 | High | TC-OFF-009 |
| S10 | Only the receiving student answers and only the owning recruiter issues | All: access | OFF-01, OFF-03, SEC-05 | Critical | TC-OFF-010 |
| S11 | Acceptance while the Engine is down is kept and the statement can be computed later | Statement: Engine down | OFF-06, REL-01 | High | TC-OFF-011 |
| S12 | A double-submitted Issue offer creates one offer and a normal page | Issue: repeated request | OFF-01, SEC-03 | Medium | TC-OFF-012 |

## 3. Test case matrix

The 12 cases, with actual results and status, are recorded in `docs/test-cases.md` (section *Module 3: Offers*). Classification in the *Level* column: level / view / type.

## 4. Classification check

Mix against the standard in the strategy, section 9 (at least 6 black-box functional, 3 white-box, 3 non-functional, 1 gray-box). The user-agreed scope for this round was 10 to 12 cases, below the 15 the strategy asks for each primary module; the missing three belong to the allowance formula and durability work listed as out of scope in 1.1.

| Class | Required | Cases | Count |
|---|---|---|---|
| Black-box functional | 6 | TC-OFF-001, 002, 004, 005, 006, 007 | 6 |
| White-box | 3 | TC-OFF-008, 011, 012 | 3 |
| Non-functional | 3 | TC-OFF-008, 010, 011, 012 | 4 |
| Gray-box | 1 | TC-OFF-003, 009, 010 | 3 |

OFF-04 (the Critical seat rule) is covered by three techniques: equivalence partitioning on seat counts (005, 007), concurrency testing designed from the code path (008), and state transition testing (003, a withdrawn application taking a seat).

**Design notes**

- TC-OFF-002 tests each limit on both sides (allowance 0 and the posting maximum; 9, 10, 40, 41 hours; one day before and after the posting dates) and the two shapes of malformed input: a business-rule refusal and a binding (type) refusal.
- TC-OFF-003 is gray-box: the Issue form is hidden for other states, so the request is sent directly. It then follows the illegal offer through to acceptance, because the impact is in what the offer allows, not in the offer itself.
- TC-OFF-004 and 009 measure the deadline from the displayed issue time. A 36-hour and a 1-hour window are used because a window that is not a multiple of 24 hours separates "issue + window" from "day + window / 24".
- TC-OFF-008 fires all accept requests behind a barrier so they reach the server together; the same posting is then checked through the seat counter and through the list of ACCEPTED applications, because the counter itself is part of what can go wrong.
- TC-OFF-011 injects the fault by stopping the Engine process between issue and acceptance and starting it again before recalculation.

## 5. Traceability

The requirement-to-test traceability matrix is kept in `docs/test-cases.md`. Summary for this module: OFF-01 to OFF-04 and OFF-06 trace to at least two cases each; OFF-05 is observed only (TC-OFF-011).

## 6. Execution order and notes

1. Read-only and refusal checks first (010, 003 probes, 002 refusals), then the cases that change seats (005, 006, 007, 008), then Settings changes (004, 009), and the Engine fault last (011).
2. Settings changed in 004 and 009 were set back to 72 hours at once; the expiry check waits for two scheduler runs (about 20 minutes).
3. Every failing check was repeated on a second fresh `--reset` start before it was written up.
4. Expected results come from the requirements and the Engine contract, never from observed behaviour.

## 7. Execution record

| Item | Value |
|---|---|
| Date | 29 Nov 2026 |
| Environment | Windows 11 Home 10.0.26300; OpenJDK 21.0.9 (Temurin); prebuilt Portal jar started from `portal/`; Engine 1.0.0; Python 3.13 with `requests` 2.32.3 (browser `Accept` header); AI provider not used |
| Runs | Run 1 on a fresh `--reset` start (Portal started 18:28): all 12 cases. Run 2 on a second fresh `--reset` start (Portal started 18:50): every failing check of 002, 003, 004, 008, 009, 011 and 012 repeated with the same result. Scheduler runs observed at about 18:38 and 18:48 (run 1) and 19:00 and 19:10 (run 2) |
| Result | Pass: TC-OFF-001, 005, 006, 007, 010. Fail: TC-OFF-002, 003, 004, 008, 009, 011, 012 |
| Deviations from design | None in steps. TC-OFF-011's statement check found a cap error, which is an OFF-05 (formula) defect recorded here because it is visible on the Portal page |
| Defects | 9 observed: D-OFF-1 to D-OFF-9 (section 8). Filed: #44 (D-OFF-1), #45 (D-OFF-2), #46 (D-OFF-3), #42 (D-OFF-4), #43 (D-OFF-5), #47 (D-OFF-9). Minor, filed on 2 Dec 2026: #68 (D-OFF-6), #69 (D-OFF-7), #70 (D-OFF-8). Lead H-13, H-14 and H-36 confirmed; N-03 confirmed as an observation (O-4); the reverse-engineering note that offers have no unique constraint (`02-domain-model.md`) is wrong: the one-to-one mapping creates a unique index on `OFFERS(APPLICATION_ID)` |
| Observations (not defects) | O-1: any student can read another student's offer terms through the application detail (already filed as #34). O-2: after the last seat is taken, other pending offers still show Accept and Decline until the student tries (refused with a clear message). O-3: when a student withdraws with a pending offer, the offer shows "Declined" and the company is not notified; the Requirements do not say what should happen (clarification C-11). O-4: a statement missing because the Engine was down is not retried and nothing tells the coordinator; it is only filled by a manual Recalculate (clarification C-12). O-5: one student (`student.ibrahim`) accepted two offers on different postings (TC-OFF-007 and 008) and holds two placements (clarification C-13). |

## 8. Defect drafts

Written to the repository defect template (`.github/ISSUE_TEMPLATE/defect.md`). Each one reproduced on both fresh starts. No earlier issue (#2 to #40) covers them; #11 (withdrawing closed applications) and #38 (error-page internals) are related and referenced.

| Draft | Title | Requirement | Severity / priority | Category | Case | Issue |
|---|---|---|---|---|---|---|
| D-OFF-1 | Students accepting at the same time oversell a posting: all four accepted a one-seat posting and the seat counter shows 1 | OFF-04, PERF-03 | Critical / P1 | state | TC-OFF-008 | [#44](https://github.com/OmarXX-alt/infs4202_testing_project/issues/44) |
| D-OFF-2 | Allowance statement ignores the monthly cap of 5,000: 5,000 + 300 transport gives 5,300 a month | OFF-05 | Critical / P1 | functional | TC-OFF-011 | [#45](https://github.com/OmarXX-alt/infs4202_testing_project/issues/45) |
| D-OFF-3 | Offers can be issued on SUBMITTED, SHORTLISTED, REJECTED and WITHDRAWN applications, and accepted (a withdrawn application becomes ACCEPTED and takes a seat) | OFF-01, APP-06 | Major / P1 | state | TC-OFF-003 | [#46](https://github.com/OmarXX-alt/infs4202_testing_project/issues/46) |
| D-OFF-4 | Response deadline is cut to 00:00 of a day: 72 hours gives about 53.5 hours, 36 hours gives midnight of the next day | OFF-02 | Major / P1 | functional | TC-OFF-004, 009 | [#42](https://github.com/OmarXX-alt/infs4202_testing_project/issues/42) |
| D-OFF-5 | An offer can be accepted after its "Answer by" time until the 10-minute expiry job runs | OFF-02, OFF-03 | Major / P2 | state | TC-OFF-009 | [#43](https://github.com/OmarXX-alt/infs4202_testing_project/issues/43) |
| D-OFF-6 | Double-submitted Issue offer answers HTTP 500 "Something went wrong" instead of "An offer was already issued" | OFF-01, SEC-03 | Minor / P2 | functional | TC-OFF-012 | [#68](https://github.com/OmarXX-alt/infs4202_testing_project/issues/68) |
| D-OFF-7 | Offer validation messages use internal field names and give the wrong reason (a negative allowance is reported as "> posting.monthlyAllowance"; an end date before the start as "outside" the posting dates) | USA-01, OFF-01 | Minor / P3 | ui | TC-OFF-002 | [#69](https://github.com/OmarXX-alt/infs4202_testing_project/issues/69) |
| D-OFF-8 | The Portal does not send the configured monthly cap to the Engine (`EngineRequestMapper.toAllowanceRequest`), so a change of the cap in Settings has no effect | OFF-05 | Minor / P3 | integration | TC-OFF-011 | [#70](https://github.com/OmarXX-alt/infs4202_testing_project/issues/70) |
| D-OFF-9 | The offer reminder is sent again on every scheduler run (every 10 minutes) during the last 24 hours, up to 144 times | NOT-04, OFF-02 | Major / P2 | functional | TC-OFF-009 | [#47](https://github.com/OmarXX-alt/infs4202_testing_project/issues/47) |

### D-OFF-1: Students accepting at the same time oversell a posting (filed as [#44](https://github.com/OmarXX-alt/infs4202_testing_project/issues/44))

**Requirement violated:** OFF-04 (accept only while a seat is left), PERF-03 (concurrent acceptance).

**Description:** When several students accept pending offers for the same posting at the same moment, every acceptance succeeds although the posting has one seat. The seat counter is also wrong (it counts one), so the posting shows "1 (0 left)" while several placements exist.

**Steps to reproduce:**
1. Fresh start. Sign in as `recruiter.qtech` and issue an offer (default terms) on applications 31, 48 and 39 (QA Automation Intern, 1 seat, all at INTERVIEW).
2. Sign in as `student.ibrahim`, `student.sara` and `student.lulwa` in three browsers and open applications 31, 48 and 39.
3. Press **Accept offer** in all three at the same moment (or send the three `POST /offers/{id}/accept` requests in parallel).
4. As `coordinator`, open the posting and the application list filtered by *Accepted*.

**Expected result:** exactly one acceptance succeeds; the others get "All seats ... are already taken"; the posting shows 1 seat taken and one ACCEPTED application.

**Actual result:** run 1: four parallel acceptances (applications 31, 48, 34, 86) all showed "Congratulations! You accepted the offer."; run 2: three of three. The posting shows "Seats 1 (0 left)", Filled, and the coordinator list shows every one of them as Accepted.

**Severity:** Critical. **Priority:** P1. **Category:** state. **Technique:** concurrency testing designed from the seat check in `OfferService.accept` (`:144-148`, no row lock).

### D-OFF-2: Allowance statement ignores the monthly cap of 5,000 (filed as [#45](https://github.com/OmarXX-alt/infs4202_testing_project/issues/45))

**Requirement violated:** OFF-05; `engine/openapi.yaml` `/allowance` ("cap adjustment = minus (monthlyAllowance + monthly transport - monthlyCap) x months when that difference is positive").

**Steps to reproduce:**
1. Fresh start. As `recruiter.dohaenergy`, issue the default offer on application 65 (QAR 5,000, 40 hours, 27/12 to 26/03 of the next year: 3 whole months).
2. As `student.shaikha2`, accept it and read the allowance statement.

**Expected result:** base 15,000.00, transport 900.00, cap adjustment -900.00, total 15,000.00.

**Actual result:** base 15,000.00, transport 900.00, no cap line, **total 15,900.00**. A direct Engine call with `"monthlyCap": 5000` returns the same total, so the Engine ignores the cap (D-OFF-8 is the Portal side).

**Severity:** Critical (silently wrong money). **Priority:** P1. **Category:** functional. **Technique:** special value (allowance at the cap with the supplement).

### D-OFF-3: Offers can be issued on applications that are not at the interview stage (filed as [#46](https://github.com/OmarXX-alt/infs4202_testing_project/issues/46))

**Requirement violated:** OFF-01 (offer to an applicant at the interview stage); APP-06 (application states change only along allowed transitions; REJECTED and WITHDRAWN are final).

**Steps to reproduce:**
1. Fresh start. Sign in as `recruiter.qtech`.
2. Send `POST /applications/{id}/offer` with valid terms and the page's CSRF token for application 34 (Submitted), 51 (Shortlisted), 86 (Rejected) and 56 (Withdrawn). The Issue form is not shown for these states, so use the browser developer tools or curl.
3. Sign in as `student.lulwa2` and accept the offer on application 56.

**Expected result:** every request is refused with a message; the applications keep their state; no offer exists.

**Actual result:** "Offer issued." for all four; each application moved to **Offered** (Rejected and Withdrawn reopened). `student.lulwa2` accepted the offer on her withdrawn application: it became **Accepted** and took one of the two seats of Backend Developer Intern.

**Severity:** Major. **Priority:** P1. **Category:** state. **Technique:** state transition testing, gray-box (hidden form, direct request). Related: #11 (withdraw on closed applications).

### D-OFF-4: Response deadline is cut to 00:00 of a day (filed as [#42](https://github.com/OmarXX-alt/infs4202_testing_project/issues/42))

**Requirement violated:** OFF-02 (72 hours from issue).

**Steps to reproduce:**
1. Fresh start. As `recruiter.gulfbank`, issue an offer on application 60 in the evening; note *Issued*.
2. Read *Answer by* on the offer and in the student's notification.
3. As `coordinator`, set *Offer response time (hours)* to 36; issue an offer as `recruiter.lusail` on application 113; read *Answer by*. Set it back to 72.

**Expected result:** Answer by = Issued + 72 hours (issued 29/11 18:30 → 02/12 18:30). With 36 hours: issued + 36 hours (01/12 06:32).

**Actual result:** issued 29/11 18:30 → **02/12 00:00** (about 53.5 hours). With 36 hours → **30/11 00:00** (5.5 hours). With 1 hour or 0 hours → **29/11 00:00**, which is before the issue time. The seeded offers show issue + 72 hours exactly, so the two code paths disagree.

**Severity:** Major. **Priority:** P1. **Category:** functional. **Technique:** boundary value analysis on time (window not a multiple of 24 hours).

### D-OFF-5: An offer can be accepted after its Answer by time (filed as [#43](https://github.com/OmarXX-alt/infs4202_testing_project/issues/43))

**Requirement violated:** OFF-02, OFF-03.

**Steps to reproduce:**
1. Fresh start. As `coordinator`, set *Offer response time (hours)* to 0.
2. As `recruiter.lusail`, issue an offer on application 104. *Answer by* is in the past.
3. Within 10 minutes, as `student.ibrahim3`, press **Accept offer**. Set the response time back to 72.

**Expected result:** the acceptance is refused because the answer time has passed; the offer is (or becomes) Expired.

**Actual result:** "Congratulations! You accepted the offer."; offer Accepted with *Answer by* earlier than *Issued*. `OfferService.accept` does not compare the time with `respondBy`; only the 10-minute job expires offers.

**Severity:** Major. **Priority:** P2. **Category:** state. **Technique:** state transition testing (Pending → Expired boundary).

### D-OFF-6: Double-submitted Issue offer answers HTTP 500

**Requirement violated:** OFF-01 (one offer per application, refused with a message), SEC-03.

**Steps to reproduce:** fresh start; as `recruiter.lusail`, send six `POST /applications/113/offer` requests in parallel (or double-click **Issue offer** on a slow connection).

**Expected result:** one "Offer issued.", the others "An offer was already issued for this application."; no error page.

**Actual result:** one offer is created (the database unique key holds), but three of the six requests answered **HTTP 500 "Something went wrong"** with the technical-details section (`DataIntegrityViolationException`, unique index on `OFFERS(APPLICATION_ID)`). Run 2: four of six answered HTTP 500.

**Severity:** Minor. **Priority:** P2. **Category:** functional. **Technique:** concurrency / idempotency testing. Related: #38.

### D-OFF-7: Offer validation messages use internal field names and the wrong reason

**Requirement violated:** USA-01; OFF-01.

**Steps to reproduce:** fresh start; as `recruiter.qtech` on application 39, issue with allowance -0.01, then with end date 09/01 and start date 10/01 (inside the posting dates), then with allowance `abc`.

**Expected result:** messages that use the form labels (Monthly allowance, Weekly hours, Start, End), say what is wrong and what to enter.

**Actual result:** "Invalid offer: monthlyAllowance > posting.monthlyAllowance (3000.00)." for a negative amount; "Invalid offer: startDate/endDate outside [2026-12-20, 2027-03-19]." for dates inside that range with the end before the start; "Invalid value for monthlyAllowance." for `abc`. The controller defines the form labels and hints (`OFFER_FIELDS`, `OFFER_HINTS`) but never uses them.

**Severity:** Minor. **Priority:** P3. **Category:** ui. **Technique:** boundary value analysis, error guessing.

### D-OFF-8: The configured monthly cap is never sent to the Engine

**Requirement violated:** OFF-05 (cap is a Setting).

**Description:** `EngineRequestMapper.toAllowanceRequest` (`:86-97`) sends the transport supplement, penalty rate and penalty cap from Settings but not `monthlyCap`, so the Engine always uses its default and a change of *Monthly cap* in Settings has no effect. Found by code review during TC-OFF-011; it cannot be shown on the page while D-OFF-2 hides every cap.

**Severity:** Minor. **Priority:** P3. **Category:** integration. **Technique:** code review of the request mapping (white-box).

## 9. Change log

| Version | Date | Change | Reason |
|---|---|---|---|
| 1.0 | 29 Nov 2026 | Overview, 12 scenarios from the offer use cases, 12 test cases designed and executed on two fresh starts; execution record and defect drafts D-OFF-1 to D-OFF-9 | Module 3 offer flow, first execution wave |
| 1.1 | 29 Nov 2026 | Critical and Major defects filed as #42 to #47 and linked; Minor drafts D-OFF-6 to 8 kept | Main defects recorded; Minor ones held back |
| 1.2 | 2 Dec 2026 | Minor drafts D-OFF-6 to 8 filed as #68 to #70 and linked | Minor defects recorded for exploration |

### D-OFF-9: The offer reminder is sent again every 10 minutes (filed as [#47](https://github.com/OmarXX-alt/infs4202_testing_project/issues/47))

**Requirement violated:** NOT-04 (one reminder 24 hours before the response deadline; the window itself is clarification C-01).

**Steps to reproduce:**
1. Fresh start. As `coordinator`, set *Offer response time (hours)* to 24 (or 36), so that the deadline falls within the next 24 hours.
2. As `recruiter.pearl`, issue an offer on application 92. Set the response time back to 72.
3. Wait for two runs of the maintenance job (it runs 20 seconds after start, then every 10 minutes); as `student.salem`, open Notifications.

**Expected result:** one "Reminder: answer your offer ..." notification (and one e-mail in the outbox).

**Actual result:** one reminder per job run: run 1 (offer to `student.noor`) 2 reminders by the second run (18:38 and 18:48); run 2 the same. `OfferService.sendReminders` never sets `reminderSent`, so over the 24-hour window a student receives up to 144 reminders.

**Severity:** Major. **Priority:** P2. **Category:** functional. **Technique:** state transition testing (reminder flag), observation over two scheduler runs.
