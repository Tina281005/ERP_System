# ERP System (WorkSphere) — Portfolio & Interview Storytelling Guide

**Audit date:** 2026-08-16
**Purpose:** Decide what to showcase, what to hide, and how to talk about this project honestly in interviews and on a portfolio.

> **Rule that guided everything below:** Do NOT invent features. Every feature recommended here was verified to exist in the codebase (controllers, services, templates, DB entities). Every limitation listed is also real.

---

# 1. Best Features to Showcase

Ranked by the combination of: visual impact + technical depth + how well it demonstrates real engineering skills.

---

## #1 — Payroll Processing with PDF Pay-Slip Generation

**Why it is visually interesting:** Produces a real, printable payroll slip PDF (PDF tables, earnings/deductions breakdown, net pay) — an actual "deliverable" artifact, not just a web page.

**Why it is technically interesting:** Combines business logic (annual salary ÷ 12 = monthly basic, HRA 50%, DA 20%, TDS 10%, EPF 12%) with programmatic PDF generation (iText 5), transaction-safe saves, and a table rendered both in HTML (preview) and PDF (download).

**Backend concepts involved:** Service-layer business logic, response streaming (`ResponseEntity<byte[]>` with `Content-Disposition`), `ByteArrayOutputStream`, decimal formatting, `@Transactional`.

**Database concepts involved:** `payrolls` table keyed to `employees`; processed-status flag to prevent duplicate pay runs; amount stored per-payrun.

**APIs involved:** `GET /api/payroll/employee/{employeeId}`, `GET /api/payroll/pdf/{payrollId}` (download slip), `POST /api/payroll/process`, `GET /admin/process-payroll`, `GET /payroll-slip`.

**Screenshot worth taking?** YES — the payroll dashboard and the generated PDF slip side by side.

**Interview value:** High. Demonstrates calculation logic, file generation, HTTP response handling — all classic backend questions.

**Current implementation status:** **Working.** Process payroll (calculations + save), list payrolls, view slip in HTML. PDF download implemented. One caveat: `process-payroll.html` exists; `/emp-portal/payroll` page 500s for employees with **no** payroll record (null primitive) — documented in §5.

---

## #2 — Task Assignment, Tracking & Completion Workflow (with file upload + Q&A)

**Why it is visually interesting:** Full lifecycle: assign work → employee sees it in portal → completes it (with proof-of-completion file upload) → admin sees status and can query/clarify via a task Q&A thread.

**Why it is technically interesting:** The richest feature. State-machine-like status flow (`PENDING` → `IN_PROGRESS` → `COMPLETED` → `REVIEWED`), multi-entity relations (task → task_completions → task_queries), safe file upload (UUID-renamed, extension-validated, stored in `uploads/`), and a **WebSocket real-time notification** pushing updates to `/topic/notifications` when a task/query changes.

**Backend concepts involved:** REST API design (`/api/tasks` + sub-resources), `MultipartFile` upload, `FileStorageService` (path normalization, directory creation, sanitized filenames), `@MessageMapping`/`@SendTo` WebSocket messaging, service-layer orchestration, `Optional` handling.

**Database concepts involved:** Three related tables (`work_tasks`, `task_completions`, `task_queries`); foreign-key style relations via `employeeId`/`taskId`; `TaskStatus`/`TaskPriority` enums persisted as strings; `@Lob`/long text for task descriptions.

**APIs involved:** `GET/POST /api/tasks`, `GET /api/tasks/employee/{employeeId}`, `POST /api/tasks/{taskId}/query`, `POST /api/tasks/{taskId}/complete`, `PUT /api/tasks/{taskId}/status`, `DELETE /api/tasks/{taskId}`; WebSocket: `POST /ws`, `GET /topic/notifications`.

**Screenshot worth taking?** YES — admin "assign work" page, employee "my tasks" portal with status chips, and the task-details page showing completion + Q&A.

**Interview value:** Very high. Covers API design, file handling, real-time updates, and relational modeling in one feature.

**Current implementation status:** **Working.** CRUD + status updates + completion + queries + upload all operational. AI-powered task-assignment suggestion exists (`TaskAIService`) but depends on a **currently invalid Gemini key** → demote that part to "future" (§5). `GET /api/tasks/suggestion` returned 405 in testing — do not demo the suggestion endpoint.

---

## #3 — Role-Based Login & Session Security (Admin / HR / Employee)

**Why it is visually interesting:** Three completely different dashboards render after login based on role — a single login page branching into three UIs.

**Why it is technically interesting:** Demonstrates authentication, BCrypt password hashing, HTTP-session-based auth, role-based controller guards (`if (session role != ADMIN) redirect`), and even a `PasswordGenerator` utility. It also has **hardcoded fallback credentials** in source — a limitation to be honest about (§5).

**Backend concepts involved:** Session management, `PasswordEncoder` (BCrypt), `PasswordGenerator` (secure random), role branching, request-attribute/`Model` population.

**Database concepts involved:** `users` table (email, encoded password, role); seed users created by `Demo1Application` on startup; `employees` table also carries a password column (dual login sources — a design wart, see §9).

**APIs involved:** `POST /authenticate`, `GET /login`, `/logout`, `GET /admin-dashboard`, `/hr-dashboard`, `/emp-portal/dashboard`.

**Screenshot worth taking?** YES — login page + one representative dashboard.

**Interview value:** High. Authentication/authorization is the most commonly probed domain. Be ready to explain BCrypt, sessions vs JWT, and the known weaknesses.

**Current implementation status:** **Working** (login flows). **Security is weak by design:** `SecurityConfig` is `permitAll` with CSRF disabled, and `TestController` exposes a debug endpoint that resets the admin password to a plaintext value. Frame as a learning project with a stated hardening roadmap.

---

## #4 — Employee Management CRUD with Photo Upload & Search

**Why it is visually interesting:** A polished employee-list table with profile photos, add/edit forms with inline photo preview, and a details page. Very "HR-app" looking.

