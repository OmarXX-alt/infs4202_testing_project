# Automated tests

One command per suite, from a fresh clone. Every test names the designed test case (`TC-...`) and the
requirement it implements in its `@DisplayName`; the test cases are in `docs/test-cases.md`.

**A failing test is a finding, not a broken test.** Expected results come from the Requirements and
`engine/openapi.yaml`; a test fails when the system violates them. Each failure is linked to a GitHub issue in
`docs/test-cases.md`.

**Known-defect tag (Portal).** Team Portal tests that fail because of a reported defect carry
`@Tag(KnownDefect.TAG)` (`known-defect`) and, when the defect was reported, name the issue in the `@DisplayName`, e.g. "(defect #6)". `portal/pom.xml`
excludes this tag by default, so `./mvnw test` and the CI "Tests" workflow stay green and fail only on unexpected
breakage. Run the defect tests on their own with `-Dgroups=known-defect -DexcludedGroups=none`. When a defect is fixed
its test passes; then remove the tag.

Prerequisites: JDK 17 or later (`java -version`). The Maven wrapper downloads Maven and the dependencies on the
first run (internet access needed; see the root README for a proxy).

| Suite | Level | Folder | Command (macOS / Linux) | Needs |
| --- | --- | --- | --- | --- |
| Portal unit and integration (vendor + team) | Unit, service, integration (white-box) | `portal/src/test` | `cd portal && ./mvnw test -Dmaven.test.failure.ignore=true` | nothing running |
| Portal, Module 2 only (passing tests) | Service, integration (white-box, WireMock) | `portal/src/test/.../Module2*` | `cd portal && ./mvnw test -Dtest='Module2*'` | nothing running |
| Portal, Module 1 only (passing tests) | Service, integration (white-box, MockMvc) | `portal/src/test/.../usr/` | `cd portal && ./mvnw test -Dtest='com/halcyon/uniplace/usr/*'` | nothing running |
| Portal, offer flow only (passing tests) | Service, integration (white-box, MockMvc, WireMock, controllable clock) | `portal/src/test/.../off/` | `cd portal && ./mvnw test -Dtest='com/halcyon/uniplace/off/*'` | nothing running |
| Portal, known-defect tests (expected to fail) | Service, integration | `portal/src/test` | `cd portal && ./mvnw test -Dgroups=known-defect -DexcludedGroups=none -Dmaven.test.failure.ignore=true` | nothing running |
| Portal, AI Assistant (passing tests) | Integration (white-box, WireMock provider stub) | `portal/src/test/.../ai/AiAssistantRequirementsTest` | `cd portal && ./mvnw test -Dtest=AiAssistantRequirementsTest` | nothing running |
| Engine contract | API (black-box) | `tests/engine-contract` | `cd tests/engine-contract && ./mvnw test` | Engine running |
| AI Assistant, repeated runs | System (real model) | `tests/ai-eval` | `AI_API_KEY=... python3 tests/ai-eval/run_eval.py --runs 5` | a provider key (see below) |

Windows: use `.\mvnw.cmd` instead of `./mvnw`, and quote properties: `.\mvnw.cmd test "-Dtest=Module2*"`,
`.\mvnw.cmd test "-Dgroups=known-defect" "-DexcludedGroups=none"`.

## Portal tests: Users and Access Control (`TC-USR`)

Team tests for Module 1 live in `portal/src/test/java/com/halcyon/uniplace/usr/` and use JUnit 5, MockMvc and Spring Security Test. A known-defect test for a defect not yet filed is named "(defect under verification, Dn)".

Nothing needs to be running: the Engine is not used, and `ErrorPageDisclosureTest` and `DocumentUploadValidationTest` start the Portal on a random local port by itself.

The offer-flow tests (TC-OFF-002, 003, 008, 009, 011, 012) live in `portal/src/test/java/com/halcyon/uniplace/off/` and run the same way with `-Dtest='com/halcyon/uniplace/off/*'`; `OfferEngineDownTest` starts WireMock in place of the Engine.

| Purpose | Command (from `portal/`, macOS / Linux) |
| --- | --- |
| Module 1 tests that must pass | `./mvnw test -Dtest='com/halcyon/uniplace/usr/*'` |
| Module 1 known-defect tests (each failure proves a defect) | `./mvnw test -Dtest='com/halcyon/uniplace/usr/*' -Dgroups=known-defect -DexcludedGroups=none -Dmaven.test.failure.ignore=true` |
| One class | `./mvnw test -Dtest=CsrfMatrixTest` |
| Whole Portal suite, as in CI | `./mvnw test -Dmaven.test.failure.ignore=true` |

Windows: use `.\mvnw.cmd` and quote every property, for example `.\mvnw.cmd test "-Dtest=com/halcyon/uniplace/usr/*" "-Dgroups=known-defect" "-DexcludedGroups=none"`. Results: `portal/target/surefire-reports/`.

