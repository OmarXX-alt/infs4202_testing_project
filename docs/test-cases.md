# Test design

A spreadsheet `docs/test-cases.xlsx` may replace this file. At least 10 test cases for each of the three primary modules.

Test-case IDs follow the strategy (section 9): `TC-<PREFIX>-<nnn>`. Expected results are written from the
Requirements and `engine/openapi.yaml`, never from observed output. Status values: Pass, Fail, Blocked.

## Test case matrix

| Test case ID | Requirement | Module | Level | Technique | Preconditions | Steps | Test data | Expected result | Actual result | Status | Automated test | Issue |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
|  |  |  |  |  |  |  |  |  |  |  |  |  |

## Module 2: Applications and Eligibility Decisions (`TC-APP`, `TC-INT`)

Owner: Ibrahim Al Shouli. Requirements in scope: APP-01 to APP-09, POS-04, STU-04 (eligibility part), INT-01 to
INT-03 (Engine slot validation), REL-01, REL-02, PERF-02.

Levels: **API** = black-box contract test against the running Engine (`tests/engine-contract`); **Service** =
white-box test of Portal services with the Engine mocked (`portal/src/test`); **Integration** = Portal Engine
client against WireMock with injected faults. Type: F = functional, NF = non-functional.

First execution: 24/11/2026, macOS, Java 22, Engine 1.0.0.

### Engine (black-box)

