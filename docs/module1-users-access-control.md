# Module 1: Users and Access Control. Overview, Scenarios and Test Cases

| | |
|---|---|
| **Module** | Users and Access Control (priority 1, test-case prefix `TC-USR`) |
| **Governing document** | `docs/test-strategy.md`, sections 6.3, 8 and 9 |
| **Date** | 28 Nov 2026 |
| **Status** | 15 test cases designed (TC-USR-001 to 015), not yet executed. Status and Actual result stay open until each is run on a fresh `--reset` start. The authoritative case and traceability records are in `docs/test-cases.md`; this note holds the module overview, scenarios and design rationale. |

## 1. System overview for this module

### 1.1 What the module covers

Who may sign in, how long a session lives, and, most importantly, who may see or change which data. The Engine is not involved. Every check is on the Portal (Spring Boot, Thymeleaf, JPA, H2), reached through the browser or direct HTTP requests.

```mermaid
flowchart LR
    B["Browser or HTTP client<br/>Anonymous / Student / Recruiter / Coordinator"] --> F["Spring Security filter chain<br/>form login, CSRF, URL role rules, session"]
    F --> C["Controllers (web/*)"]
    C --> G["Service layer and AccessGuard<br/>ownership checks"]
    G --> D[("H2 database<br/>users, students, companies, postings,<br/>applications, documents")]
    F --> L["LoginAttemptService<br/>lockout after failures"]
```

### 1.2 Components under test

| Component | Responsibility | Source reference |
|---|---|---|
| `SecurityConfig` | Form login at `/login`, BCrypt, CSRF (exempts `/coordinator/settings/**`), 30-minute session timeout, logout, `/denied` page | `config/SecurityConfig.java:17-57` |
| `LoginAttemptService`, `PortalUserDetails` | Failed-login counter, 15-minute lock | `security/LoginAttemptService.java:14-39` |
| `UserService` | User creation, password policy (`checkPassword` vs `changePassword`) | `service/UserService.java:30-33`, `:70-80` |
| `AccessGuard` | Central ownership checks (USR-05) | `service/AccessGuard.java:12` |
| Controllers | `StudentController` (documents), `ApplicationController` (application detail), `PostingController` (posting update), `AccountController` (logout, password), `SettingsController` | `web/*` |
| `WebExceptionHandler` | `ForbiddenException` gives 403 `denied.html`; `NotFoundException` gives 404 | `web/WebExceptionHandler.java:10-23` |
| Templates | Output escaping (`th:text` vs `th:utext`) | `templates/**` |

### 1.3 Requirements in scope

| ID | Requirement (summary) |
|---|---|
| USR-01 | Three roles; every user has exactly one; username and password login |
| USR-02 | Password at least 10 characters with at least one digit; applies on Coordinator create **and** on any password change |
| USR-03 | 5 consecutive failed logins lock the account for 15 minutes |
| USR-04 | Session expires after 30 minutes of inactivity; logout invalidates the session immediately |
| USR-05 | Student sees and changes only their own data; Recruiter only their own company's; Coordinator everything; any other access returns an access-denied page and reveals nothing about the record |
| SEC-01 | Passwords stored only as salted hashes |
| SEC-02 | Every data-changing form protected against CSRF |
| SEC-03 | Error pages show no internals |
| SEC-04 | Secrets never logged; masked on screen |
| SEC-05 | Access control enforced on the server for every request |
| SEC-06 | Uploads validated on the server; file name sanitised |
| SEC-07 | All user-entered text escaped in every role's screens |
| STU-04, POS-05 | Document upload rules and recruiter edits only own-company postings (access parts only) |

### 1.4 Test accounts and environment

- Start: `./start.sh --reset` (or `.\start.cmd --reset`), Portal `127.0.0.1:8080`.
- Seeded accounts: `coordinator`, `recruiter.qtech`, `recruiter.gulfbank`, `student.amal`, `student.omar`; seeded password is published in the project README. Recruiters without an approved company: `recruiter.desertbloom` (company Desert Bloom Media, status PENDING) and `recruiter.newco` (no company), confirmed in `config/DataSeeder.java:157-158`.
- The H2 console is disabled, so lock state cannot be edited by hand. Lock timing is verified at service level with a fixed clock.
- Record per run: OS, browser and version, Java version, date.