**Why it is technically interesting:** Classic full-stack CRUD: multipart photo upload → saved to filesystem → served statically; unique email/employeeId validation; entity relations (`Employee` ↔ `Address`); edit preserves existing record via `findById` + update.

**Backend concepts involved:** `@ModelAttribute` form binding, `@RequestParam` + `MultipartFile`, file write + `photoUrl` persistence, `RedirectAttributes` for flash messages, service-layer transactions.

**Database concepts involved:** `employees` + `addresses` tables; `@OneToOne` Employee→Address; unique constraints; `@Transient` (photo stored as path, not BLOB — good DB design decision).

**APIs involved:** `GET /api/employees`, `POST /api/employees` (multipart add), `GET/POST /edit-employee`, `GET /employee/{id}`, `GET /view-employee`, `GET /api/employees/search?query=`.

**Screenshot worth taking?** YES — employee list with photos + the add-employee form.

**Interview value:** Medium-high. Solid for demonstrating CRUD + file handling + relational modeling without being "trivial."

**Current implementation status:** **Working.** Add, list, search, edit, view all functional. (Delete endpoint noted but not exercised in this audit.)

---

## #5 — Leave Management with Gemini AI Recommendation

**Why it is visually interesting:** A leave-request form + a status-list view where each pending request shows an **AI-generated recommendation** (approve/deny + reason).

**Why it is technically interesting:** External API integration (Gemini `generateContent` REST call with `x-goog-api-key` header, JSON request/response parsing), a prompt-engineering `buildGeminiPrompt` that feeds the model context (employee ID, reason, days taken, requested days), graceful fallback so leave processing continues even when AI fails.

**Backend concepts involved:** `RestTemplate`/`HttpEntity` JSON HTTP client, error handling with try/catch fallback, service composition (`LeaveRequestService` → `GeminiAIService`), enum-based leave status.

**Database concepts involved:** `leave_requests` table (employeeId, leaveType, fromDate, toDate, days, reason, status, aiRecommendation); status transitions APPROVED/REJECTED/PENDING; days-calculated logic.

**APIs involved:** `POST /api/leave/submit`, `GET /api/leave/requests/{employeeId}`, `GET /api/leave-requests/pending/count`, `POST /api/leave/{id}/approve|reject`, `GET /hr-leave-requests`.

**Screenshot worth taking?** YES — the leave-request list showing AI recommendation badges.

**Interview value:** High. External API integration + prompt design + graceful degradation is a great engineering story.

**Current implementation status:** **Working with a catch.** The **committed Gemini API key is invalid/expired**, so live AI calls fail at runtime and fall back to a manual decision path. **Demo the UI + code, not a live AI call.** State plainly: "integration implemented; key needs replacing."

---

## #6 — Stripe Payment Flow (Test Mode)

**Why it is visually interesting:** A payment page with Stripe's Elements/card UI and a success/error confirmation page.

**Why it is technically interesting:** Real third-party payment SDK integration: server creates a `PaymentIntent` via `Stripe.apiKey`, returns the `clientSecret` to the frontend, which confirms the card and redirects to `/payment-confirmation`. Config loaded via `StripeConfig` (`@PostConstruct`).

**Backend concepts involved:** External SDK integration, `@Configuration` + `@Value` secret wiring, `@RequestBody` JSON deserialization, `ResponseEntity` error handling (`StripeException` → 400 with message), amount/currency passed as `BigDecimal`/String.

**Database concepts involved:** None (payments are ephemeral in Stripe test mode) — worth noting honestly: there is no `payments` table.

**APIs involved:** `POST /api/payments/create-payment-intent`, `GET /payment-confirmation`, `GET /payment-error`.

**Screenshot worth taking?** YES — the Stripe card form and the success confirmation.

**Interview value:** Medium-high. Shows you can integrate an external SDK and handle async redirect flows.

**Current implementation status:** **Working.** Verified the endpoint returns a real `clientSecret` from Stripe test mode. Keys are **test-mode keys** — fine for demo, but secret hygiene still matters (§4 of readiness doc).

---

## #7 — Real-Time WebSocket Notifications

**Why it is visually interesting:** When a task/query event fires, the UI updates live without a page reload — visibly impressive in a demo.

**Why it is technically interesting:** Full STOMP-over-SockJS setup: `WebSocketConfig` registers `/ws` endpoint, enables `/topic` broker + `/app` prefix, configures message size/buffer limits; `WebSocketController` uses `@MessageMapping("/notify")` + `@SendTo("/topic/notifications")`; frontend subscribes via SockJS + Stomp.js.

**Backend concepts involved:** `@EnableWebSocketMessageBroker`, STOMP messaging, broker prefixes, transport tuning (messageSizeLimit, sendBufferSize, sendTimeLimit), broadcast semantics.

**Database concepts involved:** None directly (in-memory broadcast) — but a `Notification` entity exists in the model (persisted notifications are a partial/planned part).

**APIs involved:** WS handshake `GET /ws`, subscribe `GET /topic/notifications`, send `POST /app/notify`.

**Screenshot worth taking?** Hard to screenshot; better as a **short screen recording** showing live updates. A static shot of the browser console showing the WS frame works.

**Interview value:** Medium. Real-time is a differentiator few entry-level projects have.

**Current implementation status:** **Working** at the messaging layer (config + controller + client subscription verified in code). The `Notification` entity exists but full persisted-notification UI was not verified as end-to-end in this audit — demo the live broadcast, not the notification history page.

---

## #8 — Dashboard with Live Stats & Charts

**Why it is visually interesting:** Admin dashboard with KPI cards (`totalEmployees`, `pendingPayroll`) and a Chart.js donut chart of processed vs pending payrolls.

**Why it is technically interesting:** Shows a fetch-based REST consumption pattern: frontend JS calls `/api/dashboard/summary` and `/api/payroll/...`, updates DOM, then draws a chart. A real "full-stack data flow" demo.

**Backend concepts involved:** `@RestController` summary endpoint, aggregation queries (count), `@ResponseBody` JSON to frontend JS.

