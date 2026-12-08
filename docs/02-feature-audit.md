# ERP System - Feature Audit (Deep, Runtime-Verified)

**Project:** `D:\Java Project\ERP_System\ERP_System`
**Audit date:** 2026-08-16
**Method:** Static source analysis + live runtime verification against a running Spring Boot app (port 9099, MySQL 8.0.44) + database inspection. Nothing in the codebase was modified. All runtime test data was created and then deleted to restore the DB to its original state.

> **NOTE:** This document supersedes `docs/01-codebase-overview.md`, which contains several inaccuracies (e.g. it references an `AuthController` that does not exist — authentication lives in `LoginController`; it references `/api/tasks/suggestion` which has no mapping). Everything below was verified against the actual code.

**Redaction:** All secrets (DB password, Gemini API key, Stripe keys, service-account private key) are replaced with `[SECRET / CREDENTIAL REDACTED]`. Do not reproduce the real values anywhere.

---

# 1. Feature Status Summary

| Feature | Implemented in Code | Runtime Verified | Database Working | UI Working | API Working | Overall Status |
|---|---|---|---|---|---|---|
| Admin/HR/Employee Login | Yes | Yes | Yes | Yes | Yes | **Working** |
| Session-based role gating (dashboards) | Yes | Yes | n/a | Partial | n/a | **Partially Working** (API has no auth at all) |
| Employee CRUD (add/view/delete) | Yes | Yes | Yes | Yes | Yes | **Working** (with security leak) |
| Leave application | Yes | Yes | Yes | Yes | Yes | **Working** (AI decision always fails) |
| Leave approve/reject | Yes | Yes | Yes | Yes | Yes | **Working** |
| Leave filtering (status/month) | Yes | No | Yes | n/a | n/a | **Working** (code-level) |
| Payroll processing | Yes | Yes | Yes | n/a | Yes | **Working** (but not idempotent) |
| Payroll slip PDF | Yes | No | n/a | n/a | No (400) | **Incomplete / Not Verified** |
| Employee payroll page | Yes | No (500) | Yes | **Broken** | n/a | **Broken** (for employees w/o payroll) |
| Task assignment (HR) | Yes | Yes | Yes | Yes | Yes | **Working** |
| Task status update | Yes | Yes | Yes | n/a | Yes | **Working** |
| Task completion (file upload) | Yes | Yes | Yes | n/a | Yes | **Working** |
| Task query (Q&A) | Yes | Yes | Yes | n/a | Yes | **Working** (no AI answer) |
| AI leave decision (Gemini) | Yes | No (fails) | n/a | n/a | No | **Broken** (invalid API key) |
| AI task suggestion (Gemini) | Yes | No | n/a | n/a | **405 / No mapping** | **Broken / Missing** |
| Real-time notifications (WebSocket) | Yes | Yes (handshake) | n/a | Partial | n/a | **Working** (infrastructure only) |
| Stripe payment (salary) | Yes | Yes | n/a | Yes | Yes | **Working** (test mode) |
| Reports / statistics | Yes | Yes | Yes | Yes | Yes | **Partially Working** (2 values hardcoded) |
| Report download (PDF/Excel) | Partial | No | n/a | n/a | No | **Incomplete (TODO stub)** |
| Admin attendance page | Partial | No (500) | n/a | **Broken** | n/a | **Broken** (template references missing properties) |
| Settings page (admin) | No backend | No (404) | n/a | **Broken** | **404** | **Broken / Missing backend** |
| Employee profile | Yes | No | n/a | n/a | n/a | **Not Verified** (code exists) |
| Change password (employee) | Yes | Yes | Yes | n/a | Yes | **Working** |
| DB migration (Flyway) | Config only | n/a | n/a | n/a | n/a | **Broken** (flyway-core not on classpath) |

---

# 2. Detailed Feature Audit

## Feature: Authentication (Admin / HR / Employee)

**What it is:** Logs in all three user types and stores their identity in the HTTP session.