### 1.5 What needs to be tested (summary)

1. **Authentication:** correct role routing, generic failure message, password policy on both entry points, lockout and its recovery.
2. **Session:** logout really ends the session, 30-minute idle expiry.
3. **Authorisation:** every record-level read and write, for every role, by UI and by direct URL or tampered identifier. This is the highest-risk area: the reverse-engineering run already found three read or write paths without ownership checks.
4. **Hardening:** CSRF on every form, output escaping on every screen, error pages and logs, upload validation, password storage.

### 1.6 Leads from the system analysis (unverified until reproduced twice on a fresh start)

| Lead | Behaviour to verify | Case |
|---|---|---|
| H-01 | Any recruiter can download any student document | TC-USR-007 |
| H-02 | Application detail has no ownership guard | TC-USR-006, 007 |
| H-03 | Any recruiter can update any company's posting | TC-USR-007 |
| H-04 | Settings POSTs accepted without CSRF token | TC-USR-009 |
| H-05 | Custom logout may not invalidate the session | TC-USR-005 |
| H-06 | Company name rendered unescaped (`th:utext`) | TC-USR-010 |
| H-10 | Change-password skips the digit rule | TC-USR-002 |
| N-05 | "Not found" vs "denied" may reveal that a record exists | TC-USR-006, 014 |
| H-07 | Secret setting values written to the application log | TC-USR-012 |
| H-08 | Error responses expose stack traces and exception details (`server.error.include-*` set to always) | TC-USR-012 |
| N-07 | Seeded accounts share one stored hash: the seeded password is encoded once and reused for every seeded user (`config/DataSeeder.java:138`), so the salt is not unique per account | TC-USR-013 |

## 2. Test scenarios

A scenario states *what* is tested; each test case below states *how*.

| ID | Scenario | Requirement | Risk | Test cases |
|---|---|---|---|---|
| S1 | A valid user signs in and lands in the role's own area; an invalid attempt reveals nothing | USR-01 | Medium | TC-USR-001 |
| S2 | Weak passwords are refused when a user is created and when it is changed | USR-02 | Medium | TC-USR-002 |
| S3 | Repeated failures lock the account, correct credentials are refused while locked, and the lock ends after 15 minutes | USR-03 | High | TC-USR-003, 004 |
| S4 | Logout ends the session at once; an idle session expires after 30 minutes | USR-04 | High | TC-USR-005 |
| S5 | A student cannot read or change another student's data | USR-05, SEC-05 | Critical | TC-USR-006 |
| S6 | A recruiter cannot read or change data of another company or of students outside their postings | USR-05, SEC-05, POS-05 | Critical | TC-USR-007 |
| S7 | Every route enforces the role and ownership rules on the server | USR-05, SEC-05 | Critical | TC-USR-008 |
| S8 | Every data-changing request without a valid token is refused | SEC-02 | High | TC-USR-009 |
| S9 | Text entered by one role is displayed escaped to all roles | SEC-07 | High | TC-USR-010 |
| S10 | Uploads, error pages, logs and stored passwords expose nothing | SEC-01, 03, 04, 06; STU-04 | High | TC-USR-011, 012, 013 |
| S11 | Coordinator sees everything; the denied page is uniform | USR-05, SEC-05 | Medium | TC-USR-014 |
| S12 | Every user holds exactly one role, and the role cannot be set or changed through a tampered request | USR-01 | Medium | TC-USR-015 |

## 3. Test case matrix

Classification in the *Level* column: level / view (black-box, white-box, gray-box) / type (functional or non-functional). Passwords in the data column refer to the seeded password.