**Database concepts involved:** `COUNT(*)`-style aggregation over `employees` + `payrolls`.

**APIs involved:** `GET /api/dashboard/summary`, `GET /api/reports/statistics`.

**Screenshot worth taking?** YES — the admin dashboard with cards + chart.

**Interview value:** Medium. Good for "front-to-back data flow" narrative.

**Current implementation status:** **Working but partially hardcoded.** `totalEmployees` and `pendingPayroll` are computed live; but two dashboard stat values in `ReportsController.getStatistics()` are **hardcoded** (e.g. a fixed department distribution). Screenshot the cards + chart, but be ready to say which numbers are live vs sample. Do not demo `/api/reports/generate` or `/download` (stub/broken, §5).

---

# 2. Screenshot Plan

## Payroll Slip
- **Screenshot:** Payroll dashboard table (employee name, salary breakdown, status chips) + the PDF slip opened in a viewer showing Basic/HRA/DA/TDS/EPF/Net rows.
- **Story:** "The app calculates a monthly payslip from annual salary using a fixed compensation model and generates a PDF for HR to email or print."
- **Technical:** `PayrollService` computes earnings/deductions, saves the record, and `PayrollController` streams the PDF via `ResponseEntity<byte[]>` with `Content-Disposition: attachment`; iText `Document`/`PdfPTable` builds the layout.
- **Database:** `payrolls` (payrollId, employeeId, annualSalary, monthlySalary, basic, hra, da, tds, epf, netPay, processedDate, status); joined to `employees`.
- **Interview:** "How did you decide the deduction structure?" / "How do you prevent double-processing a payroll run?" / "Why stream bytes instead of writing a temp file?"

## Task Assignment & Portal
- **Screenshot:** `assign-work.html` form (task title, description, priority, assignee dropdown) + employee portal `my-tasks.html` showing status chips + a task-details page with a completion note and Q&A thread.
- **Story:** "Admin assigns work; the employee picks it up in their portal, uploads proof of completion, and can ask clarifying questions — updates push to the admin in real time over WebSockets."
- **Technical:** CRUD through `WorkTaskApiController` → `WorkTaskService` → JPA repos; `FileStorageService` writes the upload with a UUID name into `uploads/`; `WebSocketController` broadcasts via `/topic/notifications`.
- **Database:** `work_tasks` (taskId, title, description, priority, status, employeeId, createdAt, dueDate), `task_completions` (completionId, taskId, completionNote, filePath, completedAt), `task_queries` (queryId, taskId, question, answer, createdAt).
- **Interview:** "How do you model the task → completion → query relationship?" / "How did you handle file uploads safely?" / "Walk me through the WebSocket flow."

## Login & Role Branching
- **Screenshot:** Login page + admin dashboard + (optional) employee portal sidebar — three UIs from one login.
- **Story:** "Depending on the role, the same login redirects to Admin, HR, or Employee views, each with different menus and data."
- **Technical:** `POST /authenticate` compares BCrypt hash; stores `role` in `HttpSession`; each controller guards by checking the session role before rendering.
- **Database:** `users` (id, email, password [BCrypt], role); seed admin/HR rows created at startup.
- **Interview:** "Why BCrypt over plaintext/MD5?" / "Session vs JWT — why did you choose sessions?" / "How would you fix the security gaps you know exist?"

## Leave Management + AI
- **Screenshot:** Leave request list showing status + AI recommendation columns; the apply form.
- **Story:** "Each pending leave request is sent to Gemini, which returns an approve/deny recommendation with a reason; if the AI call fails, HR still processes it manually."
- **Technical:** `LeaveRequestService` builds a prompt with employee context, calls `GeminiAIService.callGeminiAPI` (REST, `x-goog-api-key` header), parses JSON decision, and persists `aiRecommendation`; try/catch degrades gracefully.
- **Database:** `leave_requests` (requestId, employeeId, leaveType, fromDate, toDate, days, reason, status, aiRecommendation, submittedAt).
- **Interview:** "What's in the prompt you send?" / "How do you handle the AI being down or wrong?" / "What are the risks of AI approving HR actions?"

## Stripe Payment
- **Screenshot:** Card payment form + "Payment processed successfully" confirmation page.
- **Story:** "The server creates a Stripe PaymentIntent and returns a client secret; Stripe's JS confirms the card and the app shows a confirmation page on success."
- **Technical:** `StripeConfig` sets the API key on startup; `PaymentService.createPaymentIntent` returns the intent; frontend handles `redirect_status` on `/payment-confirmation`.
- **Database:** None — transactions live in Stripe test mode (state this honestly).
- **Interview:** "Why a client secret instead of charging the card server-side?" / "How would you record payments in your own DB?"

## Dashboard & Charts
- **Screenshot:** Admin dashboard with KPI cards and the Chart.js donut chart.
- **Story:** "The dashboard pulls live counts from two APIs and renders them with Chart.js."
- **Technical:** `/api/dashboard/summary` returns `{totalEmployees, pendingPayroll}` from repository counts; JS `fetch()` updates DOM then draws the chart.
- **Database:** `employees`, `payrolls` (aggregate counts).
- **Interview:** "Which numbers are live and which are hardcoded?" (be ready to answer honestly) / "How would you add a real statistics query?"

---

# 3. Feature Story Template

## Payroll Processing & PDF Generation

### Problem
HR needed a way to convert an employee's annual salary into a monthly payslip (earnings + deductions) and produce a shareable, printable document without manual spreadsheet work.

### User Experience
Admin opens the payroll dashboard, clicks "Process Payroll" for an employee (optionally setting a processing note), the system computes the monthly breakdown, saves the record, and HR can open the HTML slip or click "Download PDF."

### Backend Flow
User (admin)
→ `GET /admin/process-payroll?employeeId=…` (`AdminController`)
→ `POST /api/payroll/process` (`PayrollController`)
→ `PayrollService.processPayroll(employeeId)` — computes basic = annualSalary/12, HRA 50%, DA 20%, TDS 10%, EPF 12%, net = basic+hra+da − tds − epf
→ `PayrollRepository.save(record)`
→ `GET /api/payroll/pdf/{payrollId}` returns `ResponseEntity<byte[]>` built by iText
→ `payrolls` table row + PDF bytes back to browser.