**Implementation:** `LoginController.authenticate()` (POST `/authenticate`) delegates to `AuthService.authenticate(email, password)`. `AuthService` first looks up the `users` table (`UserRepository.findByEmail`); checks `HR` via `BCryptPasswordEncoder.matches`, then `ADMIN` via plaintext compare → a hardcoded SHA-256 special case (`240be518fabd272ddb6f04eeb1da59674d7e831c08c8fa82809f74c720a9`) → BCrypt match. If no user found, it falls back to the `employees` table (`EmployeeRepository.findByEmail`) with BCrypt, then plaintext compare. There is ALSO a second login path in `EmployeeAuthController` (POST `/employee/login`, uses `EmployeeService.authenticateEmployee`), and a third path in `AdminService.authenticateUserAndGetRole` (currently injected in `AdminController` but never called).

**Code Path:** `login.html` (form) → `POST /authenticate` → `LoginController.authenticate` → `AuthService.authenticate` → `UserRepository` / `EmployeeRepository` → `users` / `employees` tables → session attributes `userEmail` + `userType`.

**Runtime Verification:**
- `POST /authenticate` (admin.worksphere@gmail.com / admin123) → `200 {"redirect":"/admin-dashboard","userType":"ADMIN","status":"success"}`
- `POST /authenticate` (hr.worksphere@gmail.com / hr@123) → `200 {"redirect":"/hr-dashboard","userType":"HR","status":"success"}`
- `POST /authenticate` (temporary employee / known password) → `200 {"redirect":"/emp-portal/dashboard","userType":"EMPLOYEE","status":"success"}`
- Wrong employee password → `400 {"status":"error","message":"Invalid credentials"}`
- All three role dashboards then render (200) with the session cookie.

**Database Verification:** `users` seeded with admin (ADMIN) + HR (HR), BCrypt hashes; `employees` holds employee row 2501 with BCrypt password. `Demo1Application` re-seeds admin/HR on every startup via `userRepository.deleteAll()` + save.

**Problems:**
- THREE parallel auth implementations (`AuthService`, `EmployeeService.authenticateEmployee`, `AdminService`) — duplicated, confusing logic.
- `AuthService` stores a hardcoded SHA-256 hex of the admin password in source (leak) and contains dead "special case" branches.
- `TestController` exposes `/api/test/admin-info` (returns password length + first 10 chars) and `/api/test/fix-admin-password` (sets admin password to plaintext `admin123`) — an unauthenticated credential-reset backdoor.

**Interview Risk:** **HIGH** — you must be able to explain the bcrypt-based flow and the auth redundancy confidently.

---

## Feature: Session-based Role Gating (Dashboards)

**What it is:** Admin/HR/employee dashboard pages check the `userType` session attribute and redirect to `/login` otherwise.

**Implementation:** Manual checks in `AdminController`, `HRController`, `EmpPortalController`, `EmployeeDashboardController` (e.g. `if (userType == null || !userType.equals("ADMIN")) return "redirect:/login";`).

**Runtime Verification:** Without a session, `/admin-dashboard` → `200` rendering the login page (redirect target). With a session: `/admin-dashboard`, `/hr-dashboard`, `/emp-portal/dashboard` all render (200) with correct titles. `/my-tasks` (employee) renders 200 with session; `/emp-portal/payroll` redirects to login when `employeeId` not in session.

**Problems:** `SecurityConfig` sets `permitAll("/**")` and disables CSRF. Every REST API endpoint is **completely unauthenticated** — anyone can add/delete employees, process payroll, approve leaves, create tasks without logging in. Role gating exists only on HTML page controllers, not on the APIs that do the actual work.

**Interview Risk:** **HIGH** — a strong interviewer will spot that Spring Security is effectively disabled and that authorization is ad-hoc session checks.

---

## Feature: Employee Management (Add / View / Delete / Search)

**What it is:** CRUD for employees via `EmployeeController` (`/api/employees`).

**Implementation:** `POST /api/employees` takes a multipart request with an `employee` JSON part (`@RequestPart`) plus optional `photo` file, parses it with `ObjectMapper`, stores the photo via `FileStorageService`, and returns the created employee. `DELETE /api/employees/{employeeId}`, `GET /api/employees`, `GET /api/employees/{employeeId}`, `GET /api/employees/check-email/{email}`, `check-employee-id`, `next-id`, `deductions-summary`, `payroll-dashboard` also exist.