| Test case ID | Requirement | Module | Level | Technique | Preconditions | Steps | Test data | Expected result | Actual result | Status | Automated test | Issue |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| TC-USR-001 | USR-01 | Users and Access Control | System / black-box / functional | Equivalence partitioning (valid and invalid credential classes) | Fresh `--reset`; Portal running | 1. Open `/login`.<br>2. Sign in as `coordinator`, note landing page and menu; sign out.<br>3. Repeat for `recruiter.qtech` and `student.amal`.<br>4. Attempt sign-in with a wrong password for an existing user, an unknown username, and empty fields.<br>5. Compare the messages. | Seeded accounts and password; wrong password `Wrong123!`; unknown user `nobody.x` | Each user lands on the page and menu of exactly one role. All three failure cases show the same generic message and no session is created; the message does not reveal whether the username exists. | | Not run | `LoginIT#validAndInvalidLogin` (planned) | |
| TC-USR-002 | USR-02 | Users and Access Control | System / black-box / functional | Boundary value analysis, decision table (length x digit) | Signed in as `coordinator` (create) and as a student (change) | 1. As coordinator, create a user with each password in the data column.<br>2. As the new user (or `student.amal`), change the password to each value.<br>3. Record accept or refuse for each path. | 9 chars with digit `Abcdefg12`; 10 chars no digit `Abcdefghij`; 10 chars with digit `Abcdefgh12`; 11 chars with digit; empty | Values 1, 2 and 5 are refused on both paths with a clear message; values 3 and 4 are accepted on both paths. | | Not run | `UserServiceTest#passwordPolicy` (parameterised, both `create` and `changePassword`) | |
| TC-USR-003 | USR-03 | Users and Access Control | System / black-box / functional | State transition testing (Active, Counting, Locked) | Fresh `--reset`; account `student.omar` untouched | 1. Enter a wrong password 4 times, then the correct one: sign-in must succeed; sign out.<br>2. Enter a wrong password 5 times in a row.<br>3. Enter the correct password.<br>4. Check the message and that no session exists. | Wrong password `Wrong123!`; correct seeded password | Step 1 succeeds and resets the counter. After the 5th consecutive failure the account is locked; the correct password is refused with a lock message (whether that message may differ from the generic one is clarification C-10). | | Not run | `LockoutIT#fiveFailuresLock` (planned) | |
| TC-USR-004 | USR-03 | Users and Access Control | Unit / white-box / functional | Basis-path and branch coverage on `LoginAttemptService`; boundary values on time | Test with a fixed, controllable `Clock` (Asia/Qatar) | 1. Record 4 failures: account not locked.<br>2. Record the 5th: `lockedUntil` = now + 15 min.<br>3. Advance the clock to +14:59: still locked. Advance to +15:00: check state.<br>4. After success or expiry, check the counter resets.<br>5. Confirm all branches of `recordFailure` and `isLocked` are executed. | Failures 4 and 5; offsets +14:59, +15:00, +15:01 | Locked for the full 15 minutes; unlocked from 15:00 at the latest; counter reset after success. Branch coverage of `LoginAttemptService` at or above 80%. Behaviour at exactly 15:00 is recorded against clarification C-08. | | Not run | `LoginAttemptServiceTest` (planned) | |
| TC-USR-005 | USR-04 | Users and Access Control | System / gray-box / functional | Session replay; boundary on idle time | Signed in as `student.amal`; browser developer tools or curl available | 1. Copy the `JSESSIONID` value.<br>2. Click the UI logout (`/account/logout`).<br>3. Replay the old cookie against `/applications`.<br>4. Repeat with the framework `/logout`.<br>5. Verify the configured timeout is 30 minutes and, in a service-level test, that a session idle for 29 and 31 minutes is valid and expired respectively. | Old session cookie; idle times 29, 30, 31 min | Replayed request is redirected to `/login` (not 200) after either logout. Session valid at 29 minutes idle, expired at 31. | | Not run | `SessionSecurityTest#logoutInvalidatesSession`, `#timeoutIs30Minutes` (planned) | |
| TC-USR-006 | USR-05, SEC-05 | Users and Access Control | System / gray-box / functional | Equivalence partitioning (own, other, nonexistent identifier); special values | Two sessions: `student.amal` and `student.omar`; record identifiers of omar's application, document, offer | 1. As amal, request omar's application detail, document, offer, interview and notification by ID.<br>2. As amal, POST withdraw or edit on omar's application.<br>3. Request an identifier that does not exist.<br>4. Compare response code, page and body of cases 1 and 3.<br>5. Confirm amal's own list pages show only amal's records. | omar's record IDs; nonexistent ID `999999` | Every access to another student's record returns the access-denied page (403) with no data of that record; no change is made. The response for an existing foreign record is indistinguishable from the denied page (if they differ, record the result against clarification C-04). | | Not run | `StudentIsolationTest` (planned, MockMvc) | |
| TC-USR-007 | USR-05, SEC-05, POS-05 | Users and Access Control | System / gray-box / functional | Equivalence partitioning (own company, other company, no company); decision table | Sessions: `recruiter.qtech`, `recruiter.gulfbank`, `recruiter.desertbloom` (pending company), `recruiter.newco` (no company), `coordinator`; one posting each of qtech and gulfbank with an applicant | 1. As qtech, request the candidate list, an application detail and a student's document for a gulfbank posting.<br>2. As qtech, submit an update to a gulfbank posting.<br>3. As qtech, download the document of a student who did not apply to any qtech posting.<br>4. Repeat 1 to 3 as `recruiter.desertbloom` and as `recruiter.newco`.<br>5. Repeat the same actions on qtech's own records and as coordinator (control). | Seeded postings and documents; IDs from each session | All cross-company and no-company accesses return the denied page and change nothing. Own-company and coordinator accesses succeed. | | Not run | `RecruiterIsolationTest` (planned) | |
| TC-USR-008 | USR-05, SEC-05 | Users and Access Control | Integration (web slice) / white-box / non-functional (security) | Decision table (route x principal); parameterised test | Spring Boot test context with MockMvc and Spring Security Test; route list from the controller inventory | 1. Build a table of every route (method and path) with its permitted principals per USR-05.<br>2. Execute each route as anonymous, student (own record), student (other record), recruiter (own company), recruiter (other company), recruiter with pending company, recruiter without company, coordinator.<br>3. Compare the status with the expected value from the table.<br>4. Report web-package branch coverage before and after. | All routes in `05-security.md` authorisation matrix; principals above | Anonymous gets a redirect to login; unauthorised principals get 403 denied; authorised principals get 200 or a redirect to the expected page. Any deviation is a defect. | | Not run | `RoleRouteMatrixTest` (planned) | |
| TC-USR-009 | SEC-02 | Users and Access Control | System / gray-box / non-functional (security) | Special-value testing (missing, empty, invalid token) | Signed-in session for each role; list of every data-changing form | 1. For every POST form (apply, withdraw, upload, password change, posting create and update, offer actions, coordinator actions, settings, logout), capture the request.<br>2. Resend it without `_csrf`, then with a wrong value.<br>3. Include the login form.<br>4. Check the state in the application afterwards. | Captured requests; tokens `` and `invalid` | Every request is refused (403) and nothing changes. `/coordinator/settings/**` is not an exception. | | Not run | `CsrfMatrixTest` (planned) | |
| TC-USR-010 | SEC-07 | Users and Access Control | System / black-box / non-functional (security) | Special-value testing (markup and script payloads); equivalence partitioning by output field | Fresh `--reset`; a student, a recruiter and the coordinator signed in on separate sessions | 1. Enter each payload in company name, posting title and description, student name, letter, location and override justification, and a notification-producing action.<br>2. View every screen that shows those fields in all three roles, including list pages and the outbox.<br>3. Inspect the page source and watch for script execution.<br>4. Reset the data afterwards. | `<img src=x onerror=alert(1)>`, `"><script>alert(2)</script>`, `<b>x</b>`, `=1+1` | Payloads are shown as plain text in every role; no script runs and the HTML source contains escaped characters only. | | Not run | `OutputEscapingTest` (planned) | |
| TC-USR-011 | STU-04, SEC-06 | Users and Access Control | System / black-box / functional | Boundary value analysis (file size); equivalence partitioning (file type, file name); special values | Fresh `--reset`; signed in as `student.amal`; test files prepared: valid PDFs padded to exact byte sizes, a plain-text file renamed `cv.pdf`; curl available to set the multipart file name | 1. Upload a CV of each size in the data column; record accept or refuse and the message.<br>2. Upload a transcript (issue date today) of each size in the data column.<br>3. Upload the renamed text file as CV and as transcript.<br>4. With curl, upload a valid PDF whose multipart file name contains path and markup characters.<br>5. Upload with no file selected.<br>6. Upload a second valid CV.<br>7. After each step, check the document list and the stored file name shown to the student and to the coordinator. | CV: 2,000,000 B; 2,097,152 B; 2,097,153 B. Transcript: 5,000,000 B; 5,242,880 B; 5,242,881 B; 7,340,032 B (7 MB). Renamed `notes.txt` as `cv.pdf`. File names `../../evil.pdf`, `..\..\evil.pdf`, `<b>cv</b>.pdf`, `cv.pdf%00.exe` | CV at or below 2 MB and transcript at or below 5 MB are accepted; the 2,097,153 B CV and transcripts of 5,242,881 B or more are refused with a clear size message and nothing is stored. Values between the decimal and binary limits follow clarification C-09. The renamed text file is refused as not a PDF. Stored and displayed names contain no path segments or markup; no file is written outside the upload directory. A missing file is refused with a clear message. The second CV replaces the first (one CV listed). Every refusal is a normal page, not an error page. | | Not run | `DocumentUploadValidationTest` (planned, service level and MockMvc multipart) | |
| TC-USR-012 | SEC-03, SEC-04 | Users and Access Control | System / gray-box / non-functional (security) | Error guessing (forced faults); canary-value testing | Fresh `--reset`; Portal console output captured to a file from start; `coordinator` session; no real keys used and **Test AI** not pressed | 1. Force error responses: request `/applications/abc`; request `/postings/999999`; POST `/coordinator/users` with `role=ADMIN`; upload a 7 MB transcript (above the multipart limit); request `/error` directly.<br>2. For each response, inspect status, rendered page and HTML source.<br>3. On `/coordinator/settings`, set the AI API key and SMTP password to the canary values; save.<br>4. Reload settings; inspect the fields and the HTML source.<br>5. Open the audit log page.<br>6. Search the captured log output and `logs/` for each canary value.<br>7. Clear both settings; reset afterwards. | Canaries `CANARY-AIKEY-7f3k9q` and `CANARY-SMTP-q2w8x4`; search strings `Exception`, `java.`, `org.springframework`, `at com.`, `SQL`, `trace` | No error response shows a stack trace, exception or class name, SQL or file path; each shows a generic error or denied page with a status. Neither canary appears in full in any log line, page, page source or audit entry; secrets are shown masked only. | | Not run | `ErrorPageDisclosureTest`, `SecretMaskingTest` (planned, MockMvc with log capture) | |
| TC-USR-013 | SEC-01 | Users and Access Control | Integration (service and repository) / white-box / non-functional (security) | Statement and branch review of `UserService.create`, `changePassword` and `DataSeeder`; comparison of stored values | Spring Boot test context with the test database; access to `UserRepository` and `PasswordEncoder` | 1. Create two users through `UserService.create` with the same password.<br>2. Read both stored password values.<br>3. Change one user's password through `changePassword`; read the new value.<br>4. Run the seeder and read the stored values of `coordinator`, `recruiter.qtech` and `student.amal`.<br>5. Review the `User` entity and the service code for any other field, log statement or object that holds the plain password. | Password `Abcdefgh12` for both users; new password `Zyxwvuts98`; seeded password | Every stored value is a salted hash (BCrypt format, `$2a$`, `$2b$` or `$2y$` prefix), never the plain password or a substring of it. Two accounts with the same password have different stored values, including seeded accounts. A changed password gets a new salted hash. No other field or log holds the plain password. | | Not run | `PasswordStorageTest` (planned) | |
| TC-USR-014 | USR-05, SEC-05 | Users and Access Control | System / black-box / functional | Equivalence partitioning (record type x owner); comparison of denied responses | Fresh `--reset`; sessions `coordinator`, `student.amal`, `recruiter.qtech`, `recruiter.newco`; record IDs collected for each type from at least two owners | 1. As coordinator, open every list (students, companies including pending, users, applications filtered by each company and state, offers, outbox, audit, reports, postings) and compare the counts with the seed data in the README.<br>2. As coordinator, open one detail of each record type owned by different students and companies, and download one document of each student.<br>3. Collect the denied responses: student to `/coordinator/users`; student to another student's application; recruiter to `/student/profile`; `recruiter.qtech` to a gulfbank posting edit; `recruiter.newco` to a candidate list; recruiter to another company's student document.<br>4. Compare status, title, visible text and HTML source of all denied responses (ignoring the CSRF token). | Seeded records; IDs from each session | The coordinator receives every list in full and every detail and document with 200, never the denied page. Every denied response has status 403 and the same page; none contains a name, title, company, identifier or other data of the requested record. | | Not run | `CoordinatorVisibilityTest`, `DeniedPageUniformityTest` (planned) | |
| TC-USR-015 | USR-01 | Users and Access Control | System / black-box / functional | Equivalence partitioning (valid, invalid and duplicate role values); special-value testing (tampered parameters) | Fresh `--reset`; `coordinator`, `student.amal` and `recruiter.qtech` sessions; browser developer tools or curl to edit form requests | 1. As coordinator, create recruiter `qa.role.r1` and coordinator `qa.role.c1` through the UI; sign in as each and note landing page and menu.<br>2. Resend the create request with each tampered role value in the data column.<br>3. As `student.amal`, submit the profile form and the password-change form with an added `role=COORDINATOR` parameter; as `recruiter.qtech`, do the same on the posting form.<br>4. Sign out and in again as each tampered user; open `/coordinator/users`.<br>5. As coordinator, check the users list. | Valid password `Abcdefgh12`; role values `ADMIN`, `coordinator` (lower case), empty, `STUDENT`, and two values `RECRUITER` and `COORDINATOR` in one request | Valid creations give users with exactly one role, landing in that role's area only. Invalid, empty and duplicate role values are refused with a clear message, create no account and show no internal details; `STUDENT` is refused on this form. Extra role parameters on other forms are ignored; no existing user's role changes and `/coordinator/users` stays denied to them. Every user in the list shows exactly one role. | | Not run | `RoleIntegrityTest` (planned) | |