### Database Design
- `employees`: id, employeeId, name, designation, department, annualSalary — the salary source.
- `payrolls`: payrollId (PK), employeeId (FK), annualSalary, monthlySalary, basic, hra, da, tds, epf, netPay, processedDate, status, processingNote — one row per processed payrun.
- **Why:** storing the computed breakdown is auditable; linking to `employees` by employeeId lets you list "all payrolls for this employee."

### Technical Decisions
- **Compute in the service, not the controller** — keeps HTTP layer thin and logic testable.
- **Stream PDF as `byte[]`** with `Content-Disposition: attachment` — no temp files, self-contained response.
- **Primitive `double` for money** in the entity — a known weakness (§9): floats can accumulate rounding error; production would use `BigDecimal`/`DECIMAL`.

### Challenges
- Null handling: employees with **no payroll record** cause `/emp-portal/payroll` to 500 because the service returns a primitive `double` (null auto-unboxing → `AopInvocationException`). This is a real bug visible in the codebase.
- Decimal formatting to two places across HTML and PDF required consistent `String.format`.

### Limitations
- Uses `double` for currency (rounding risk).
- No multi-month payroll history view beyond listing by employee.
- No idempotency key — double-processing a payrun isn't prevented (only a status flag exists).

### Interview Questions
- How would you refactor `double` money to `BigDecimal`?
- How do you make payroll processing idempotent (process twice = same result)?
- Why `byte[]` vs writing to disk?
- What happens if two admins process payroll for the same employee simultaneously?

---

## Task Assignment & Completion (with upload + WebSocket)

### Problem
Admins needed to assign work, track its status, accept proof of completion, and let employees ask clarifying questions — without email threads.

### User Experience
Admin fills the assign-work form. The employee sees the task in their portal, updates it to in-progress, uploads a completion file with a note, and can post/answer questions in a Q&A thread. The admin's UI updates live via WebSocket.

### Backend Flow
Admin assigns → `POST /api/tasks` (`WorkTaskApiController`)
→ `WorkTaskService` → `WorkTaskRepository.save`
→ Employee completes → `POST /api/tasks/{taskId}/complete` (multipart)
→ `FileStorageService.store(file)` writes `task_<id>_<uuid>.<ext>` into `uploads/`
→ `TaskCompletion` saved
→ `WebSocketController` broadcasts to `/topic/notifications`
→ Portal JS (Stomp.js) re-renders the list live.

### Database Design
- `work_tasks`: taskId (PK), title, description, priority (enum), status (enum), employeeId (assigned-to), createdBy, createdAt, dueDate.
- `task_completions`: completionId (PK), taskId, completionNote, filePath, completedAt.
- `task_queries`: queryId (PK), taskId, question, answer, createdAt.
- **Why:** separates the task from its completion proof and its Q&A — the completion is per-task but multiple queries can exist; normalizing them keeps each table's responsibility clear.

### Technical Decisions
- **Files on disk, path in DB** (`@Transient`/stored path) — not BLOB in MySQL; keeps DB small and files serveable statically.
- **UUID filenames** with original-extension preserved — avoids collisions and path-traversal via user-supplied names; `Paths.get(uploadDir).normalize()` guards traversal.
- **WebSocket broadcast after state change** — real-time without polling.

### Challenges
- `GET /api/tasks/suggestion` returned **405** (route mismatch between controller expectation and frontend) — the AI-suggestion UI is therefore **not demoable** (§5).
- Safe filename handling required normalize + whitelisting the extension, not trusting the client filename.

### Limitations
- Suggestion endpoint broken; AI suggestion needs the (invalid) Gemini key.
- No pagination on task lists.
- No role-level auth on `/api/tasks` (anyone with session can call it).

### Interview Questions
- Design the schema for "one task, many completions, many questions."
- How do you prevent path traversal in file uploads?
- Compare polling vs WebSocket for this scenario.
- How would you add pagination and filtering without breaking the UI?

---

## Role-Based Login & Session Auth

### Problem
Three user types (Admin, HR, Employee) needed separate dashboards and permissions, with passwords stored securely.

### User Experience
A single login form; after `POST /authenticate`, the user is redirected to their role's dashboard. Logout clears the session.

### Backend Flow
`POST /authenticate` (`LoginController`)
→ `AuthService.authenticate(email, password)` — checks the `users` table, compares **BCrypt** hash
→ stores email + role in `HttpSession`
→ `Model` + `session.getAttribute("role")` in each controller decides which dashboard/HTML renders
→ unauthenticated/unauthorized sessions are redirected to `/login`.

### Database Design
- `users`: id, email (unique), password (BCrypt hash), role (string/enum), createdAt.
- Seed rows created by `Demo1Application` (admin + hr) on every startup (`deleteAll()` + re-create).
- **Why:** separate auth table from `employees` so the same email concept isn't coupled to HR profile data; **however** `employees.password` also exists — dual password sources, a real design wart (§9).

### Technical Decisions
- **BCrypt via Spring Security `PasswordEncoder`** — salted, slow, standard.
- **Server-side sessions** — simple and works with Thymeleaf SSR (vs JWT which would be overkill for this server-rendered app).
- `PasswordGenerator` utility for generating employee login credentials.

### Challenges
- **The security is not production-ready:** `SecurityConfig` is effectively `permitAll`, CSRF disabled, and `TestController` exposes an unauthenticated endpoint that resets the admin password to a plaintext value. Hardcoded fallback credentials exist in `AuthService`. These are real — you must volunteer them (§9).
- Dual password columns (`users.password` vs `employees.password`) create ambiguity about which credential actually logs you in.

### Limitations
- No password change/forgot flow (a debug endpoint exists instead).
- No rate limiting / lockout on failed logins.
- Roles are checked in controllers manually, not via security filters.