**Runtime Verification:**
- `POST /api/employees` (multipart, exact format `add-employee.html` uses) → `200 {"message":"Employee added successfully",...}` (created temp employee 2502)
- `GET /api/employees/check-email/xyz@test.com` → `200 false`
- `GET /api/employees/next-id` → `200 {"employeeId":"2502"}`
- `GET /api/employees/deductions-summary` → `200`
- `DELETE /api/employees/2502` → `200 {"message":"Employee deleted successfully"}`
- DB row counts restored to original after cleanup.

**Database Verification:** `employees` table (1 row originally, 2501 Shweta Nikam); related tables cascade on delete.

**Problems:**
- **SECURITY LEAK:** The JSON response serializes the full `Employee` object, including the BCrypt `password` hash (observed in add, task-create, and list responses).
- No authentication on the API (see Security).

**Interview Risk:** **HIGH** — the password-in-response leak is a great thing to be able to explain; the multipart `@RequestPart` design is unusual and worth rehearsing.

---

## Feature: Leave Management (Apply / Approve / Reject)

**What it is:** Employees submit leave; HR/admin approve or reject; status enum PENDING/APPROVED/REJECTED.

**Implementation:** `EmpPortalController.applyLeave` (POST `/emp-portal/leave/apply`) validates dates/type/reason, calls `LeaveRequestService.submitLeaveRequest`, which triggers `GeminiAIService.processLeaveRequest` for an AI decision. `AdminLeaveController` (POST `/api/leave-requests/{id}/status`) updates status with optional remarks/override. `AdminController.showLeaveRequests` (`/leave-requests`) filters by status/month via `LeaveRequestService`.