## 4. Classification check

Mix against the standard in `docs/test-strategy.md` section 9 (at least 6 black-box functional, 3 white-box, 3 non-functional, 1 gray-box):

| Class | Required | Cases | Count |
|---|---|---|---|
| Black-box functional | 6 | TC-USR-001, 002, 003, 011, 014, 015 | 6 |
| White-box | 3 | TC-USR-004, 008, 013 | 3 |
| Non-functional | 3 | TC-USR-008, 009, 010, 012, 013 | 5 |
| Gray-box | 1 | TC-USR-005, 006, 007, 009, 012 | 5 |

USR-05, the requirement behind the module's Critical rating, is covered by more than two techniques: equivalence partitioning (006, 007, 014), a route x principal decision table (008) and gray-box identifier tampering (006, 007).

**Design notes for 011 to 015**

- TC-USR-011 tests sizes on both sides of the decimal (2,000,000 B) and binary (2,097,152 B) reading of "2 MB", because the Requirements do not define the unit (clarification C-09). It also includes a 7 MB transcript, which is larger than the Portal's multipart request limit, to check that an oversized upload is refused as a normal validation message rather than an error page.
- TC-USR-012 uses canary values so that a leak can be found by a plain text search of the log and the page source, without real secrets.
- TC-USR-013 compares stored values for two accounts with the same password. Different values are the expected result, because a salted hash uses a separate salt for each stored password. This is also what tests lead N-07.
- TC-USR-014 is the positive counterpart of 006 and 007 (the coordinator must see everything). It also checks the "reveals nothing" clause of USR-05 across every kind of denial.
- TC-USR-015 targets the one form that takes a role as input (`POST /coordinator/users`) and checks that other forms ignore an injected role.