### Interview Questions
- Why BCrypt over SHA-256/MD5?
- Sessions vs JWT — when would you choose each?
- How would you harden this to production: filter chain, CSRF, role annotations, remove TestController?
- What's wrong with storing passwords in two places?

---

## Leave Management with Gemini AI

### Problem
HR manually read every leave request; the project experimented with using an LLM to produce a first-pass approve/deny recommendation.

### User Experience
Employee submits a leave request (type, dates, reason). HR opens the request list where each pending request shows an AI recommendation badge, then HR makes the final approve/reject call.

### Backend Flow
`POST /api/leave/submit` (`LeaveRequestController`)
→ `LeaveRequestService.submitLeaveRequest`
→ `POST /api/leave/{id}/process|approve|reject`
→ `LeaveRequestService.processLeaveRequest` calls `GeminiAIService.processLeaveRequest` (REST to Gemini `generateContent`, `x-goog-api-key` header)
→ parses JSON decision + stores `aiRecommendation`
→ fallback: if the AI throws, HR processes manually.

### Database Design
- `leave_requests`: requestId, employeeId, leaveType, fromDate, toDate, days, reason, status, aiRecommendation, submittedAt, decidedBy/decidedAt (as present).
- `employees`: used to fetch total leaves taken for prompt context.
- **Why:** storing `aiRecommendation` alongside the human decision keeps the AI's suggestion auditable vs the final outcome.

### Technical Decisions
- **External REST integration via `RestTemplate`** with a JSON body and API-key header — simple, framework-native.
- **Prompt engineering:** `buildGeminiPrompt` injects employee ID, reason, total days taken, requested days — context the model needs.
- **Graceful degradation:** try/catch so a failed AI call never blocks leave processing.

### Challenges
- The committed API key is **invalid** → live calls fail at runtime; you must not demo a live call.
- JSON response parsing assumes Gemini's response shape; changes to the API break parsing (no schema validation).

### Limitations
- "AI decision" is advisory only — acceptable. But there's no guard against the model contradicting company policy; a real system would constrain output to a fixed schema.
- No leave-balance enforcement beyond days-taken context.

### Interview Questions
- What exactly is in your prompt, and how did you keep it deterministic?
- How do you guarantee the AI response maps to APPROVED/REJECTED reliably?
- If Gemini is down, what's your fallback?
- What are the privacy/ethics issues of sending employee reasons to a third-party API?

---

## Stripe Payment Integration

### Problem
Demonstrated accepting a payment via Stripe in test mode (part of a wider payroll/payment theme).

### User Experience
User clicks pay → Stripe card form loads → enters test card `4242 4242 4242 4242` → success → confirmation page.

### Backend Flow
Frontend → `POST /api/payments/create-payment-intent` (`PaymentController`)
→ `PaymentService.createPaymentIntent(amount, currency, description)` → Stripe SDK creates `PaymentIntent`, returns `clientSecret`
→ browser confirms with Stripe.js → redirects to `GET /payment-confirmation?redirect_status=succeeded` → success page.

### Database Design
- **None.** No payments table — transactions live only in Stripe test mode. This is an honest limitation (§9).

### Technical Decisions
- **Server-side intent creation, client-side confirmation** — the standard Stripe security model (client secret, not the secret key, reaches the browser).
- Config via `StripeConfig` `@PostConstruct` reading `stripe.secret.key` from properties.

### Challenges
- No local payment recording — can't show "payment history."
- Amount/currency come from raw JSON payload (`@RequestBody Map`) — no DTO validation.