| Class | Test case | Requirement | Level / view | Tests (pass + known-defect) | Defects proven | Status |
| --- | --- | --- | --- | --- | --- | --- |
| `PasswordPolicyTest` | TC-USR-002 | USR-02 | Service / white-box | 19 + 3 | #40 | Available |
| `StudentIsolationTest` | TC-USR-006 | USR-05, SEC-05 | Integration, MockMvc / gray-box | 4 + 2 | #34, D12 (under verification) | Available |
| `CsrfMatrixTest` | TC-USR-009 | SEC-02 | Integration, MockMvc / gray-box | 30 + 2 | D4 (under verification) | Available |
| `ErrorPageDisclosureTest` | TC-USR-012 | SEC-03 | Integration, embedded server with the delivered configuration / gray-box | 1 + 5 | #38 | Available |
| `PasswordStorageTest` | TC-USR-013 | SEC-01 | Integration, service and repository / white-box | 4 + 0 | | Available |
| `SeededPasswordStorageTest` | TC-USR-013 | SEC-01 | Integration, seeded context / white-box | 1 + 1 | D13 (under verification) | Available |
| `LoginIT` | TC-USR-001 | USR-01 | Integration | | | Planned |
| `LockoutIT` | TC-USR-003 | USR-03 | Integration | | | Planned |
| `LoginAttemptServiceTest` | TC-USR-004 | USR-03 | Unit | | | Planned |
| `SessionSecurityTest` | TC-USR-005 | USR-04 | Integration, MockMvc | | | Planned |
| `RecruiterIsolationTest` | TC-USR-007 | USR-05, SEC-05, POS-05 | Integration, MockMvc | | | Planned |
| `RoleRouteMatrixTest` | TC-USR-008 | USR-05, SEC-05 | Integration, MockMvc | | | Planned |
| `OutputEscapingTest` | TC-USR-010 | SEC-07 | Integration, MockMvc | | | Planned |
| `DocumentUploadValidationTest` | TC-USR-011 | STU-04, SEC-06 | Service and embedded server | | | Planned |
| `SecretHandlingTest` | TC-USR-012 | SEC-04 | Integration, MockMvc | | | Planned |
| `CoordinatorVisibilityTest`, `DeniedPageUniformityTest` | TC-USR-014 | USR-05, SEC-05 | Integration, MockMvc | | | Planned |
| `RoleIntegrityTest` | TC-USR-015 | USR-01 | Integration, MockMvc | | | Planned |

Planned class names follow the usual Surefire includes (`*Test`); classes listed as `*IT` are renamed to `*Test` when written, because Surefire does not run `*IT` classes by default.

## AI Assistant