## 5. Traceability

The current requirement-to-test traceability matrix is kept in `docs/test-cases.md`. Summary for this module: USR-01 to USR-05, SEC-01 to SEC-07, STU-04 (upload rules) and POS-05 (ownership rule) each trace to at least one designed case. None has been executed yet.

## 6. Execution order and notes

1. **Highest risk first:** TC-USR-006, 007, 008, 014, then 005, 009, 010, 012, then 011, 013, 015, then 001 to 004.
2. Use a fresh `--reset` before every confirmation run. Destructive cases (003, 010, 011, 012, 015) get their own reset.
3. A candidate defect becomes an issue only after a second engineer reproduces it from the written steps. Quote the requirement ID; describe dates relatively.
4. Expected results come from the requirements, never from observed behaviour.

## 7. Change log

| Version | Date | Change | Reason |
|---|---|---|---|
| 1.0 | 28 Nov 2026 | Overview, 11 scenarios, 10 designed cases, 5-case backlog | Module 1 test design |
| 1.1 | 28 Nov 2026 | TC-USR-011 to 015 written in full; scenario S12 split from S11; classification check and design notes added; recruiter usernames confirmed from seed data; leads H-07, H-08 and N-07 mapped; case and traceability records moved to `docs/test-cases.md` | Complete the module design to the section 9 standard |