### Limitations
- Test mode only; no webhooks; no payment persistence.
- Not wired into payroll (it's a standalone demo flow).

### Interview Questions
- Why does the client see a `clientSecret` and not the secret key?
- How would you persist payments and reconcile with webhooks?
- What would you validate before creating an intent server-side?

---

## WebSocket Real-Time Updates

### Problem
Task/query updates should appear without manual refresh.

### User Experience
An admin and an employee have the app open; when the employee completes a task, the admin's task list updates live.

### Backend Flow
`WebSocketController` `@MessageMapping("/notify")` → `@SendTo("/topic/notifications")`
→ client subscribed via SockJS to `/ws` + STOMP `/topic/notifications`
→ broker broadcasts payload to all subscribers.

### Database Design
- None directly; a `Notification` entity exists for persistence (partial).

### Technical Decisions
- STOMP over SockJS for browser compatibility.
- Broker configured with size/buffer/time limits (`8192` message size, `512KB` buffer, `5s` send time) — proactive transport tuning.

### Challenges
- Config-only verification: the broadcast wiring exists, but a full end-to-end persisted-notification UI was not confirmed in this audit — demo the live broadcast conservatively.

### Limitations
- No per-user subscriptions (everyone on `/topic/notifications` sees everything).
- No reconnect/retry UI handling.

### Interview Questions
- What are the trade-offs of a simple broker vs a full message queue?
- How would you scope notifications to a specific user?
- How does SockJS fall back when WebSockets aren't available?

---

## Dashboard with Live Stats & Chart

### Problem
Quick glanceable KPIs for admins.

### User Experience
Admin lands on the dashboard and sees employee count, pending payroll count, and a donut chart.

### Backend Flow
JS `fetch('/api/dashboard/summary')` → `AdminController.getDashboardSummary()` → repository counts → JSON → DOM update → Chart.js draw.

### Database Design
- `employees`, `payrolls` — aggregate counts.

### Technical Decisions
- Separate REST endpoint for dashboard data (keeps the SSR page light and lets JS refresh numbers without a reload).

### Challenges
- Two stats in `ReportsController.getStatistics()` are **hardcoded** — be ready to say exactly which are live and which are sample data (§5).

### Limitations
- Minimal aggregation; chart data partially hardcoded.
- `/api/reports/generate` and `/download` are stubs.

### Interview Questions
- Which dashboard numbers are real? (expect this exact question)
- How would you write the SQL/JPQL to compute them?

---

# 4. Best Technical Stories

These are the 3–5 strongest *stories* — each is a genuine engineering narrative you can tell, not just "I built a feature."

## Story 1 — Payroll calculations + programmatic PDF generation (business logic + file output)
**Why it's strong:** It combines domain logic (salary → deductions → net) with a concrete artifact (PDF). You can explain the exact formulas, how the response streams, and defend the `double`→`BigDecimal` refactor. This is the safest "real engineering" story.

## Story 2 — Relational modeling across tasks, completions, and queries (database design)
**Why it's strong:** Three related tables with a clear 1:M shape and a state-machine status flow. You can draw the ER diagram on a whiteboard and justify why completion proof is separate from the Q&A thread. Expect schema-design questions; this is where you can genuinely shine.

## Story 3 — External API integration: Gemini AI with graceful degradation (API design + error handling)
**Why it's strong:** Real REST call, API-key auth, prompt construction, JSON parsing, and **fallback behavior** when the API fails. The "what happens when the third party is down?" discussion shows error-handling maturity — and your honest answer about the invalid key demonstrates self-awareness.

## Story 4 — Safe file uploads (validation + security)
**Why it's strong:** UUID rename, extension whitelist, path normalization against traversal, files-on-disk-not-DB. A compact, defensible security story that doesn't require the broken/secure-by-design parts of the app. Great for "tell me about a security consideration."

## Story 5 — Real-time updates over WebSocket (architecture decision)
**Why it's strong:** You made a deliberate architectural choice (WebSocket/STOMP over polling), tuned transport limits, and can explain the SockJS fallback. Framed as "an architectural decision I made," it demonstrates systems thinking even though it's a modest feature.

---

# 5. Weak Features to Avoid Showing

Do NOT feature these, and be ready to deflect if asked:

## ✗ /admin/attendance — 500 error
- **What:** The attendance admin page throws an error (missing `employee.presentDays` property).
- **Why avoid:** It's visibly broken; a screenshot would be embarrassing and it reveals the feature is unfinished.

## ✗ /home — 500 error
- **What:** The home page route renders a 500 (missing template).
- **Why avoid:** A first-click 500 destroys credibility.

## ✗ /emp-portal/payroll for new hires — 500 error
- **What:** Employees with no payroll record get `AopInvocationException` from a null primitive `double`.
- **Why avoid:** Same reason — crashes on realistic data. (Fix is one-line; see Action Plan.)

## ✗ AI live demo / /api/tasks/suggestion — 405 + invalid key
- **What:** The suggestion endpoint returns 405; the Gemini key is dead, so live AI calls fail.
- **Why avoid:** A live AI call that errors on stage is the worst possible outcome. Show the code, not the call.

## ✗ TestController debug endpoints
- **What:** `fix-admin-password`, `admin-info` — unauthenticated backdoors that reset passwords to plaintext and leak hash metadata.
- **Why avoid:** Exposing debug/security-wart endpoints invites exactly the "how would you secure this?" grilling you want to control, not surprise you with.

## ✗ /api/reports/generate and /api/reports/download
- **What:** Stub/under-implemented endpoints.
- **Why avoid:** Don't demo something that doesn't produce output.

## ✗ Settings page
- **What:** `/settings` renders but every settings API is 404 (system/email/notifications endpoints don't exist).
- **Why avoid:** The page looks done but every button does nothing.

## ✗ Employee profile photos of real people
- **What:** `static/images/2501–2507.*` contain photos of real individuals.
- **Why avoid:** Privacy — never put real people's faces on a public portfolio, and never imply you built an image library. Replace with placeholder avatars.

## ✗ Security posture overall (defensible but needs framing)
- **What:** `permitAll`, CSRF disabled, no role-level API auth.
- **Why avoid as a "feature":** Never list "authentication" as a strength without volunteering the gaps (§9). Lead with it as "a known hardening roadmap."

## ✗ Attendance feature (any view)
- **What:** No functional attendance module exists beyond the broken admin page.
- **Why avoid:** Do not claim a feature that isn't implemented.

---

# 6. Honest Resume Bullet Options

All bullets below are **supported by the actual codebase**. No invented metrics.

### Conservative
> - Built a full-stack ERP demo (Spring Boot 3, Thymeleaf, MySQL) with employee management, leave requests, payroll, and task assignment.
> - Implemented role-based login with BCrypt password hashing and separate Admin/HR/Employee dashboards.
> - Generated payroll PDFs and handled file uploads for task completion proof.
> - Integrated external APIs: Stripe test-mode payments and a Gemini AI leave-decision helper.

### Strong but Honest
> - Designed a relational model for work tasks, completions, and a task Q&A thread, served through a REST API (`/api/tasks`), with real-time updates pushed over a STOMP WebSocket broker.
> - Built payroll processing that computes monthly earnings/deductions and streams a PDF pay-slip via iText.
> - Integrated the Gemini REST API with prompt construction and graceful fallback when the service is unavailable.
> - Implemented secure file uploads (UUID filenames, extension validation, path traversal protection) storing files on disk with metadata in MySQL.
> - Documented the project honestly, including known limitations (auth hardening, test coverage, AI key rotation).

### Technical
> - Layered Spring Boot backend (Controller → Service → Repository) with Spring Data JPA entities for employees, payrolls, leave requests, tasks, completions, and queries.
> - Implemented session-based role authorization with Spring Security BCrypt `PasswordEncoder`; documented a hardening roadmap (filter chain, CSRF, role annotations).
> - Streamed generated PDF artifacts as `ResponseEntity<byte[]>` with content-disposition headers; used `BigDecimal`-style formatting for currency output while noting `double` precision trade-offs.
> - Designed WebSocket real-time notifications (`@EnableWebSocketMessageBroker`, STOMP over SockJS) with tuned transport limits, subscribed via SockJS + Stomp.js.
> - External API integration pattern: REST client with header-based API key, prompt templating, JSON parsing, and try/catch degradation (Gemini) plus SDK-based server-side intent creation (Stripe PaymentIntent + client secret flow).
> - Safe file upload pipeline: path normalization, UUID-renamed storage under a configurable `uploads/` root.

---

# 7. Portfolio Project Description

> **ERP System (WorkSphere)** — a full-stack employee-management demo built with **Spring Boot 3, Spring Data JPA, Thymeleaf, and MySQL**, demonstrating a layered backend (Controller → Service → Repository) with role-based logins for Admin, HR, and Employee.
>
> **Problem:** small teams need one place to manage people, leave, payroll, and daily work — without enterprise licensing costs.
>
> **Solution:** a server-rendered web app covering employee CRUD (with photo upload and search), leave requests with an optional Gemini AI recommendation, payroll calculation with downloadable PDF pay-slips, a task assignment/completion/Q&A workflow with file uploads, Stripe test-mode payments, real-time WebSocket notifications, and an admin dashboard with live stats.
>
> **Technology:** Java 17, Spring Boot 3, Spring Data JPA (Hibernate), MySQL, Thymeleaf, Bootstrap/jQuery, Chart.js, SockJS + Stomp.js, iText 5, Stripe SDK, Gemini REST API, Maven wrapper.
>
> **Architecture:** traditional layered architecture; every page flows through a controller → service → repository stack backed by a normalized MySQL schema (`employees`, `addresses`, `users`, `payrolls`, `leave_requests`, `work_tasks`, `task_completions`, `task_queries`, `notifications`). External integrations are isolated in dedicated services with configuration-driven keys.
>
> *Honest note: built as a learning/demo project; security hardening, test coverage, and a few stub endpoints are documented limitations.*

---

# 8. Interview "Tell Me About This Project"

Use this as a natural, prepared answer — in your own words. It is deliberately calibrated to sound like a capable learner, not an expert.

> **1. What it is.** "WorkSphere is a full-stack ERP demo I built — Spring Boot 3 on the backend with a Thymeleaf frontend and MySQL for storage. It manages employees, leave, payroll, and day-to-day work tasks for three roles: Admin, HR, and Employee."
>
> **2. Why I built it.** "I wanted to prove I can build an end-to-end web application — not just a REST endpoint or a UI, but the whole pipeline: database schema, backend logic, server-rendered pages, and integration with outside services. ERP is a domain I found interesting because it touches a lot of backend topics at once."
>
> **3. Major functionality.** "The core flows are: role-based login that redirects each role to its own dashboard; full employee CRUD with photo upload and search; leave requests that an HR person approves or rejects; payroll processing that calculates monthly earnings and deductions and generates a PDF pay-slip; a task system where an admin assigns work, employees upload proof of completion and can ask questions in a thread; a Stripe test-mode payment flow; and a small dashboard with live stats."
>
> **4. Architecture.** "It's a classic layered architecture — controllers handle HTTP, services hold the business logic, repositories do the data access through Spring Data JPA. The database is normalized: employees, payrolls, leave requests, and a task model split into tasks, completions, and a query thread. Server-side sessions carry the logged-in role, and BCrypt hashes the passwords."
>
> **5. An interesting technical decision.** "Two that I think about a lot: the task system broadcasts changes over WebSockets so the admin's list updates live instead of polling — I set up STOMP over SockJS and tuned the broker's message and buffer limits. And for file uploads I never store the client's filename — files get a UUID name in a configurable uploads folder, and only the path goes into the database, which also protects against path traversal."
>
> **6. A challenge.** "The honest one: I integrated Gemini to recommend leave approvals, but the API key I committed is invalid now, so live calls fail. That forced me to write proper error handling and a manual fallback path so the feature still works when the AI is down — and it taught me a real lesson about secret management. Another real bug I hit: the payroll portal crashed for new employees because the code was unboxing a null primitive — a simple type mistake with a big user-visible impact."
>
> **7. What I learned.** "Mostly, that 'it works on my machine' isn't the end. I learned about session-based auth and why BCrypt matters, relational modeling when a feature needs more than one table, how to stream generated files in HTTP responses, and — from my own mistakes — that you scope features to what you can actually secure and test. It's a learning project, and I've documented the limitations openly, including where I'd harden the security next."

**Delivery tips:**
- Rehearse #5 and #6 until they're smooth — those are the parts that sound like a real engineer.
- Never use #6 to brag; use it to show self-awareness and debugging skill.
- If asked "is it production-ready?" answer: **"No, and I wouldn't claim it is. It's a portfolio project. I know the security gaps and testing gaps, and I can walk you through how I'd close them."**

---

# 9. Project Weaknesses → How to Handle Them

| # | Weakness | Mention it? | If asked, say… | Learn to defend it |
|---|----------|-------------|----------------|--------------------|
| 1 | `SecurityConfig` is `permitAll` + CSRF disabled | **Volunteer it** | "Authentication exists at the app/session level, but the Spring Security filter chain is open and CSRF is off. For a portfolio I'd harden it: enable the filter chain, require roles on APIs, re-enable CSRF for state-changing calls." | Build a secure version: add `SecurityFilterChain` with `requestMatchers` + role rules + CSRF, and a role-annotated controller. |
| 2 | `TestController` debug backdoor + plaintext password reset | **Volunteer (don't hide)** | "A leftover debug endpoint lets you reset the admin password to a known value — I'd remove it (or `@Profile` it) and add a real password-change flow." | Remove it; add `/change-password` using `PasswordEncoder`. |
| 3 | Hardcoded secrets (Gemini key, DB password, Stripe keys, `credentials.json`) | **Volunteer as a lesson** | "I made the classic mistake of committing keys. I now use env vars / placeholders — see my `.env.example` — and I know the first step if anything ever leaks is rotating the credential." | Explain env vars, `.gitignore`, secret rotation. |
| 4 | AI live demo breaks (invalid key); suggestion endpoint 405 | **Mention the key, not the bug** | "The Gemini integration works in code but the key needs rotating, so I'd show you the prompt and the fallback rather than a live call." | Replace the key in local dev so you *can* demo live if wanted. |
| 5 | Broken pages: `/home`, `/admin/attendance`, `/emp-portal/payroll` (new hires) | **Be aware; fix before portfolio** | If asked: "Those are known gaps — attendance isn't implemented, and the payroll view had a null-handling bug I can fix." | Fix the null-unboxing bug (one-line guard) so at least the payroll page stops crashing. |
| 6 | Only one test (context load) | **Volunteer** | "Test coverage is the thing I'd add first — one context test exists. I'd add service tests for payroll math and auth." | Write a `PayrollServiceTest` for the calc + an `AuthService` test. |
| 7 | `double` for money | **Acknowledge if asked** | "I used `double` for simplicity, but I know that's a rounding hazard — production would use `BigDecimal`/`DECIMAL`." | Refactor money fields to `BigDecimal`. |
| 8 | Dual password columns (`users.password` + `employees.password`) | **Acknowledge** | "The schema has two places a password can live, which is confusing — the fix is one auth source." | Normalize to one `users` table. |
| 9 | Hardcoded dashboard stats / stub report endpoints | **Be honest when asked** | "The KPI cards are live; two statistics values are sample data, and report export is a stub I didn't finish." | Implement the aggregation query for real stats. |
| 10 | No payments persistence | **Acknowledge** | "Payments are test-mode and ephemeral — Stripe owns the transaction. A real version would add webhooks and a payments table." | Add a `payments` entity + webhook handler. |
| 11 | Real people's photos in `static/images` | **Fix (don't discuss)** | N/A — just remove/replace before publishing. | Use placeholder avatars. |
| 12 | `schema.sql` vs `db/migration` conflict (migrations not wired up) | **Acknowledge if asked** | "There's a schema.sql and a migration folder, but Flyway isn't wired in — so schema comes from `ddl-auto`. A real project would pick one strategy." | Add Flyway (or delete `schema.sql`) and make the doc match reality. |

---

# 10. Final Project Positioning

> **"A full-stack ERP demo built with Spring Boot 3, Spring Data JPA, and MySQL that demonstrates a layered backend architecture, normalized relational database design, session-based role authentication, and integration with external APIs — including real-time WebSocket updates, a Stripe payment flow, and a Gemini AI helper — with honestly documented limitations."**

Why this wording:
- **"full-stack ERP demo"** — truthful; ERP is the domain; "demo" pre-empts the production question.
- **"layered backend architecture"** — the Controller→Service→Repository stack is genuinely the project's backbone.
- **"normalized relational database design"** — 9+ entities with clear 1:M relations is a real strength.
- **"session-based role authentication"** — accurate; and you'll volunteer the gaps.
- **"external API integrations"** — Stripe + Gemini are real, visible third-party integrations.
- **"honestly documented limitations"** — the differentiating credibility move.

**Do NOT position it as:** "production-ready enterprise software," "a Stripe payments product," or "an AI-powered HR system" — each overclaims and invites a probe you can't pass.

---

# 11. Portfolio Action Plan

Ordered so each step makes the next one safer. **Do not push to GitHub until step 4.**

### 1. Understand
- Re-read `docs/01-codebase-overview.md` and `docs/02-feature-audit.md` so you can narrate every flow you'll show.
- Trace the 8 showcase features end-to-end in the code (controller → service → repo → table) until you could draw each on a whiteboard.

### 2. Fix (highest impact, lowest effort)
- Fix the `/emp-portal/payroll` null-crash (guard the primitive `double` / return zero) so the payroll demo never 500s.
- Remove or `@Profile("dev")` the `TestController` debug endpoints.
- Replace real employee photos with placeholder avatars (delete `static/images/2501–2507.*`).
- Delete the broken `settings.html` nav links or wire the three settings APIs to return sane defaults (or hide the page).

### 3. Test
- Write `PayrollServiceTest` for the salary calculations (net pay with known inputs).
- Write `AuthServiceTest` for login success/failure.
- Add a `WorkTaskService` flow test (create → complete → query).
- Run `mvnw test` and make sure the suite is green before you claim anything.

### 4. Clean (security, per `docs/04-github-readiness.md`)
- Remove secrets: env-var placeholders in `application.properties`, delete `credentials.json` + `gemini-credentials.json`, remove hardcoded Gemini key, scrub `payroll-slip.html` literal.
- Delete `uploads/*.zip` backup archives.
- Update `.gitignore` (add `uploads/`, `.env`, logs, credential files).
- Add `.env.example` with placeholders only.
- Optionally rotate the Gemini key with a fresh local one so live AI works for your own demos.

### 5. Screenshot
- Capture the 8 screenshots from §2 (payroll PDF, task flow, login/dashboards, leave+AI badge, Stripe, dashboard chart).
- Remove any that show real people or real data.
- Keep 5–6 best; put them in `docs/screenshots/`.

### 6. Document
- Write the README using the template in `docs/04-github-readiness.md` §8 (features, known limitations, env vars, run instructions, screenshots).
- Write `docs/02` and `docs/03` are done; keep `docs/05` (this) as your private interview script — do not commit this file if you don't want interviewers to see your strategy (optional; it's safe content, but your call).

### 7. Push to GitHub
- Follow `docs/04-github-readiness.md` §9 exactly: `git init` → `.gitignore` in place → `git add` explicit paths → verify with `git status` + `git diff --cached --name-only` → `git grep -E 'AIza|sk_|pk_|PRIVATE KEY'` returns nothing → commit → `git remote add origin <your-url>` → push.
- Public repo is fine now (nothing sensitive remains). Private repo + invite is also reasonable for job hunting.

### 8. Add to portfolio
- Link the GitHub repo with the 2–3 best screenshots + the §7 project description.
- Write a one-paragraph blurb using the §10 positioning; link docs/01 or the README for depth.
- On resumes, use §6 bullets (Strong but Honest for general apps; Technical for backend roles).

### 9. Prepare interview questions
- Practice the §8 answer out loud 2–3 times.
- Drill the §3 "Interview Questions" lists for your top 3 features.
- Prep answers for the §9 table (especially #1 security, #3 secrets, #6 testing).
- Prepare to draw the task/completion/query ER diagram and the payroll calc on a whiteboard or shared screen.