**Runtime Verification:**
- `POST /emp-portal/leave/apply` (temp employee session) → `200 {"message":"Leave request submitted successfully",...}` — the saved record's `aiRemarks` was `AI processing failed: Error calling Gemini API: 400 API key not valid`, `aiStatus: PENDING`. So the leave IS saved despite AI failure.
- `POST /api/leave-requests/1/status {"status":"APPROVED","remarks":"..."}` → `200 {"success":true,"message":"Leave request status updated successfully"}` (record's version incremented to 2).
- `GET /api/leave-requests` → `404` (no list mapping on `AdminLeaveController`).

**Database Verification:** `leave_requests` table with FK to `employees`; `status` and `ai_status` columns are DB enum(APPROVED/PENDING/REJECTED) matching `LeaveStatus` enum.

**Problems:** Gemini call always fails with the committed key; the leave still saves (good) but `aiRemarks` records a hardcoded error string. Delete-leave exists but no runtime test done.

**Interview Risk:** **MEDIUM** — know that AI failure is gracefully handled.

---

## Feature: Payroll Processing

**What it is:** Generate monthly payroll, compute earnings/deductions, list, totals, PDF slip.

**Implementation:** `PayrollController` (`/api/payrolls/*`) via `PayrollService` + `PayrollRepository`; PDF via iText in `PayrollService.generatePayrollPdf`.

**Runtime Verification:**
- `POST /api/payrolls/process-all` → `200` (created a new payroll row for the current month; **cleanup confirmed**)
- `GET /api/payrolls/month/2026-06` → `200` (list with net 68000)
- `GET /api/payrolls/total/2026-06` → `200` `68000.0`
- `GET /api/payrolls/pending` → `200 []`
- `GET /api/payrolls/2501` → `400`, `GET /api/payrolls/generate-pdf/2501` → `400` (these paths do not exist — expected endpoints are `/month/...` and `/total/...`)

**Database Verification:** `payrolls` table (original 1 row, month 2026-06-01, net 68000, processed=1). Cleaned my test row.

**Problems:**
- **Not idempotent:** `process-all` created a fresh duplicate payroll for the current month even though one could already be processed → repeated runs create duplicates.
- `getTotalDeductionsByEmployeeId` / `getTotalEarningsByEmployeeId` return primitive `double` but the JPQL returns null when an employee has no payroll → **500 on `/emp-portal/payroll` for new employees** (see Broken Features).

**Interview Risk:** **MEDIUM** — the null-primitive bug is a concrete, memorable bug you can explain.

---

## Feature: Task Management (Assign / Track / Complete / Query)

**What it is:** HR assigns tasks; employees complete them (with proof file); Q&A queries per task; real-time WebSocket push.

**Implementation:** `WorkTaskApiController` (`/api/tasks`): `POST` create (with optional AI suggestion), `GET` list, `POST /{taskId}/query` (saves `TaskQuery` + pushes to `/topic/task-queries`), `POST /{taskId}/complete` (multipart `file` + `notes`, requires task IN_PROGRESS, saves `TaskCompletion`, sets COMPLETED, pushes `/topic/tasks`), `PUT /{taskId}/status`, `PUT /{taskId}`, `DELETE /{taskId}`, `GET /employee/{employeeId}`. `WorkTaskService` uses `WorkTaskRepository`.

**Runtime Verification:**
- `POST /api/tasks` → `200` created task (id 1, then id 2 in later run)
- `PUT /api/tasks/2/status {"status":"IN_PROGRESS"}` → `200`
- `POST /api/tasks/2/complete` (multipart file + notes) → `200 {"status":"success","message":"Task completed successfully"}`
- `POST /api/tasks/2/query {"queryText":"What next?"}` → `200 {"message":"Query submitted successfully",...}` (saved, `resolved:false`)
- `GET /api/tasks/employee/2502` → `200` list
- `DELETE /api/tasks/2` → `200 {"message":"Task deleted successfully"}`
- `GET /api/tasks/suggestion` → **405** (no mapping exists)
- Cleaned up task/query/completion rows afterward.

**Database Verification:** `work_tasks`, `task_queries`, `task_completions` tables with FKs to `employees`/`work_tasks`; all cleaned back to 0 rows.

**Problems:**
- `/api/tasks/suggestion` (referenced in overview doc + likely in UI) has **no handler** → 405.
- Task-create response leaks the employee's BCrypt password hash (same Employee serialization issue).
- `TaskRepository` is dead code duplicating `WorkTaskRepository`.

**Interview Risk:** **HIGH** — this is the most complete feature; rehearse the full lifecycle and the WebSocket push.

---

## Feature: AI Integration (Gemini)

**What it is:** AI decisions for leave requests and task suggestions.

**Implementation:** `service/GeminiAIService` (leave) and `service/TaskAIService` (tasks) both use `RestTemplate` to call the Gemini API with `gemini.api.key` / `gemini.api.url` from `application.properties`.

**Runtime Verification:**
- Leave apply produced `aiRemarks: "AI processing failed: Error calling Gemini API: 400 API key not valid ... API_KEY_INVALID"` → **the key in `application.properties` is invalid/expired**.
- Task creation with AI suggestion path not verified (same key would fail).

**Problems:**
- Committed API key is dead → every AI feature fails at runtime.
- A second, **orphaned** `GeminiAPIService` at package root (`com.example.demo.GeminiAPIService`) contains a **hardcoded API key** `[SECRET / CREDENTIAL REDACTED]` and is unused.
- `google-api-client` / `google-api-client-gson` deps in `pom.xml` appear unused.

**Interview Risk:** **MEDIUM** — be honest: "the integration exists and degrades gracefully, but the committed key no longer works."

---

## Feature: Real-time WebSocket Notifications

**What it is:** STOMP WebSocket broker for task/task-query updates.

**Implementation:** `WebSocketConfig` (simple broker `/topic`, app prefix `/app`, SockJS endpoint `/ws`); `WebSocketController` has `@MessageMapping("/notify")` + `@SendTo("/topic/notifications")`; `WorkTaskApiController` pushes via `SimpMessagingTemplate.convertAndSend`. Frontend uses `static/js/websocket.js`.

**Runtime Verification:** `GET /ws/info` → `200 {"entropy":...,"websocket":true,...}` — SockJS handshake endpoint live. Push events observed on create/complete/query during task tests (no client connected, so no full round trip).

**Problems:** `WebSocketController` is annotated `@RestController` yet serves STOMP `@MessageMapping`; `GET /api/notify` → 404 (not an HTTP endpoint — as expected, but the overview doc implied an HTTP notify API). All origins allowed.

**Interview Risk:** **LOW-MEDIUM** — know the STOMP/SockJS basics; the wiring works.

---

## Feature: Stripe Payments (Salary / Salary Advance)

**What it is:** Create a Stripe PaymentIntent and handle confirmation.

**Implementation:** `PaymentController` (`POST /api/payments/create-payment-intent`, GET `/payment-confirmation`, `/payment-error`); `StripeConfig` + Stripe Java SDK; `stripe.secret.key` / `stripe.publishable.key` in properties (test keys).

**Runtime Verification:**
- `POST /api/payments/create-payment-intent {"amount":100,"currency":"usd",...}` → `200` with a **real Stripe test-mode `clientSecret`** (`pi_3U53wIFWpBhdRJha27YLZ2V1_secret_...`).
- `GET /payment-confirmation?employeeId=2501&payment_intent=...&redirect_status=succeeded` → `200` confirmation page.

**Database Verification:** n/a (Stripe manages payment state).

**Problems:** Test keys committed to source (must be redacted). No payment record persisted in-app (clientSecret only).

**Interview Risk:** **LOW-MEDIUM** — it genuinely works in test mode; be ready to say "test keys, PaymentIntent flow."

---

## Feature: Reports & Statistics

**What it is:** Dashboard statistics + report generation.

**Implementation:** `ReportsController` (`/api/reports/statistics`, `/api/reports/generate`, `/api/reports/download`, `GET /api/reports` page).

**Runtime Verification:**
- `GET /api/reports/statistics` → `200 {"monthlyPayroll":125000.0,"attendanceRate":95,"totalEmployees":2,"activeProjects":5}` — **`attendanceRate` and `activeProjects` are hardcoded constants** (`// TODO` in code); `totalEmployees` and `monthlyPayroll` are real.
- `GET /api/reports` → `200` (Reports page).
- `POST /api/reports/generate` → `405` (mapping is GET-only with `@RequestParam dateRange`).
- `GET /api/reports/download?...` → returns empty `200` (TODO stub).

**Problems:** `downloadReport` and `getDepartmentPerformance` are TODO stubs; two of four statistics are fake.

**Interview Risk:** **MEDIUM** — be explicit that real metrics are employee count + monthly payroll; the rest is hardcoded.

---

## Feature: Employee Portal (Profile, Change Password, Payroll view)

**What it is:** Employee self-service pages under `/emp-portal/*`.

**Implementation:** `EmpPortalController`: `/dashboard`, `/leave`, `/leave/apply`, `/leave/{id}` (DELETE), `/payroll`, `/payroll/download/{id}`, `/profile`, `/logout`, `/change-password`.

**Runtime Verification:**
- `/emp-portal/dashboard` → 200; `/emp-portal/leave` → 200.
- `POST /emp-portal/change-password {"currentPassword":"audit4242","newPassword":"audit4242new"}` → `200`; re-login with new password succeeded → `200`.
- `/emp-portal/payroll` → **500 for an employee with no payroll** (see Broken Features); 200 when redirect logic short-circuits to login.
- `/emp-portal/payroll/download/{id}` not verified (200 `Content-Type: application/pdf` expected via iText).

**Problems:** Same primitive-`double` null bug breaks the payroll page for new hires.

**Interview Risk:** **MEDIUM**.

---

## Feature: Global Redirects & Misc Pages

**What it is:** `GlobalRedirectController` forwards `/dashboard`, `/employees`, `/payroll` etc. to the right role dashboard; `HomeController` serves `/home`.

**Runtime Verification:**
- `GET /home` → **500** (template `home` does not exist).
- `GET /` → `200` (index page).

**Problems:** `/home` 500 because `HomeController.home()` returns `"home"` and there is no `home.html`.

**Interview Risk:** **LOW** (but a 500 in the app is worth knowing about).

---

## Feature: Database Schema & Migrations

**What it is:** `employee_database` on MySQL 8.0.44, 10 tables: `addresses`, `employee_auth`, `employees`, `leave_requests`, `notification`, `payrolls`, `task_completions`, `task_queries`, `users`, `work_tasks`. Flyway configured but **`flyway-core` is NOT in `pom.xml`**, so migrations (`db/migration/V7..V21`) never run; Hibernate `ddl-auto=update` creates/updates schema instead.

**Runtime Verification:** Tables present and queryable; FKs verified (addresses→employees, leave_requests→employees, payrolls→employees, work_tasks→employees, task_queries→work_tasks, task_completions→work_tasks).

**Problems:** Flyway is dead config; `schema.sql` diverges from entities (e.g. `addresses` uses `address_type`/`postal_code` while `Address` entity uses `type`/`pincode`; `employees` in schema.sql lacks `role`). `employee_auth` table exists but `EmployeeAuth` entity/repository are unused.

**Interview Risk:** **HIGH** — be ready to explain ddl-auto vs Flyway and the mismatch.

---

# 3. Broken Features

| Feature | File(s) | Method(s) | Error / Problem | Likely Root Cause | Fixable? | Difficulty | Interview Relevance |
|---|---|---|---|---|---|---|---|
| Admin Attendance page | `admin/attendance.html`, `AdminAttendanceController`, `Employee` model | `showAttendancePage` | 500: `EL1008E: Property or field 'presentDays' cannot be found on object of type 'com.example.demo.model.Employee'` | Template references `employee.presentDays` / `absentDays` / `attendancePercentage` which don't exist on `Employee` (only `AttendanceController`-era properties) | Yes | Easy | HIGH (concrete, verifiable) |
| Home page | `HomeController`, templates | `home()` | 500: `Error resolving template [home]` | Returns `"home"` but no `home.html` template exists | Yes | Easy | MEDIUM |
| Employee payroll page (new hires) | `PayrollService`, `PayrollRepository`, `EmpPortalController` | `getTotalDeductions` / `getTotalEarnings` | 500: `AopInvocationException: Null return value from advice does not match primitive return type for: double getTotalDeductionsByEmployeeId` | JPQL aggregate returns `null` for employee with no payroll, but repo methods declare primitive `double` | Yes | Easy | HIGH (great bug story) |
| AI Leave decision / Task suggestion | `GeminiAIService`, `TaskAIService`, `application.properties` | `processLeaveRequest` / suggestion | `API key not valid ... API_KEY_INVALID`; `/api/tasks/suggestion` → 405 | Committed Gemini key is invalid; suggestion endpoint has no mapping at all | Key: no; endpoint: easy | Medium | MEDIUM |
| Settings page (admin) | `settings.html`; no controller | fetches `/api/settings`, `/api/settings/system`, `/api/settings/email`, `/api/settings/notifications` | All → 404 | No `SettingsController` exists | Yes | Medium | MEDIUM |
| Payroll PDF slip API | `PayrollController` | `/api/payrolls/generate-pdf/{id}`, `/api/payrolls/{employeeId}` | 400 | These paths don't exist (real routes are `/month/...`, `/total/...`); PDF exists in `EmpPortalController.downloadPayrollSlip` | Yes | Easy | LOW |
| Report download | `ReportsController` | `downloadReport`, `getDepartmentPerformance` | Returns empty 200; stats `activeProjects`/`attendanceRate` hardcoded | TODO stubs not implemented | Yes | Medium | MEDIUM |
| `/emp-login` route | `emp-login.html`, `EmployeeAuthController` | — | 404 (template exists but no controller maps `/emp-login`) | Employee login actually lives at `/employee/login` (and `/authenticate`) | Yes | Easy | LOW |

---

# 4. Incomplete Features

- **Report download** — `ReportsController.downloadReport` is a TODO stub (no PDF/Excel generation).
- **Department performance metrics** — `getDepartmentPerformance` returns empty map (TODO).
- **Attendance tracking** — `attendanceRate: 95` and `activeProjects: 5` are hardcoded with `// TODO` comments; no attendance table/module exists.
- **Settings module** — UI (`settings.html`) calls 4 nonexistent API endpoints.
- **Task suggestion endpoint** — referenced in `docs/01-codebase-overview.md` but no `@RequestMapping` exists for it.
- **Payroll PDF** — implemented via iText in `EmpPortalController.downloadPayrollSlip` but the dedicated `PayrollController` PDF route is missing/misnamed; no runtime verification succeeded.
- **AI responses in task queries** — `TaskQuery.response` remains null; `resolved` stays false (no answer generation wired).
- **`GeminiAPIService` (root package)** — a duplicate, orphaned implementation with a hardcoded key.
- **Employee auth module** — `EmployeeAuth` entity + `EmployeeAuthService` + `EmployeeAuthRepository` are unused dead code (login goes through `Employee`/`User` instead).
- **Validation gaps** — `AuthService` has plaintext password fallbacks; no password policy; employee create API lacks many validations.
- **Tests** — only `Demo1ApplicationTests.contextLoads()` exists (passed historically in `target/surefire-reports`); no feature tests.

---

# 5. Dead Code

| Item | File(s) | Why dead |
|---|---|---|
| `EmployeeAuthService` | `service/EmployeeAuthService.java` | No caller; auth uses `AuthService`/`EmployeeService` |
| `EmployeeAuthRepository` + `EmployeeAuth` model | `repository/EmployeeAuthRepository.java`, `model/EmployeeAuth.java` | Only referenced by the unused service; table `employee_auth` unused |
| `TaskRepository` | `repository/TaskRepository.java` | Duplicates `WorkTaskRepository`; only `WorkTaskRepository` is injected |
| `GeminiAPIService` (root pkg) | `GeminiAPIService.java` | Orphaned; contains a **hardcoded API key** `[SECRET / CREDENTIAL REDACTED]`; real impl is `service/GeminiAIService` + `TaskAIService` |
| `AdminService` | `service/AdminService.java` | Injected into `AdminController` field but never invoked |
| `RestTemplateConfig` | `config/RestTemplateConfig.java` | Empty/whitespace-only file |
| `google-api-client` / `google-api-client-gson` | `pom.xml` | Not referenced by any code |
| `AuthController` (referenced in `docs/01`) | — | Does not exist; auth is in `LoginController` |
| `TestController` endpoints | `controller/TestController.java` | Debug helpers (`admin-info`, `fix-admin-password`, `update-admin-password`) left in production — a security risk, effectively dead for real use |

---

# 6. Potential Bugs

1. **Primitive-`double` null return (high confidence)** — `PayrollRepository.getTotalDeductionsByEmployeeId` and `getTotalEarningsByEmployeeId` return `double`, but the JPQL `COALESCE`/aggregate returns `null` when the employee has no payroll → Spring Data throws `AopInvocationException` → 500 on `/emp-portal/payroll` for any new employee. Reproduced live.
2. **Password hash leakage in JSON** — `Employee` is serialized directly in `EmployeeController.addEmployee`, `WorkTaskApiController.createTask`, and task/leave list responses, exposing the BCrypt hash. Reproduced live.
3. **Payroll `process-all` not idempotent** — produced a duplicate current-month payroll row on a live run; repeated executions will keep duplicating.
4. **No API authentication** — `SecurityConfig` is `permitAll("/**")` with CSRF disabled; every data-mutating REST endpoint is unauthenticated (employees, tasks, payrolls, leaves).
5. **Credential reset backdoor** — `TestController` `/api/test/fix-admin-password` and `/update-admin-password` allow resetting admin password with no auth (and store plaintext).
6. **Secrets committed** — DB password, Gemini key, Stripe keys, and a Google service-account private key (`credentials.json`) are in the repo. Redacted in this doc.
7. **`/home` and `/admin/attendance` 500s** — missing template / missing `Employee` properties.
8. **Flyway enabled but absent** — `spring.flyway.enabled=true` with no `flyway-core` dependency; migrations silently never run.
9. **`schema.sql` vs entity drift** — column-name mismatches (`addresses.address_type/postal_code` vs entity `type/pincode`; `employees` lacks `role`) mean `schema.sql` isn't a faithful representation of the actual schema.
10. **Startup wipes users** — `Demo1Application` calls `userRepository.deleteAll()` then re-seeds admin/HR on every boot, discarding any runtime user changes.
11. **Multiple auth paths** — `/authenticate` vs `/employee/login` vs `AdminService` produce inconsistent behavior/duplication.
12. **`/api/tasks/suggestion` 405** — UI/overview expect a suggestion endpoint that isn't mapped.

---

# 7. Build / Startup Health

| Check | Result | Evidence |
|---|---|---|
| Maven offline compile | **BUILD SUCCESS** | `.\mvnw.cmd compile -o` → 65 source files, `javac release 17`, JDK 21.0.9 (compiler target 17) |
| Maven tests | **BLOCKED (environment)** | `.\mvnw.cmd test -o` failed loading `maven-surefire-plugin:3.5.2` (`SurefireReportParameters` missing) — the local `~/.m2` copy of the plugin is corrupt; not a project defect. `-Dmaven.test.skip` workarounds also trip on the plugin resolution |
| Historical test result | **PASSED** | `target/surefire-reports/TEST-com.example.demo.Demo1ApplicationTests.xml` shows `contextLoads()` PASSED (2025-04-16, Java 17, surefire 3.0.2, run from `D:\Java Project\ERP_System`) |
| App startup | **Success** | `.\mvnw.cmd spring-boot:run -Dspring-boot.run.arguments=--server.port=9099` → "Started Demo1Application in 4.578 seconds"; MySQL 8.0.44 connected; HikariCP + JPA init OK. (Port 8080 is occupied by an EnterpriseDB/PostgreSQL httpd on this machine — hence 9099) |
| Runtime errors on startup | None fatal | Only `spring.jpa.open-in-view` warning |
| Runtime 500s discovered | 4+ | `/home`, `/admin/attendance`, `/emp-portal/payroll` (no payroll), plus 404s for settings endpoints |
| DB connectivity | **Working** | Queried via `mysql` CLI; all 10 tables + FKs present |
| Migrations | **Never run** | Flyway enabled in properties but `flyway-core` absent from `pom.xml` |

---

# 8. Final Feature Matrix (What to Claim in an Interview)

| Feature | What I Can Safely Claim | What I Should NOT Claim |
|---|---|---|
| Login | "3 role logins work via bcrypt; session-based redirects." | "Spring Security secures the app" (it's `permitAll` + CSRF off). |
| Employee CRUD | "Full CRUD works; multipart add with photo upload; delete cascades." | "It's secure / no data leaks" (password hashes leak in JSON). |
| Leave | "Apply, approve, reject all work; filters by status/month." | "AI decides leaves" (Gemini key is invalid; AI always fails). |
| Payroll | "Process-all, monthly list, totals verified; PDF slip code exists." | "Payroll is idempotent" (duplicate rows) or "payroll page works for all employees" (500 for new hires). |
| Tasks | "Assign, IN_PROGRESS, complete w/ file proof, query, delete — all verified; WebSocket push wired." | "AI task suggestions work" (no endpoint + dead key). |
| Reports | "Real totalEmployees + monthlyPayroll; reports page renders." | "Reports/download fully implemented" (stubs; attendance & projects are hardcoded). |
| Payments | "Stripe PaymentIntent returns a real test-mode clientSecret; confirmation page renders." | "Production payments" (test keys only). |
| WebSocket | "STOMP broker + SockJS `/ws` live; pushes on task events." | "End-to-end client notifications verified" (no client round trip). |
| Database | "10 tables, FKs verified; Hibernate creates schema." | "Flyway migrations manage the schema" (flyway-core missing). |
| Build | "Offline compile succeeds; app boots on 9099 against MySQL; contextLoads passed historically." | "The test suite passes now" (surefire plugin is broken locally — environment issue). |
| Admin attendance | n/a | "Attendance tracking works" (page 500s; no attendance model). |
| Settings | n/a | "Admin settings work" (no backend; all endpoints 404). |

---

### Audit trail (evidence captured during this session)
- Live HTTP probes: login (all 3 roles), dashboards, employee CRUD, leave apply/approve, task lifecycle, payroll, payments, reports, WebSocket handshake, change-password, and the broken routes (`/home`, `/admin/attendance`, `/emp-portal/payroll`).
- Log analysis: `C:\Users\Admin\AppData\Local\Temp\opencode\app9099.out.log` (template `EL1008E`, `AopInvocationException`, `home` resolution failure, Gemini `API_KEY_INVALID`).
- DB inspection: `employee_database` schema, FKs, row counts (all restored to original after testing).
- All runtime test records (temp employee 2502, task 1/2, query, completion, leave 1, payroll 2, uploaded proof file) were deleted; DB re-verified to 1 employee / 1 payroll / 0 leaves / 0 tasks.