1. **White-box, every push.** `AiAssistantRequirementsTest` (TC-AI-001 to 015) stubs the provider with WireMock and
   checks what the Portal sends (AI-03, AI-10, AI-11), how it validates the answer (AI-01, AI-06), the source shown
   (AI-07), the cache (AI-08) and the 10-second timeout (AI-05). The failing cases are tagged `known-defect`
   (#56 to #62). Run them with `-Dgroups=known-defect -DexcludedGroups=none`.
2. **Real model, repeated runs.** `tests/ai-eval/run_eval.py` (TC-AI-016 to 018) sends the Portal's own prompt, read
   from `PromptBuilder.java`, for each letter in `ai-eval/letters.json`. It repeats each letter N times and checks the
   properties written in the script before any run: structure, reference band, spread of at most 10 (AI-09),
   injection (AI-04) and personal data. The key comes from the environment and is never stored. See
   `tests/ai-eval/README.md`.

## Engine contract suite

1. Start the Engine: `java -jar engine/uniplace-engine.jar` (or `./start.sh`, which also starts the Portal).
   Check it: `curl http://127.0.0.1:8081/api/v1/health`.
2. `cd tests/engine-contract && ./mvnw test`
3. Results: `tests/engine-contract/target/surefire-reports/`.

In CI the `engine-contract` job of the Tests workflow starts the Engine jar and runs this suite on every push. Failing
tests are known contract deviations, so the job records them instead of failing: the counts per class are in the job
summary and the reports in the `engine-contract-reports` artifact.

Another Engine address: `./mvnw test -Dengine.url=http://127.0.0.1:9090/api/v1`.

| Class | Endpoint | Test cases |
| --- | --- | --- |
| `EligibilityContractTest` | `/eligibility` | TC-APP-001 to 009 |
| `MatchContractTest` | `/match` | TC-APP-010 to 012 |
| `RankContractTest` | `/rank` | TC-APP-013 to 016 |
| `ScheduleContractTest` | `/schedule/validate` | TC-INT-001 to 006 |
| `AllowanceContractTest` (oracle: `AllowanceOracle`) | `/allowance` | TC-OFF-013 to 023 |
| `EnginePerformanceTest` | all (PERF-02, p95 of 20 runs) | TC-APP-017 |

`EnginePerformanceTest` takes about a minute because ranking 200 candidates is slow.

## Coverage

`cd portal && ./mvnw test -Dmaven.test.failure.ignore=true`, then open `portal/target/site/jacoco/index.html`.

Measured coverage (JaCoCo 0.8.12, default run, known-defect tests excluded). The baseline is the vendor suite from
`docs/reverse-engineering/08-runtime-baseline.md`; the final figures come from the default run of 03/12/2026 on the branch that holds every pull request, after the
Module 1 and offer-flow automation was added (the 02/12 figures, CI run 46884184618 with 241 tests, were 70.8% lines
and 52.3% branches).

| Scope | Baseline: vendor suite, 147 tests (14/11) | Final: team and vendor tests, 279 tests (03/12) |
| --- | --- | --- |
| Lines | 57.0% (1,478 / 2,591) | **77.4%** (2,005 / 2,591) |
| Branches | 42.0% (357 / 851) | **60.8%** (517 / 851) |
| `web` package, lines / branches | 19.9% / 4.8% | 45.7% / 39.7% |
| `service` package, lines / branches | | 81.0% / 63.2% |

## Results log

| Date | Suite | Tests | Failed | Notes |
| --- | --- | --- | --- | --- |
| 24/11/2026 | Engine contract | 81 | 29 | 12 distinct contract deviations (Module 2) |
| 24/11/2026 | Portal Module 2 | 27 | 16 | 10 distinct requirement violations |
| 28/11/2026 | Portal default (`./mvnw test`) | 158 | 0 | known-defect tests excluded; CI green |
| 28/11/2026 | Portal known-defect | 16 | 16 | 14 tests linked to issues #3, #4, #6 to #9, #11, #12 |
| 29/11/2026 | Engine contract, `AllowanceContractTest` | 60 | 12 | 5 distinct deviations; #49 reported, cap = Engine cause of #45 |
| 01/12/2026 | Engine contract, `AllowanceContractTest` (re-run, local and CI) | 60 | 12 | same 5 deviations; #51 filed for the HTTP 500 on missing fields |
| 01/12/2026 | Portal Module 2 (`-Dtest='Module2*'`, known-defect included) | 43 | 19 | adds `Module2CoverageTest` (APP-05, APP-10, POS-02, INT-04, INT-05); new defects #52, #53, #54 |
| 01/12/2026 | Portal default (`./mvnw test`) | 230 | 0 | all modules merged; known-defect tests excluded |
| 01/12/2026 | Portal known-defect (all modules) | 32 | 32 | every tagged test still fails, so no reported defect is fixed yet |
| 01/12/2026 | Portal AI Assistant (`AiAssistantRequirementsTest`, known-defect included) | 26 | 15 | 7 distinct defects, #56 to #62 |
| 01/12/2026 | AI repeated runs, day 1 (`run_eval.py`, L12 to L20 x 5, nemotron free) | 45 | 3 no answer; P3 fails on 4/9 letters | #64 (AI-09); raw answers in `tests/ai-eval/runs/` |
| 01/12/2026 | AI repeated runs, baseline (`run_eval.py`, 2 runs per letter) | 4 | 0 | smoke run of the script before day 1; raw answers in `tests/ai-eval/runs/` |
| 02/12/2026 | Portal default, CI run 46884184618 (all pull requests merged, including #63) | 241 | 0 | known-defect tests excluded; coverage 70.8% lines, 52.3% branches (see Coverage) |
| 02/12/2026 | Portal known-defect (all modules, including the AI Assistant) | 47 | 47 | 32 from the module suites and 15 from `AiAssistantRequirementsTest`; no reported defect is fixed |
| 02/12/2026 | Engine contract, CI run 46884184618 (all six classes) | 141 | 42 | 41 failures and 1 error (`RankContractTest.inputBounds`: the Engine call fails on out-of-range input); 99 pass. `AllowanceContractTest` 60/12, eligibility 37/12, match 14/9, schedule 20/5, rank 7/3, performance 3/1 |
| 03/12/2026 | Portal default (`./mvnw test`), after the Module 1 and offer-flow automation | 279 | 0 | 38 new controls in `usr.RecruiterIsolationTest`, `OutputEscapingTest`, `DocumentUploadValidationTest`, `SecretHandlingTest` and the six `off.Offer*Test` classes; coverage 77.4% lines, 60.8% branches (see Coverage) |
| 03/12/2026 | Portal known-defect (`-Dgroups=known-defect -DexcludedGroups=none`) | 74 | 74 | 47 as before plus 27 new: #34 x2, #35, #36, #37, #39 x2, #67 (Module 1); #42, #43, #44, #46 x4, #47, #68, #69 x9, #70 (offer flow). 73 failures and 1 error (the AI parser test, as before); no reported defect is fixed |