| Test case ID | Requirement | Module | Level | Type | Technique | Preconditions | Steps | Test data | Expected result | Actual result | Status | Automated test | Issue |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-APP-001 | APP-04 | Applications | API | F | Equivalence partitioning (valid class) | Engine running | POST /eligibility | GPA 3.20, min 2.50, credits 60/30, valid CV and transcript | `eligible: true`, empty `reasons` | As expected | Pass | `EligibilityContractTest.eligibleStudent` | |
| TC-APP-002 | APP-04 | Applications | API | F | Boundary value analysis | Engine running | POST /eligibility with GPA around minGpa | (2.49, 2.50), (2.50, 2.50), (2.51, 2.50), (3.00, 3.00), (2.00, 2.00) | Eligible when GPA ≥ minGpa ("at least") | GPA equal to minGpa refused: "GPA 2.50 is below the minimum 2.50" | Fail | `EligibilityContractTest.gpaBoundary` ||  |
| TC-APP-003 | APP-04 | Applications | API | F | Boundary value analysis | Engine running | POST /eligibility with credits around minCredits | credits 29, 30, 31; min 30 | 29 refused, 30 and 31 eligible | As expected | Pass | `EligibilityContractTest.creditsBoundary` | |
| TC-APP-004 | APP-04 | Applications | API | F | Decision table (all rules false) | Engine running | POST /eligibility failing four rules | GPA 1.0, credits 10, no documents | 4 reasons: GPA, credits, CV missing, transcript missing | As expected | Pass | `EligibilityContractTest.everyFailedRuleIsReported` | |
| TC-APP-005 | APP-04 | Applications | API | F | Decision table (standing × prior internships) | Engine running | POST /eligibility | GOOD/3, PROBATION/0, PROBATION/1, PROBATION/2 | Only PROBATION with 2 refused | As expected | Pass | `EligibilityContractTest.probationPriorInternships` | |
| TC-APP-006 | STU-04, APP-04 | Applications | API | F | Boundary value analysis (dates) | Engine running | POST /eligibility, transcript issued 2026-01-01, vary asOf | asOf day 0, 1, 179, 180, 181 | Valid on days 1 to 180 | Day 180 (2026-06-29) refused: valid only 179 days | Fail | `EligibilityContractTest.transcriptValidity` ||  |
| TC-APP-007 | STU-04 | Applications | API | F | Boundary value analysis, equivalence partitioning | Engine running | POST /eligibility | CV 2,097,152 / +1 bytes; transcript 5,242,880 / +1 bytes; PNG CV; Word transcript | Limit accepted, limit + 1 and non-PDF refused | As expected | Pass | `EligibilityContractTest.documentBoundaries` | |
| TC-APP-008 | REL-02 | Applications | API | NF (reliability) | Equivalence partitioning (invalid classes) | Engine running | POST /eligibility with out-of-domain values | GPA 4.01, GPA -0.01, standing EXCELLENT, credits 141, minGpa 4.5 | 400 with `field` naming the value | GPA 4.01, GPA -0.01 and standing EXCELLENT answered 200 (evaluated as normal input) | Fail | `EligibilityContractTest.outOfDomainValues` ||  |
| TC-APP-009 | REL-02 | Applications | API | NF (reliability) | Error guessing, equivalence partitioning | Engine running | POST /eligibility with one required field removed | each of the 7 required fields | 400 naming the field, never 500 | gpa, creditsCompleted, priorInternships, minGpa, minCredits missing: HTTP 500 "Unexpected error" | Fail | `EligibilityContractTest.missingRequiredField` ||  |
| TC-APP-010 | APP-04 | Applications | API | F | Equivalence partitioning, special values (rounding) | Engine running | POST /match | full match; 2/3 + 1/2; 1/2 + 1/4 (42.5); no skills | 100, 62, 43, 0 | As expected | Pass | `MatchContractTest.formula` | |
| TC-APP-011 | APP-04, APP-07 | Applications | API | F | Boundary value analysis (empty list) | Engine running | POST /match with empty or omitted nice-to-have list | 1/1, 1/2, 0/1 required | 70, 35, 0 (second term is 0) | 100, 65, 30: 30 points added when the posting has no nice-to-have skills | Fail | `MatchContractTest.emptyNiceToHaveList`, `omittedNiceToHaveList` ||  |
| TC-APP-012 | APP-04 | Applications | API | F | Equivalence partitioning (case, spaces) | Engine running | POST /match | "JAVA", "Java", " java", "java ", "  Java  " vs "java" | Each matches (score 70) | Score 0: comparison is case and space sensitive | Fail | `MatchContractTest.caseAndSpaceInsensitive` ||  |
| TC-APP-013 | APP-09 | Applications | API | F | Decision table (sort keys) | Engine running | POST /rank | distinct scores; equal scores with GPA 2.5, 3.5, 3.0 | Score desc, then GPA desc: [2, 3, 1] | Score order correct; GPA order ascending: [1, 3, 2] | Fail | `RankContractTest.scoreDescending`, `gpaTieBreakDescending` ||  |
| TC-APP-014 | APP-09 | Applications | API | F | Decision table, special values (time zones) | Engine running | POST /rank | equal score and GPA, different submittedAt; offsets +03:00 vs none | Earliest first, then lowest id; no offset = UTC | As expected | Pass | `RankContractTest.submissionThenIdTieBreak`, `offsetsAreRespected` | |
| TC-APP-015 | APP-09 | Applications | API | F | Boundary value analysis (seats) | Engine running | POST /rank, 10 candidates | seats 1, 3, 5 (with 1 candidate) | `aboveCut` has exactly `seats` ids | `aboveCut` has seats + 1 ids | Fail | `RankContractTest.aboveCutHasSeatsEntries`, `fewerCandidatesThanSeats` || [#26](https://github.com/OmarXX-alt/infs4202_testing_project/issues/26) |
| TC-APP-016 | APP-09, REL-02 | Applications | API | F | Boundary value analysis (list size) | Engine running | POST /rank | 500 and 501 candidates; seats 0 | 500 accepted; 501 and seats 0 give 400 | As expected | Pass | `RankContractTest.inputBounds` | |
| TC-APP-017 | PERF-02 | Applications | API | NF (performance) | Load measurement, p95 over 20 runs after 5 warm-up | Engine running | Repeat POST /eligibility, /match, /rank (200 candidates) | fixed seed data | p95 ≤ 200 ms (eligibility, match), ≤ 500 ms (rank 200) | eligibility and match < 5 ms; rank 200: p95 1,843 ms | Fail | `EnginePerformanceTest` ||  |
| TC-INT-001 | INT-01, INT-02 | Interviews | API | F | Boundary value analysis | Engine running | POST /schedule/validate, start 10:00 Sunday | 14, 15, 119, 120, 121 minutes | 15 to 120 valid | 120 minutes refused | Fail | `ScheduleContractTest.durationBoundary` ||  |
| TC-INT-002 | INT-02 | Interviews | API | F | Boundary value analysis (times) | Engine running | POST /schedule/validate | start 07:59 / 08:00; end 18:00 / 18:01 / 18:59 | Start ≥ 08:00 and end ≤ 18:00 | Ends at 18:01 and 18:59 accepted | Fail | `ScheduleContractTest.workingHours` ||  |
| TC-INT-003 | INT-02 | Interviews | API | F | Equivalence partitioning (weekday) | Engine running | POST /schedule/validate | Sun, Tue, Thu, Fri, Sat | Sun to Thu valid | As expected | Pass | `ScheduleContractTest.weekdays` | |
| TC-INT-004 | INT-03 | Interviews | API | F | Boundary value analysis (touching intervals) | Engine running | POST /schedule/validate with an adjacent existing slot | recruiter 10:00-11:00 / student 12:00-13:00; candidate 11:00-12:00 | Valid (back-to-back allowed) | Refused as overlap | Fail | `ScheduleContractTest.backToBackRecruiter`, `backToBackStudent` ||  |
| TC-INT-005 | INT-03 | Interviews | API | F | Equivalence partitioning (overlap classes) | Engine running | POST /schedule/validate | 1-minute overlap (recruiter); contained (student) | Invalid | As expected | Pass | `ScheduleContractTest.overlapRefused` | |
| TC-INT-006 | INT-02 | Interviews | API | F | Special values (time zone) | Engine running | POST /schedule/validate without offset | 05:00-06:00 and 04:30-05:30 (UTC) | 08:00 Doha valid, 07:30 Doha invalid | As expected | Pass | `ScheduleContractTest.noOffsetIsUtc` | |

### Portal (white-box and integration)

| Test case ID | Requirement | Module | Level | Type | Technique | Preconditions | Steps | Test data | Expected result | Actual result | Status | Automated test | Issue |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-APP-020 | APP-02 | Applications | Service | F | Branch coverage of `activeLimitFor` (PROBATION branch), BVA (limit, limit + 1) | Student with GPA 1.80 (PROBATION) | Call `activeLimitFor`; submit a 3rd application with 2 active | limit setting 2 | Limit 2; 3rd application refused | Limit 5: the String "PROBATION" is compared with the `Standing` enum, so the branch is never taken | Fail | `Module2ApplicationRulesTest.probationLimitIsTwo`, `probationStudentCannotSubmitThird` || [#6](https://github.com/OmarXX-alt/infs4202_testing_project/issues/6) |
| TC-APP-021 | APP-02 | Applications | Service | F | Condition coverage of `countActive`, equivalence partitioning of states | Student with WITHDRAWN, REJECTED, SUBMITTED, OFFERED applications | Call `countActive`; submit with 5 withdrawn | 2 WITHDRAWN, 1 REJECTED, 1 SUBMITTED, 1 OFFERED | 2 active; withdrawn do not block | 4: WITHDRAWN counted; 5 withdrawn block a new application | Fail | `Module2ApplicationRulesTest.onlyActiveStatesCount`, `withdrawnApplicationsDoNotBlockSubmission` || [#7](https://github.com/OmarXX-alt/infs4202_testing_project/issues/7) |
| TC-APP-022 | APP-03 | Applications | Service | F | State-based, condition coverage of the duplicate check | REJECTED (or WITHDRAWN) application to an OPEN posting | Submit again | — | New SUBMITTED application | WITHDRAWN: as expected. REJECTED: refused "You already have an active application" | Fail | `Module2ApplicationRulesTest.reapplyAfterRejection`, `reapplyAfterWithdrawal` || [#9](https://github.com/OmarXX-alt/infs4202_testing_project/issues/9) |
| TC-APP-023 | POS-04 | Applications | Service | F | Boundary value analysis (dates) | OPEN posting | Submit with deadline yesterday, today, tomorrow | — | Today and tomorrow accepted, yesterday refused | Deadline today refused (`today.isBefore(deadline)`) | Fail | `Module2ApplicationRulesTest.deadlineDayIsAccepted`, `deadlineNeighbours` || [#8](https://github.com/OmarXX-alt/infs4202_testing_project/issues/8) |
| TC-APP-024 | APP-07 | Applications | Service | F | Boundary value analysis | SUBMITTED application, threshold 60 | Shortlist without justification | scores 59, 60, 61 | 59 needs justification; 60 and 61 do not ("at least") | 60 refused: "score 60 is below the shortlist threshold 60" | Fail | `Module2ApplicationRulesTest.scoreEqualToThresholdNeedsNoJustification`, `thresholdNeighbours` ||  |
| TC-APP-025 | APP-06, APP-08 | Applications | Service | F | State transition testing (valid and invalid transitions to WITHDRAWN) | Application in each state | Student withdraws | ACCEPTED, REJECTED, WITHDRAWN; SUBMITTED, SHORTLISTED, INTERVIEW, OFFERED | Refused from ACCEPTED, REJECTED, WITHDRAWN; allowed from active states | Active states: as expected. ACCEPTED, REJECTED and WITHDRAWN are moved to WITHDRAWN (state machine bypassed) | Fail | `Module2ApplicationRulesTest.acceptedCannotBeWithdrawn`, `withdrawFromFinalStatesRefused`, `withdrawFromActiveStatesAllowed` || [#11](https://github.com/OmarXX-alt/infs4202_testing_project/issues/11) |
| TC-APP-026 | APP-01 | Applications | Service | F | Boundary value analysis | OPEN posting | Submit letters | 99, 100, 2,000, 2,001 characters | 100 and 2,000 accepted; 99 and 2,001 refused | As expected | Pass | `Module2ApplicationRulesTest.letterBoundariesAccepted`, `letterBoundariesRefused` | |
| TC-APP-027 | APP-04, POS-01 | Applications | Service | F | Statement coverage of `EngineRequestMapper.toEligibilityRequest` | Posting min GPA 3.00, Settings default 2.00 | Build the eligibility request | — | `minGpa` = 3.00 (the posting's) | 2.00 (Settings default) is sent | Fail | `Module2EngineIntegrationTest.postingMinimumGpaIsSent` || [#4](https://github.com/OmarXX-alt/infs4202_testing_project/issues/4) |
| TC-APP-028 | APP-04 | Applications | Service | F | Statement coverage (field never assigned) | Student with 2 prior internships | Build the eligibility request | — | `priorInternships` = 2 | 0 is sent | Fail | `Module2EngineIntegrationTest.priorInternshipsAreSent` ||  |
| TC-APP-029 | REL-01 | Applications | Integration | NF (reliability) | Fault injection (HTTP 503, connection refused) | Engine stub returns 503 / port closed | Check eligibility | — | Operation refused; never eligible | `EligibilityResult.ok()` returned: student treated as eligible | Fail | `Module2EngineIntegrationTest.eligibilityFailsClosed`, `eligibilityFailsClosedWhenUnreachable` || [#3](https://github.com/OmarXX-alt/infs4202_testing_project/issues/3) |
| TC-APP-030 | REL-01, APP-04 | Applications | Integration | NF (reliability) | Fault injection (HTTP 500) | Engine stub returns 500 on /match | Request match score | — | Operation refused | Score 0 returned and stored | Fail | `Module2EngineIntegrationTest.matchFailsClosed` || [#3](https://github.com/OmarXX-alt/infs4202_testing_project/issues/3) |
| TC-APP-031 | APP-04, APP-07, APP-09 | Applications | Service | F | Data-flow (cache key definition and use) | Same posting, two students | Score "Java" student, then "Cooking" student | — | 70 and 0 | Both 70: the cache key ignores student skills | Fail | `Module2EngineIntegrationTest.scoreCacheDependsOnStudentSkills` || [#12](https://github.com/OmarXX-alt/infs4202_testing_project/issues/12) |
| TC-APP-032 | COMP-01, APP-01 | Applications | System (UI) | NF (compatibility) | Error guessing (browser API support) | Fresh `--reset`; Firefox or Safari | Log in as `student.amal`, open Backend Developer Intern, type 150 characters | — | Counter shown, Submit enabled | `letter.js` throws on `navigator.userAgentData.mobile`; Submit stays disabled | Fail | manual | [#2](https://github.com/OmarXX-alt/infs4202_testing_project/issues/2) |
| TC-APP-033 | APP-04 | Applications | System (UI) | F | Equivalence partitioning (ineligible student) | Fresh `--reset` | `student.yousef` (no CV) applies to Supply Chain Intern | valid letter | Every Engine reason shown | Only "You are not eligible for this posting" | Fail | manual |  |
| TC-APP-034 | USA-01, USA-06 | Applications | System (UI) | F | Error guessing over refusal branches | Fresh `--reset` | `student.amal` applies until the limit is reached; re-applies after a rejection | valid letter | Specific reason shown; letter kept | Generic "Unable to submit your application"; letter field empty | Fail | manual |  |
| TC-APP-035 | USA-05 | Applications | System (UI) | F | Requirement checklist | Fresh `--reset` | Student clicks Withdraw application; recruiter clicks Reject | — | Confirmation asked | Both run at once | Fail | manual |  |
| TC-APP-036 | ADM-01, APP-02, APP-07 | Applications | System (UI) | F | Configuration testing (change, then re-run) | Fresh `--reset`; an application page opened once | Coordinator sets threshold 70; recruiter shortlists a 62-score application without justification | threshold 60 → 70 | Refused (62 < 70) | Shortlisted; the page still says "below 60" until restart | Fail | manual |  |
| TC-APP-037 | ADM-01, REL-01 | Applications | System (UI) | F | Configuration testing | Fresh `--reset` | Coordinator sets Engine base URL to a closed port; student applies | `http://127.0.0.1:9/api/v1` | New URL used at once | Old URL still used until restart | Fail | manual |  |
| TC-APP-038 | REL-01 | Applications | System (UI) | NF (reliability) | Fault injection (Engine process stopped) | Fresh `--reset` | Stop the Engine; `student.yousef` (no CV) applies | valid letter | Refused with a clear message | Submitted with match score 0 | Fail | manual | [#3](https://github.com/OmarXX-alt/infs4202_testing_project/issues/3) |

**Summary (28/11/2026):** 42 designed test cases (23 Engine black-box, 12 Portal white-box or integration, 7 manual
system tests on a fresh `--reset`; 35 functional, 7 non-functional). 12 pass, 30 fail. 10 issues filed (#2 to #4, #6 to #9,
#11, #12, #26): the critical and major defects; the remaining failures are documented here but not reported. Every
reported defect was reproduced through the running system on a fresh `--reset` before it was filed. Automated runs: Engine suite 81 tests (29 failures), Portal
Module 2 tests 27 tests (16 failures).

## Module 3, allowance part (`TC-OFF-013` to `TC-OFF-024`)

Owner: Ibrahim Al Shouli. The offer flow (`TC-OFF-001` to `012`) is in `docs/module3-offers.md`. Requirements in
scope: OFF-05, OFF-06, OFF-07 (penalty part), REL-02. Oracle: `AllowanceOracle`, an independent implementation of the
OFF-05 formula and the `/allowance` description in `engine/openapi.yaml`; every expected total is computed by it, not
copied from the Engine. All requests send the Settings values (transport, cap, penalty rate and cap) explicitly.

First execution: 29/11/2026, macOS, Java 22, Engine 1.0.0.

| Test case ID | Requirement | Module | Level | Type | Technique | Preconditions | Steps | Test data | Expected result | Actual result | Status | Automated test | Issue |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-OFF-013 | OFF-05 | Offers | API | F | Equivalence partitioning (whole months) | Engine running | POST /allowance | 3000, 20 h; 3 months from the 1st, 1 month mid-month, February, 6 months over year end | Allowance x whole months | As expected | Pass | `AllowanceContractTest.wholeMonths` | |
| TC-OFF-014 | OFF-05 | Offers | API | F | Boundary value analysis (days) | Engine running | POST /allowance | 1 day; 30 days; 1 month + 1, + 15 days; 2 months + 29 days | Partial month = remaining days / 30 | As expected | Pass | `AllowanceContractTest.partialMonths` | |
| TC-OFF-015 | OFF-05 | Offers | API | F | Special values (month ends, leap year) | Engine running | POST /allowance | 31 Jan to 28 Feb; 31 Jan to 27 Feb; 31 Jan to 30 Mar; 30 Jan to 28 Feb; 29 Feb 2028 to 28 Mar | 31 Jan and 30 Jan to 28 Feb = 1 month (the month runs to the end of February) | 31 Jan / 30 Jan to 28 Feb = 1.03 months (3,100 instead of 3,000); other cases as expected | Fail | `AllowanceContractTest.monthEndStarts` | |
| TC-OFF-016 | OFF-05 | Offers | API, System | F | Boundary value analysis (weekly hours) | Engine running; Portal on fresh `--reset` for the system check | POST /allowance; `student.mubarak` accepts the 30-hour Sustainability Reporting offer | 10, 29, 30, 31, 40 h | Transport 300/month from 30 h | 30 h: no transport line (9,000 instead of 9,900; Portal statement 9,600 instead of 10,500) | Fail | `AllowanceContractTest.transportBoundary` | [#49](https://github.com/OmarXX-alt/infs4202_testing_project/issues/49) |
| TC-OFF-017 | OFF-05 | Offers | API | F | Boundary value analysis (cap), special values | Engine running | POST /allowance, 40 h, 3 months | 4699, 4700, 4701, 4800, 5000 at 40 h; 5000 at 20 h | Allowance + transport capped at 5,000/month | 4701, 4800, 5000 at 40 h not capped (15,003 / 15,300 / 15,900); the cap compares the allowance only | Fail | `AllowanceContractTest.capIncludesTransport` | [#45](https://github.com/OmarXX-alt/infs4202_testing_project/issues/45) |
| TC-OFF-018 | OFF-05, OFF-07 | Offers | API | F | Boundary value analysis (started weeks), cap | Engine running | POST /allowance, 3000, 40 h | late days 0, 1, 7, 8, 21, 22, 28, 29, 60 | 5% per started week, at most 20% | As expected | Pass | `AllowanceContractTest.latePenalty` | |
| TC-OFF-019 | OFF-05, ADM-01 | Offers | API | F | Decision table (transport x cap x penalty) with changed Settings values | Engine running | POST /allowance | 6 rules: transport 0 / 300 / 500, cap 4000 / 5000, rate 0 / 0.05 / 0.10, penalty cap 0.20 / 0.30 | Totals from the oracle | As expected | Pass | `AllowanceContractTest.settingsValuesAreUsed` | |
| TC-OFF-020 | OFF-05 | Offers | API | F | Special values (rounding halves) | Engine running | POST /allowance, 1 day | totals 0.005, 0.105, 0.145; 1,033.333 | Halves up: 0.01, 0.11, 0.15; 1,033.33 | 0.00, 0.10, 0.14 (halves rounded down); 1,033.33 | Fail | `AllowanceContractTest.roundingHalfUp` | |
| TC-OFF-021 | REL-02 | Offers | API | NF (reliability) | Equivalence partitioning (invalid classes), BVA | Engine running | POST /allowance | hours 9 / 41; allowance -0.01 / 5000.01; late days -1; end before start; 30 February; limits 0, 5000, 10, 40 | 400 naming the field; limits accepted | As expected | Pass | `AllowanceContractTest.invalidInputRefused`, `domainLimitsAccepted` | |
| TC-OFF-022 | REL-02 | Offers | API | NF (reliability) | Error guessing (one required field missing) | Engine running | POST /allowance | each of the 5 required fields | 400 naming the field, never 500 | monthlyAllowance, weeklyHours, lateDays missing: HTTP 500 "Unexpected error" | Fail | `AllowanceContractTest.missingRequiredField` | |
| TC-OFF-023 | OFF-05, OFF-06 | Offers | API | F | Contract check (line order) | Engine running | POST /allowance | 4500, 40 h, cap 4000, 10 late days | Lines: base, transport, cap, penalty, total | As expected | Pass | `AllowanceContractTest.lineOrder` | |
| TC-OFF-024 | OFF-06 | Offers | System (UI) | F | Use case (accept offer, read statement) | Fresh `--reset` | `student.mubarak` accepts the Sustainability Reporting offer; the coordinator opens the application | — | Every line of the statement visible to student and coordinator | Lines visible to both; content wrong at 30 h (TC-OFF-016) | Pass | manual | |

**Summary (29/11/2026):** 12 test cases (10 API black-box, 1 API plus system, 1 system; 10 functional, 2
non-functional). 7 pass, 5 fail. `AllowanceContractTest`: 60 tests, 12 failures from 5 distinct deviations. Reported:
[#49](https://github.com/OmarXX-alt/infs4202_testing_project/issues/49) (transport at 30 h); the cap deviation is the Engine cause of [#45](https://github.com/OmarXX-alt/infs4202_testing_project/issues/45). Month-end counting, rounding and the HTTP
500 on missing fields are documented here and not reported.

## Requirement to test traceability matrix

| Requirement | Test cases | Automated tests | Issues found | Covered? |
| --- | --- | --- | --- | --- |
| APP-01 | TC-APP-026 | `Module2ApplicationRulesTest` | [#2](https://github.com/OmarXX-alt/infs4202_testing_project/issues/2) | Yes |
| APP-02 | TC-APP-020, TC-APP-021 | `Module2ApplicationRulesTest` | [#6](https://github.com/OmarXX-alt/infs4202_testing_project/issues/6), [#7](https://github.com/OmarXX-alt/infs4202_testing_project/issues/7) | Yes |
| APP-03 | TC-APP-022 | `Module2ApplicationRulesTest` | [#9](https://github.com/OmarXX-alt/infs4202_testing_project/issues/9) | Yes |
| APP-04 | TC-APP-001 to 005, 010 to 012, 027, 028, 031, 033 | `EligibilityContractTest`, `MatchContractTest`, `Module2EngineIntegrationTest` | [#3](https://github.com/OmarXX-alt/infs4202_testing_project/issues/3), [#4](https://github.com/OmarXX-alt/infs4202_testing_project/issues/4), [#12](https://github.com/OmarXX-alt/infs4202_testing_project/issues/12) | Yes |
| APP-06 | TC-APP-025 | `Module2ApplicationRulesTest` | [#11](https://github.com/OmarXX-alt/infs4202_testing_project/issues/11) | Partly (withdraw path only) |
| APP-07 | TC-APP-011, TC-APP-024, TC-APP-031 | `Module2ApplicationRulesTest`, `MatchContractTest` |  | Yes |
| APP-08 | TC-APP-025 | `Module2ApplicationRulesTest` | [#11](https://github.com/OmarXX-alt/infs4202_testing_project/issues/11) | Yes |
| APP-09 | TC-APP-013 to 016, TC-APP-031 | `RankContractTest` | [#12](https://github.com/OmarXX-alt/infs4202_testing_project/issues/12), [#26](https://github.com/OmarXX-alt/infs4202_testing_project/issues/26) | Yes |
| POS-04 | TC-APP-023 | `Module2ApplicationRulesTest` | [#8](https://github.com/OmarXX-alt/infs4202_testing_project/issues/8) | Yes |
| STU-04 | TC-APP-006, TC-APP-007 | `EligibilityContractTest` |  | Yes (Engine part) |
| INT-01 | TC-INT-001 | `ScheduleContractTest` |  | Yes (Engine part) |
| INT-02 | TC-INT-001 to 003, TC-INT-006 | `ScheduleContractTest` |  | Yes (Engine part) |
| INT-03 | TC-INT-004, TC-INT-005 | `ScheduleContractTest` |  | Yes (Engine part) |
| REL-01 | TC-APP-029, TC-APP-030, TC-APP-037, TC-APP-038 | `Module2EngineIntegrationTest` | [#3](https://github.com/OmarXX-alt/infs4202_testing_project/issues/3) | Yes |
| REL-02 | TC-APP-008, 009, 016, TC-OFF-021, 022 | `EligibilityContractTest`, `RankContractTest`, `MatchContractTest` |  | Yes |
| PERF-02 | TC-APP-017 | `EnginePerformanceTest` |  | Yes |
| COMP-01 | TC-APP-032 | manual | [#2](https://github.com/OmarXX-alt/infs4202_testing_project/issues/2) | Partly (letter form) |
| USA-01, USA-05, USA-06 | TC-APP-034, TC-APP-035 | manual |  | Partly (application screens) |
| ADM-01 | TC-APP-036, TC-APP-037 | manual |  | Partly (Module 2 settings) |
| OFF-05 | TC-OFF-013 to 020, 023 | `AllowanceContractTest` | [#49](https://github.com/OmarXX-alt/infs4202_testing_project/issues/49), [#45](https://github.com/OmarXX-alt/infs4202_testing_project/issues/45) | Yes (Engine and statement) |
| OFF-06 | TC-OFF-023, TC-OFF-024 | `AllowanceContractTest`, manual | | Yes |
| OFF-07 | TC-OFF-018, TC-OFF-019 | `AllowanceContractTest` | | Partly (penalty formula; recording the date is in the offer flow) |
| APP-05, APP-10 | — | — | | Not yet |
