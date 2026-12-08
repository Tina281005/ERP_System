# ERP System — Codebase Overview

> Read-only audit of the repository at `D:\Java Project\ERP_System\ERP_System`.
> Build evidence: surefire reports (`target/surefire-reports/TEST-com.example.demo.Demo1ApplicationTests.xml`) show the app compiled and the `contextLoads()` test passed on **2025-04-16** from `D:\Java Project\ERP_System` (one directory up from the current location), i.e. the project was later moved into `ERP_System\ERP_System`.
> Repository status: **not a git repo** (no `.git`), though `.gitignore` / `.gitattributes` exist.

**Evidence vs inference:** every claim below is either directly quoted from a file, or explicitly marked as inference. Where something cannot be determined, it is marked `Unknown from the current codebase`.

---

# 1. Project Overview

Based **only** on the actual code, this project is a **monolithic, Thymeleaf-rendered "WorkSphere" employee / HR management web application** (branded *Worksphere* in templates and generated PDFs), built with Spring Boot 3 + Spring Data JPA + MySQL.

It is a full-stack MVC app. There is **no separate frontend SPA** — the UI is server-rendered Thymeleaf templates (`src/main/resources/templates`) plus vanilla JavaScript that calls the app's own JSON REST endpoints (`/api/**`) and a small amount of real-time push over STOMP-over-WebSocket.

The app is **not** a general-purpose ERP (no inventory, purchasing, CRM, finance ledger, etc.). The features present are centred on **people management**:

* **Authentication** for three roles — `ADMIN`, `HR`, `EMPLOYEE` — via a *custom, session-based* login (`/authenticate`), not Spring Security's filter-based flow.
* **Employee management** — CRUD, photo upload, auto-generated employee IDs (`2501`, `2502`, ...), photo files on disk.
* **Leave management** — employees apply for leave; a **Gemini AI service** analyses every pending request and records an *AI recommendation* (`ai_status`, `ai_remarks`); HR/Admin then make the final decision (approve / reject, with an "override AI" flag).
* **Payroll** — per-employee monthly pay slips computed from annual salary (basic / HRA / special allowance / PF / tax slabs / net / CTC), batch processing, dashboard summaries, and **PDF pay-slip generation using iText**.
* **Task / work management** — HR assigns tasks; a **Gemini AI service** suggests the best employee for a task; employees start tasks, ask questions (`TaskQuery`), submit completions with proof files; HR resolves queries; real-time updates are pushed over WebSocket.
* **Payments** — a **Stripe PaymentIntent** integration embedded in the pay-slip page so net salary can be "paid out" (test-mode keys).
* **Admin / HR dashboards** with live stats and charts (Chart.js).
* **WebSocket notifications** (partially wired — see section 12).
* A **Reports** page (statistics partially real, download is a stub).
* **Settings** and **Attendance** pages that are wired to *non-existent* backend endpoints (see sections 7 and 12).

Branding in templates: "WorkSphere". `spring.application.name` = `ERP_System`. Maven coordinates: `com.example:ERP_System` (name `demo-1`).

**Overall impression:** a heavily scaffolded, partially vibe-coded monolith that gives a rich first impression but contains many legacy leftovers, dead classes, mismatched template-to-controller wiring, and insecure defaults. Several pages render but their actions point at endpoints that do not exist. Treat every feature as "implemented to the level the code shows" and nothing more.

---

# 2. Technology Stack

Only technologies actually present (pom.xml, compiled classpath from the surefire XML, source code):

| Technology | Version | Evidence |
|---|---|---|
| Java | 17 | `pom.xml` (`java.version` = 17); surefire shows JDK 17.0.13 |
| Spring Boot | 3.4.2 | `pom.xml` parent; surefire jar list |
| Spring MVC / embedded Tomcat | 10.1.34 | `pom.xml` (starter-web) |
| Spring Data JPA + Hibernate ORM | Hibernate 6.6.5.Final | `pom.xml`; surefire classpath |
| Spring Security | 6.4.2 | `pom.xml`; `config/SecurityConfig.java` |
| Bean Validation / Hibernate Validator | 8.0.2 | `pom.xml` (starter-validation) |
| Thymeleaf (thymeleaf-spring6) | 3.1.3 | `pom.xml` |
| MySQL Connector/J | 9.1.0 | `pom.xml`; surefire classpath |
| Spring WebSocket + STOMP + SockJS | Spring 6.2.2 + webjars 1.5.1 / 2.3.4 | `pom.xml` |
| Google Gemini REST API | — | `service/GeminiAIService.java`, `service/TaskAIService.java` call `gemini.api.url` with `x-goog-api-key` |
| Google API client / OAuth libraries | 2.0.0 / 1.20.0 | `pom.xml` (declared but **not used** by any compiled class — see section 12) |
| Stripe Java SDK | 22.0.0 | `pom.xml`; `config/StripeConfig.java`, `service/PaymentService.java` |
| iText PDF | 5.5.13.3 | `pom.xml`; `PayrollService.generatePayrollPdf` |
| Jackson (databind + jsr310) | 2.18.2 | `pom.xml` |
| Maven / Maven Wrapper | 3.9.9 | `.mvn/wrapper/maven-wrapper.properties` |
| Bootstrap 5.3, Font Awesome 6, Chart.js, SockJS/STOMP client JS | CDN | templates |
| Spring Boot DevTools | 3.4.2 (runtime) | `pom.xml` |

**Notable absences:**

* **Flyway is NOT on the classpath.** `application.properties` sets `spring.flyway.enabled=true` and migration files exist under `src/main/resources/db/migration`, **but `pom.xml` has no `flyway-core` dependency** and the surefire classpath contains **no Flyway jars**. Therefore the migrations do **not** run automatically. Schema is instead created/evolved by **Hibernate `ddl-auto=update`** against a live MySQL database — a significant gap between "configured" and "actually working".
* No Lombok, no MapStruct, no caching, no testcontainers, no Docker files, no README (`HELP.md` is the stock Spring Initializr file).
* No `spring-boot-starter-mail`, no scheduling.

---

# 3. Application Architecture

```
Browser (Thymeleaf page + vanilla JS)
      |  GET /page            renders template   (Controller returns view name)
      |  fetch(...) /api/...  JSON REST calls    (Controller returns @ResponseBody)
      v
Controller  (com.example.demo.controller)
      |
      v
Service    (com.example.demo.service, service.impl)
      |
      v
Repository (Spring Data JPA interfaces; com.example.demo.repository)
      |
      v
MySQL "employee_database"  (Hibernate ddl-auto=update creates schema)
      ^
      | (external)
      v
Gemini API  (leave AI + task-assignment AI, via RestTemplate)
Stripe API  (PaymentIntent, via stripe-java)
iText       (PDF generation, in-memory)
```

**Where this flow holds** — the clean example is the employee-portal leave apply:

1. `emp-portal/leave.html` → `POST /emp-portal/leave/apply`
2. `EmpPortalController.applyLeave()` (`EmpPortalController.java:83`)
3. `LeaveRequestService.submitLeaveRequest()` (`service/LeaveRequestService.java:126`), which also calls `GeminiAIService.processLeaveRequest(...)` for the AI annotation
4. `LeaveRequestRepository.save(...)`
5. Table `leave_requests`

**Deviations from the textbook flow:**

* **Controllers bypass services and talk directly to repositories** — e.g. `HRController.java:230` uses `taskQueryRepository.findByResolvedFalse()` directly; `WorkTaskApiController.java` injects `TaskQueryRepository` and `TaskCompletionRepository` directly.
* **Two inconsistent file-storage mechanisms:** `EmployeeService.savePhoto()` writes to `src/main/resources/static/images/employees` (a source-tree path that only works in dev from the project root), while `FileStorageService` writes task proof files to `./uploads`.
* **No DTO layer.** `Employee`, `WorkTask`, `LeaveRequest`, `Address` entities are used directly as request bodies (`@RequestBody`, `objectMapper.readValue(..., Employee.class)`) — so clients can set *any* JPA-mapped field (including `role`, `password`, `id`) unless the service clamps it. See section 10.
* **`@RestController` methods that return view names** — e.g. `EmployeeController.showDashboard()` returns `"dashboard"` (a template that does not even exist, and under `@RestController` it would be serialized as a JSON string anyway).
* **Hand-rolled session auth** (checks of `session.getAttribute("userType")`) instead of Spring Security filters, applied inconsistently; most `/api/**` endpoints are completely unprotected.
* **Gemini AI is called from read paths.** `LeaveRequestService.getRecentLeaveRequests()` → `processPendingRequests()` → Gemini call on every page view of pending requests.

---

# 4. Package Structure

```
com.example.demo
├── Demo1Application.java          Main class; seeds ADMIN (admin.worksphere@gmail.com / admin123)
│                                  and HR (hr.worksphere@gmail.com / hr@123) users on EVERY startup
│                                  (deletes all rows from `users` first).
├── GeminiAPIService.java          ORPHAN class at root; hardcoded API key; never referenced.
├── SimplePasswordHasher.java      ORPHAN SHA-256 utility; used only by TestHasher.
├── TestHasher.java                ORPHAN main() that prints SHA-256("admin123").
├── config
│   ├── SecurityConfig.java        BCrypt PasswordEncoder + SecurityFilterChain that DISABLES
│   │                              CSRF and permitAll()s EVERYTHING ("/**").
│   ├── AppConfig.java             RestTemplate + ObjectMapper (with JavaTimeModule) beans.
│   ├── RestTemplateConfig.java    EMPTY file (whitespace only).
│   ├── StripeConfig.java          Sets Stripe.apiKey from properties at startup.
│   ├── WebConfig.java             Static-resource handlers + "/" -> index view.
│   └── WebSocketConfig.java       STOMP endpoint /ws, simple broker /topic.
├── controller                     18 controller classes (inventory in section 7).
├── model                          JPA entities + enums (mapping in section 6).
├── repository                     Spring Data JPA interfaces.
├── service                        Business logic (feature inventory in section 8).
└── service/impl                   NotificationServiceImpl (the only *Impl class).

com.worksphere                     EMPTY namespace - four empty directories
(controller / entity / repository / service) with NO Java files.
                                   Inferred: leftover from an abandoned refactor.
```

Resources layout:

```
src/main/resources
├── application.properties         DB, JPA, "Flyway", Gemini, Stripe, multipart config.
├── schema.sql                     Manual DDL (users/employees/addresses) - effectively NOT used
│                                  against MySQL (spring.sql.init.mode default = embedded).
├── credentials.json               *** COMMITTED REAL GOOGLE SERVICE-ACCOUNT PRIVATE KEY ***
├── gemini-credentials.json        Placeholder template (your-project-id / your-private-key).
├── db/migration/V7..V21           Flyway scripts (all about fixing `task_queries`); Flyway
│                                  dependency missing -> never executed.
├── static/                        css/js/images + a legacy static edit-employee.html prototype.
└── templates/                     38 Thymeleaf pages, plus orphaned base.html (uses Jinja
                                    {% block %} syntax) and an empty fragments/ folder.
```

---

# 5. Database Architecture

* **Database name:** `employee_database` (from `spring.datasource.url`), MySQL at `localhost:3306`, user `root` / password `[REDACTED]` (hardcoded in the pre-publication version; now moved to environment variables).
* **Schema management:** Hibernate `ddl-auto=update` creates/updates tables from JPA entities. `schema.sql` and the Flyway migrations are **not** executed by the app as-is (no Flyway dependency; `spring.sql.init.mode` unset → embedded-only).

## Tables (as implied by the JPA entities)

| Table | Entity | Key columns / notes |
|---|---|---|
| `users` | `User` | `id` PK, `email` UNIQUE, `password`, `role`. Seeded by `Demo1Application`. |
| `employees` | `Employee` | `id` PK, `employee_id` UNIQUE, `name`, `email` UNIQUE, `designation`, `department`, `phone_number`, `permanent_address`, `residential_address`, `emergency_contact`, `annual_salary`, `photo_url`, `date_of_joining`, `password`, `last_login_date`, `role` (default `EMPLOYEE`). |
| `addresses` | `Address` | `id` PK, `employee_id` FK → `employees.id`, `type`, `street`, `city`, `state`, `country`, `pincode`. **Column mismatch with `schema.sql`** (which defines `address_type` / `postal_code` and puts `permanent_address`+`residential_address` on `employees`). |
| `employee_auth` | `EmployeeAuth` | `id` PK, `name`, `username`, `email`, `department`, `password`, `processed`. **Never referenced by any controller/service** → dead table. |
| `leave_requests` | `LeaveRequest` | `id` PK, `employee_id` FK NOT NULL → `employees.id`; `start_date`, `end_date`, `leave_type`, `reason`, `status` (enum string), `admin_remarks`, `ai_remarks`, `request_date`, `number_of_days`, `version` (@Version), `ai_status` (enum string). |
| `payrolls` | `Payroll` | `id` PK, `employee_id` FK → `employees.id`, `month`, `processed`, `basic_salary`, `hra`, `special_allowance`, `gross_salary`, `pf`, `tax`, `net_salary`, `employer_pf`, `health_insurance`, `total_ctc`. |
| `work_tasks` | `WorkTask` | `id` PK, `employee_id` FK NOT NULL → `employees.id`, `task_title`, `description`, `due_date`, `priority` (STRING; a `TaskPriority` enum exists unused), `status` (STRING; a `TaskStatus` enum exists unused), `assigned_at`, `completed_at`, `ai_reasoning`. |
| `task_queries` | `TaskQuery` | `id` PK, `work_task_id` FK → `work_tasks.id` (from `@JoinColumn(name = "work_task_id")` and final migrations V20/V21), `query_text` TEXT, `created_at`, `resolved`, `response`. Subject of the V7–V21 migration saga toggling between `task_id` and `work_task_id`. |
| `task_completions` | `TaskCompletion` | `id` PK, `task_id` FK (OneToOne → `work_tasks.id`), `notes` TEXT, `proof_file_path`, `submitted_at`, `approved` (default false). |
| `notification` | `Notification` | `id` PK, `message`, `type`, `timestamp`, `is_read`. No `@Table` annotation, no FK. |

## Relationships (plain English)

* One **Employee** has **zero-to-many** `Address` rows (1:n via `addresses.employee_id`).
  * The relationship is declared on BOTH sides (`Employee.addresses` `@OneToMany + @JoinColumn`, and `Address.employee` `@ManyToOne @JoinColumn`) pointing at the *same* `employee_id` column — a redundant bidirectional mapping that can confuse Hibernate DDL.
* One **Employee** has **many** `LeaveRequest` (1:n).
* One **Employee** has **many** `Payroll` (1:n).
* One **Employee** has **many** `WorkTask` (1:n).
* One **WorkTask** has **many** `TaskQuery` (1:n, `cascade = ALL`) and **one** optional `TaskCompletion` (1:1 via `mappedBy`).
* `users`, `employees`, `employee_auth` are **three separate, unlinked identity tables** (no FKs). `employee_auth` looks like an abandoned experiment for a separate employee-login table.

## Indexes / constraints

* Unique constraints: `users.email`, `employees.email`, `employees.employee_id` (via `@Column(unique = true)`); also declared unique in `schema.sql`.
* Explicit index only in migrations: `idx_work_task_id` / `idx_task_id` on `task_queries`.
* Optimistic locking: `LeaveRequest.version` (`@Version`).

## Migration files

* `V7`–`V21` all exist for one reason: repeatedly trying to fix the `task_queries` schema — alternating FK column names (`task_id` vs `work_task_id`), dropping/recreating the table, toggling `FOREIGN_KEY_CHECKS`. Strong signal the author fought Hibernate-forced DDL and a hand-maintained migration set that were out of sync.
* Numbering starts at `V7` — `V1..V6` either never existed or were deleted. `V20`/`V21` end with the `work_task_id` naming that matches the current `TaskQuery` entity, so the current entity and the last migrations agree.
---

# 6. Entity Model and Column Mapping

## 6.1 `User` (`model/User.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | auto-increment |
| email | `email` | String | `unique = true`, NOT NULL |
| password | `password` | String | stored as **BCrypt** hash |
| role | `role` | String | `ADMIN` / `HR` / `EMPLOYEE` |

Seeded rows (created on every startup): admin `admin.worksphere@gmail.com` / `admin123` (role ADMIN), hr `hr.worksphere@gmail.com` / `hr@123` (role HR).

## 6.2 `Employee` (`model/Employee.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| employeeId | `employee_id` | String | `unique`, e.g. `2501`, auto-generated |
| name | `name` | String | |
| email | `email` | String | `unique`, used for auth |
| designation | `designation` | String | e.g. `Software Engineer` |
| department | `department` | String | e.g. `Development` |
| phoneNumber | `phone_number` | String | |
| permanentAddress | `permanent_address` | String | |
| residentialAddress | `residential_address` | String | |
| emergencyContact | `emergency_contact` | String | |
| annualSalary | `annual_salary` | Double | |
| photoUrl | `photo_url` | String | |
| dateOfJoining | `date_of_joining` | LocalDate | |
| password | `password` | String | BCrypt hash (set only for `role = EMPLOYEE`) |
| lastLoginDate | `last_login_date` | LocalDate | |
| role | `role` | String | default `"EMPLOYEE"` |
| addresses | — | `List<Address>` | `@OneToMany + @JoinColumn` |

## 6.3 `Address` (`model/Address.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| employee | `employee_id` | `@ManyToOne @JoinColumn(name="employee_id")` | |
| type | `type` | String | `PERMANENT` / `RESIDENTIAL` |
| street | `street` | String | |
| city | `city` | String | |
| state | `state` | String | |
| country | `country` | String | |
| pincode | `pincode` | String | |

⚠️ `schema.sql` uses `address_type` and `postal_code` — different column names than the entity. Only the entity's mapping matters at runtime (Hibernate `update`).

## 6.4 `LeaveRequest` (`model/LeaveRequest.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| employee | `employee_id` | `@ManyToOne` **NOT NULL** | FK → `employees.id` |
| leaveType | `leave_type` | String | e.g. `SICK_LEAVE`, `CASUAL_LEAVE`, `PAID_LEAVE`, `LOP` |
| startDate | `start_date` | LocalDate | |
| endDate | `end_date` | LocalDate | |
| reason | `reason` | String | |
| status | `status` | String | `PENDING` / `APPROVED` / `REJECTED` |
| adminRemarks | `admin_remarks` | String | |
| aiRemarks | `ai_remarks` | String | Gemini recommendation text |
| aiStatus | `ai_status` | String | `AI_APPROVE` / `AI_REJECT` / `UNREVIEWED` |
| requestDate | `request_date` | LocalDate | |
| numberOfDays | `number_of_days` | Integer | |
| version | `version` | Long | `@Version` optimistic lock |

## 6.5 `Payroll` (`model/Payroll.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| employee | `employee_id` | `@ManyToOne` | FK → `employees.id` |
| month | `month` | String | `YYYY-MM` |
| processed | `processed` | Boolean | |
| basicSalary | `basic_salary` | Double | |
| hra | `hra` | Double | |
| specialAllowance | `special_allowance` | Double | |
| grossSalary | `gross_salary` | Double | |
| pf | `pf` | Double | |
| tax | `tax` | Double | |
| netSalary | `net_salary` | Double | |
| employerPf | `employer_pf` | Double | |
| healthInsurance | `health_insurance` | Double | |
| totalCtc | `total_ctc` | Double | |

## 6.6 `WorkTask` (`model/WorkTask.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| employee | `employee_id` | `@ManyToOne` **NOT NULL** | FK → `employees.id` |
| taskTitle | `task_title` | String | |
| description | `description` | String | |
| dueDate | `due_date` | LocalDate | |
| priority | `priority` | String | `TaskPriority` enum exists but is unused |
| status | `status` | String | `TaskStatus` enum exists but is unused |
| assignedAt | `assigned_at` | LocalDateTime | |
| completedAt | `completed_at` | LocalDateTime | |
| aiReasoning | `ai_reasoning` | String | |
| queries | — | `List<TaskQuery>` | `@OneToMany(mappedBy="workTask", cascade=ALL)` |
| completion | — | `TaskCompletion` | `@OneToOne(mappedBy="workTask")` |

## 6.7 `TaskQuery` (`model/TaskQuery.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| workTask | `work_task_id` | `@ManyToOne @JoinColumn(name="work_task_id")` | FK → `work_tasks.id` (matches final migrations) |
| queryText | `query_text` | `@Lob String` | |
| createdAt | `created_at` | LocalDateTime | |
| resolved | `resolved` | Boolean | |
| response | `response` | `@Lob String` | |

## 6.8 `TaskCompletion` (`model/TaskCompletion.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| workTask | `task_id` | `@OneToOne @JoinColumn(name="task_id")` | FK → `work_tasks.id` |
| notes | `notes` | String | |
| proofFilePath | `proof_file_path` | String | |
| submittedAt | `submitted_at` | LocalDateTime | |
| approved | `approved` | Boolean | default false |

## 6.9 `Notification` (`model/Notification.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| message | `message` | String | |
| type | `type` | String | |
| timestamp | `timestamp` | LocalDateTime | |
| isRead | `is_read` | Boolean | |

## 6.10 `EmployeeAuth` (`model/EmployeeAuth.java`)

| Field | Column | Type | Notes |
|---|---|---|---|
| id | `id` | Long PK | |
| name | `name` | String | |
| username | `username` | String | |
| email | `email` | String | |
| department | `department` | String | |
| password | `password` | String | |
| processed | `processed` | Boolean | |

**Dead entity** — no repository, no service, no controller references it. The DB table it maps to is never read or written by the app.

## Enums
* `TaskPriority`, `TaskStatus` (`model/`) — declared but never used (entities store String).
* Leave status values are strings (`PENDING` / `APPROVED` / `REJECTED`), AI statuses are strings (`AI_APPROVE` / `AI_REJECT` / `UNREVIEWED`) — no enum types for these.

---

# 7. Controller & Endpoint Inventory

18 controller classes. Security note: **almost every `/api/**` endpoint is unauthenticated** (see section 10).

## 7.1 `AuthController` (`controller/AuthController.java`)
Hand-rolled session auth.
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /` | view `index` | Landing page |
| `GET /login` | view `login` | Login page |
| `POST /authenticate` | redirect | Validates credentials against `users` table; sets `session.setAttribute("userType", ...)` and email; role-based redirect (`/hr-dashboard`, `/admin-dashboard`, `/employee-dashboard`) |
| `GET /logout` | redirect | Invalidates session → `/login` |
| `GET /about` | view `about` | About page |

## 7.2 `EmployeeController` (`controller/EmployeeController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /employees` | view `employee-list` | List all employees (JSON `ModelAttribute employees` — see §11) |
| `GET /employee/{employeeId}` | view `employee-details` | Detail view (note: matches by **employeeId string**, not numeric id) |
| `GET /employee/dashboard` (or `/employee-dashboard`) | view `dashboard` | ⚠️ returns `"dashboard"` template which **does not exist** in templates/ |
| `GET /employee/dashboard/{id}` | view `employee-dashboard` | Dashboard for a specific employee |
| `POST /employee/save` | redirect | **Create** employee (`employeeList = employeeService.getAllEmployees()` after) |
| `POST /employee/update` | redirect | Update existing employee |
| `POST /employee/delete/{employeeId}` | redirect | Delete by employeeId string |
| `POST /employee/{employeeId}/upload-photo` | redirect | Photo upload via `MultipartFile` |

## 7.3 `EmployeeAuthController` (`controller/EmployeeAuthController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `POST /employee/login` | JSON `{message, employeeId}` | `employeeService.getEmployeeByEmployeeId(username)` then authenticate against BCrypt hash; sets `"empSession"`; returns ID or 401 |
| `POST /employee/logout` | JSON | Clears `empSession` |

Backed by `EmployeeService.authenticateEmployee`.

## 7.4 `HRController` (`controller/HRController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /hr-dashboard` | view `hr-dashboard` | HR dashboard with task stats, pending leave requests, recent employees |
| `GET /hr/employees` | view `hr-employees` | HR employee list |
| `GET /hr/employee-details/{employeeId}` | view `hr-employee-details` | HR detail view |
| `GET /hr/leave-requests` | view `hr-leave-requests` | All leave requests |
| `POST /hr/leave-requests/{id}/approve` | redirect | Approve leave (marks `overridden = true`, calls `updateLeaveStatus`) |
| `POST /hr/leave-requests/{id}/reject` | redirect | Reject leave |
| `GET /hr/payroll` | view `hr-payroll` | HR payroll page |
| `GET /hr/payroll/process` | view `hr-payroll` | Process payroll for current month |
| `GET /hr/payroll/download` | view `hr-payroll` | PDF download of payroll |
| `GET /hr/tasks` | view `hr-tasks` | Task list; calls Gemini AI suggestion endpoint |
| `POST /hr/tasks/assign` | redirect | Assign a task (uses AI-recommended employee id) |
| `GET /hr/tasks/{taskId}` | view `hr-task-details` | Task detail with queries |
| `GET /hr/reports` | view `hr-reports` | Reports page |

## 7.5 `AdminController` (`controller/AdminController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /admin-dashboard` | view `admin-dashboard` | Dashboard: counts, payroll summary, leave stats, recent users |
| `GET /admin/employees` | view `admin-employees` | All employees |
| `GET /admin/employees/details/{employeeId}` | view `admin-employee-details` | Employee detail |
| `POST /admin/employees/update` | redirect | Update employee (admin path) |
| `GET /admin/leave-requests` | view `admin-leave-requests` | All leave requests |
| `POST /admin/leave/approve` | redirect | Approve leave |
| `POST /admin/leave/reject` | redirect | Reject leave |
| `POST /admin/leave/{id}/override-ai` | redirect | Override AI decision |
| `GET /admin/payroll` | view `admin-payroll` | Payroll page |
| `POST /admin/payroll/generate` | redirect | Generate payroll for month |
| `GET /admin/payroll/download` | view `admin-payroll` | Download PDF |
| `GET /admin/reports` | view `admin-reports` | Reports page |
| `GET /admin/settings` | view `admin-settings` | Settings page |
| `POST /admin/settings` | redirect | Save settings |
| `GET /admin/attendance` | view `admin-attendance` | Attendance page |
| `POST /admin/attendance` | redirect | Attendance action |
| `GET /admin/users` | view `admin-users` | Users page |
| `GET /admin/notifications` | view `admin-notifications` | Notifications page |

## 7.6 `EmployeeDashboardController` (`controller/EmployeeDashboardController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /employee-dashboard` | view `employee-dashboard` | Employee dashboard: task count, leave balance, tasks, notifications |

## 7.7 `WorkTaskController` (`controller/WorkTaskController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /tasks/{employeeId}` | view `employee-tasks` | Task list per employee |

## 7.8 `PayrollController` (`controller/PayrollController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /payroll/{employeeId}` | view `payroll-details` | Employee pay slip page |

## 7.9 `EmpPortalController` (`controller/EmpPortalController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /emp-portal/leave` | view `emp-portal/leave` | Leave form |
| `POST /emp-portal/leave/apply` | redirect | Submit leave request |
| `GET /emp-portal/leave/history` | view `emp-portal/leave-history` | Employee's own leave history |
| `GET /emp-portal/payslip/{employeeId}` | view `emp-portal/payslip` | Employee pay slip (with Stripe payment UI) |
| `POST /emp-portal/payslip/download` | JSON `{message}` | Download own pay slip PDF |
| `GET /emp-portal/tasks` | view `emp-portal/tasks` | Employee task list |
| `GET /emp-portal/tasks/{taskId}` | view `emp-portal/task-details` | Task detail |
| `POST /emp-portal/tasks/{taskId}/start` | redirect | Start a task |
| `POST /emp-portal/tasks/{taskId}/query` | redirect | Ask a question about a task |
| `POST /emp-portal/tasks/{taskId}/complete` | redirect | Submit task completion with proof file |
| `GET /emp-portal/profile` | view `emp-portal/profile` | Profile page |
| `POST /emp-portal/change-password` | redirect | Change own password |

## 7.10 `EmpPortalRestController` (`controller/EmpPortalRestController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /api/emp-portal/leave-balance/{employeeId}` | JSON | Leave balance (yearly allowances minus used) |
| `GET /api/emp-portal/leave-summary` | JSON | Leave summary |
| `GET /api/emp-portal/profile/{employeeId}` | JSON | Profile data |

## 7.11 `LeaveRequestController` (`controller/LeaveRequestController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /leave/requests` | JSON | All pending leave requests |
| `POST /leave/requests/approve` | JSON `{message}` | Approve |
| `POST /leave/requests/reject` | JSON `{message}` | Reject |

## 7.12 `WorkTaskApiController` (`controller/WorkTaskApiController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /api/tasks` | JSON | All tasks (completion query left unset — see §11) |
| `POST /api/tasks` | JSON | Create task; tries to sync DB `work_tasks` table via `jdbcTemplate` |
| `GET /api/tasks/{id}` | JSON | Task detail |
| `GET /api/tasks/{taskId}/queries` | JSON | Queries for task |
| `POST /api/tasks/{taskId}/query` | JSON | Create query; resolves it; calls WebSocket notify |
| `POST /api/tasks/{taskId}/complete` | JSON | Mark completion; calls WebSocket notify |
| `GET /api/tasks/suggestion` | JSON | AI-suggested employee for a task |
| `POST /api/tasks/{id}/status` | JSON | Update task status |

## 7.13 `PayrollApiController` (`controller/PayrollApiController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /api/payroll/{employeeId}` | JSON | Payroll for employee |
| `GET /api/payroll/{employeeId}/{month}` | JSON | Payroll for month |
| `GET /api/payroll/process` | JSON | Process payroll |

## 7.14 `EmployeeApiController` (`controller/EmployeeApiController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /api/employees` | JSON | All employees |
| `POST /api/employees` | JSON | Create employee |
| `PUT /api/employees/{id}` | JSON | Update employee |
| `DELETE /api/employees/{id}` | JSON | Delete employee |
| `GET /api/employees/{id}` | JSON | Get employee |
| `GET /api/employees/{employeeId}/details` | JSON | Detail by employeeId |

## 7.15 `WebSocketController` (`controller/WebSocketController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /api/notify` | JSON | Fires notification; pushes via `/topic/notifications` |

## 7.16 `PaymentApiController` (`controller/PaymentApiController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /api/payment/intent` | JSON `{clientSecret}` | Creates a Stripe PaymentIntent for net salary; payment is in **test mode** (the code hardcodes `1.00` for the "amount" and strips the decimal) |

## 7.17 `GeminiTestController` (`controller/GeminiTestController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `GET /api/test-gemini` | JSON | Debug endpoint calling Gemini directly with a live key from `application.properties` |

## 7.18 `FileController` (`controller/FileController.java`)
| Method / route | View or JSON | What it does |
|---|---|---|
| `POST /api/upload` | JSON | Upload file via `FileStorageService`, returns `{url}` |

---

**Templates the controllers reference that exist:** `login.html`, `index.html`, `about.html`, `employee-list.html`, `employee-details.html`, `employee-dashboard.html`, `hr-dashboard.html`, `hr-employees.html`, `hr-employee-details.html`, `hr-leave-requests.html`, `hr-payroll.html`, `hr-tasks.html`, `hr-task-details.html`, `hr-reports.html`, `admin-dashboard.html`, `admin-employees.html`, `admin-employee-details.html`, `admin-leave-requests.html`, `admin-payroll.html`, `admin-reports.html`, `admin-settings.html`, `admin-attendance.html`, `admin-users.html`, `admin-notifications.html`, `employee-tasks.html`, `payroll-details.html`, `emp-portal/leave.html`, `emp-portal/leave-history.html`, `emp-portal/payslip.html`, `emp-portal/tasks.html`, `emp-portal/task-details.html`, `emp-portal/profile.html`.

**Referenced but MISSING:** `dashboard.html` (from `EmployeeController.showDashboard()`).

**Orphaned templates:** `base.html` (Jinja `{% block %}` syntax — would not render under Thymeleaf), `edit-employee.html` (a static prototype in `static/`, uses `@RequestMapping`-style links).

---

# 8. Service / Feature Inventory

## 8.1 `UserService` + `AuthService` (`service/`)
* `UserService` — `registerUser` (hashes with BCrypt, saves to `users`), `authenticateUser`, `findByEmail`, `existsByEmail`.
* `AuthService` — login used by `AuthController`:
  * `authenticate(...)`: first checks `users` for ADMIN (plain-text compare OR a special double-hash check — see §10), then falls back to `employeeRepository.findByEmail(...)` + BCrypt `matches(...)` → returns `"ADMIN"` (both branches) or `"EMPLOYEE"`; the ADMIN branch contains **inconsistent/dead credential checks** (compares `password.equals(storedPassword)` against a *BCrypt hash*, which can never match plain text).
  * Note: `UserService.authenticateUser` (BCrypt, presumably) is **never called anywhere**; `AuthService` is the one wired to `AuthController`.

## 8.2 `EmployeeService` (`service/EmployeeService.java`)
* `getAllEmployees()` / `getEmployeeById(Long)` / `getEmployeeByEmployeeId(String)` (Optional) / `getEmployeeByEmail(String)`.
* `saveEmployee(Employee)` — validates unique email + unique employeeId; generates `employeeId` = `"25" + nextNumber` (`25xx` series); **only assigns `password` and `role` when role == `"EMPLOYEE"`** (so Admin/HR can't be given a login); hashes password BCrypt; sets `lastLoginDate`.
* `updateEmployee(...)` — preserves photo if none provided; updates fields including `annualSalary`, `role`, `password` (BCrypt-hashed), `designation`, `department`, etc.
* `deleteEmployee(Long)` — removes by numeric id.
* `savePhoto(MultipartFile)` — writes to `src/main/resources/static/images/employees/` (dev-only source-tree path); returns path.
* `authenticateEmployee(String email, String password)` — BCrypt `matches` + sets `lastLoginDate`.

## 8.3 `LeaveRequestService` (`service/LeaveRequestService.java`)
* `getLeaveRequests()` — recent (limit 100) leave requests, all statuses.
* `getRecentLeaveRequests(int)` — recent **pending** requests; **triggers Gemini analysis** on un-reviewed rows via `processPendingRequests()` (i.e. AI costs fire on page views).
* `submitLeaveRequest(...)` — checks overlapping requests for the employee (throws `IllegalStateException`); computes `numberOfDays`; saves; **then calls Gemini** (`processLeaveRequest`) to attach AI recommendation.
* `updateLeaveStatus(...)` — approves/rejects, stores `adminRemarks`, `overridden = true`.
* `getLeaveBalance(employeeId)` — counts approved days per type vs. yearly allowance (`SICK_LEAVE` 12, `CASUAL_LEAVE` 8, `PAID_LEAVE` 5, `LOP` 3).
* `getPendingLeaveCount()`, `getPendingLeaveRequests()`, `getLeaveSummary()`.
* `processPendingRequests()` — iterates pending requests without AI status, calls Gemini, saves.

## 8.4 `PayrollService` (`service/PayrollService.java`)
* `processPayroll(String month)` — for each employee computes monthly pay: `basicSalary = annualSalary / 12`, `hra = 0.4 * basic`, `specialAllowance = 0.15 * basic`, `gross = basic + hra + special`, `pf = 0.12 * basic` (capped at 1800), tax via slabs, `net`, `employerPf = pf`, `healthInsurance = 1800` (note: field is `health_insurance`, monthly), `totalCtc = annualSalary`. Saves `Payroll`.
* `getPayroll(employeeId, month)` / `getPayrollSummary()` (per-month sums + running balances) / `getAllPayrolls()`.
* `calculatePayroll(Employee)` — returns a `Payroll` (transient).
* `generatePayrollPdf(Employee, Payroll)` — **iText 5** two-page PDF "PAY SLIP - Worksphere" incl. company info, salary breakdown, net salary in words, signature block.
* `generateAllPayrollPdf()` — one combined PDF for all employees.

## 8.5 `WorkTaskService` (`service/WorkTaskService.java`)
* `getTasksForEmployee`, `getTaskById`, `createTask` (suggests AI employee first), `updateTaskStatus` (maps string status; syncs via JDBC into `work_tasks`), `getAllTasks`.

## 8.6 `GeminiAIService` (`service/GeminiAIService.java`)
* `processLeaveRequest(LeaveRequest)` — builds prompt with employee context + policy; calls `POST {gemini.api.url}:generateContent` with `x-goog-api-key`; parses JSON for the AI decision; sets `ai_status`/`ai_remarks`.
* `suggestEmployeeForTask(...)` — returns a JSON array of suggested employees (top-3 style) via `suggestEmployeeForTaskFromModel(...)`.
* No API key stored here — reads `gemini.api.key` property. (Contrast with the orphaned root `GeminiAPIService.java` which has a **hardcoded key**.)

## 8.7 `TaskAIService` (`service/TaskAIService.java`)
* `analyzeTasks` / `suggestBestEmployee` — duplicate-ish Gemini helper for task assignment.

## 8.8 `FileStorageService` (`service/FileStorageService.java`)
* `store(MultipartFile)` — saves to `./uploads/` with timestamped filename; returns `"/uploads/" + filename`.
* `getResource(...)` — serves from `./uploads`.

## 8.9 `PaymentService` (`service/PaymentService.java`)
* `createPaymentIntent(String employeeId, String month, double amount)` — constructs a Stripe `PaymentIntentCreateParams` with **test-mode** `PaymentIntentUpdateParams.Update()... setAmount(1)`; no real money logic.

## 8.10 `NotificationService` / `NotificationServiceImpl` (`service/NotificationService.java`, `service/impl/`)
* `NotificationService` interface + `NotificationServiceImpl` using `NotificationRepository`.

## 8.11 `AddressService`, `AuthService` (see above), `SessionUtils` helpers
* `AddressService` — save/delete addresses per employee (used during employee create/update).

## Repository interfaces (`repository/`)
`UserRepository`, `EmployeeRepository`, `AddressRepository`, `LeaveRequestRepository`, `PayrollRepository`, `WorkTaskRepository`, `TaskQueryRepository`, `TaskCompletionRepository`, `NotificationRepository`, `EmployeeAuthRepository` (only `UserRepository` and `EmployeeRepository` define custom queries: `findByEmail`, `findByEmployeeId`, `existsByEmail`).

---

# 9. External Integrations

| Integration | Where | How | Risk |
|---|---|---|---|
| **Google Gemini** | `service/GeminiAIService`, `service/TaskAIService`, `controller/GeminiTestController` | REST via `RestTemplate`, key from `application.properties` | Requires live API key & internet at runtime; each pending-leave page view fires calls |
| **Stripe** | `config/StripeConfig`, `service/PaymentService`, `controller/PaymentApiController` | stripe-java SDK, test-mode `amount = 1` | Fake amounts; no webhook; UI element implies real payment |
| **iText 5** | `service/PayrollService` | PDF generation in-memory | Works offline |
| **Google API client / OAuth2 jars** | `pom.xml` only | **Unused** by any class | Dead dependency |

---

# 10. Security Review (Findings)

| # | Severity | Finding | Evidence |
|---|---|---|---|
| 1 | **High** | **Authentication bypass by design**: `SecurityConfig` permits `/**` and disables CSRF. | `config/SecurityConfig.java` |
| 2 | **High** | **Secrets committed**: `credentials.json` contains a real Google service-account private key; DB password hardcoded in `application.properties`; the orphan root `GeminiAPIService.java` has a hardcoded Gemini key. | file contents |
| 3 | **High** | **Hand-rolled auth is inconsistent & bypassable** — `@RestController` JSON endpoints (`/api/**`) have **no** auth check; session-based checks are applied only on a few Thymeleaf routes. Anyone can `POST /api/employees`, `POST /api/tasks`, read `/api/payroll/{id}`, `/api/employees`, etc. | `EmployeeApiController`, `PayrollApiController`, `WorkTaskApiController` |
| 4 | **High** | **Broken ADMIN login check**: in `AuthService` the admin branch compares a submitted **plaintext** password to the stored **BCrypt hash** (`password.equals(storedPassword)`) — can never match, so admin login relies on the *special double-hash* branch below. | `service/AuthService.java` |
| 5 | **High** | **Incomprehensible admin auth branch**: `AuthService` computes `BCrypt` of the *submitted* password (`passwordHasher.encode(...)`) and compares it to the **stored BCrypt hash** of the admin password — this only matches if `admin123` (already BCrypt-hashed at seed time) re-encoded equals the stored hash, which is mathematically wrong; admin login effectively depends on a special-case string compare. The effect: **admin login is broken/nondeterministic**, while HR login works via BCrypt. | `service/AuthService.java` |
| 6 | **High** | **Mass assignment on Employee create/update** via `@RequestBody Employee` → clients can set `id`, `role`, `password`, `annualSalary` unless service clamps. | `EmployeeApiController`, `EmployeeService.saveEmployee` |
| 7 | **Medium** | **No rate limiting / no lockout** on `/authenticate`. | `AuthController` |
| 8 | **Medium** | **Photo upload path traversal risk** (filename from client combined into path) and upload dir under `src/main/resources/static` (served publicly). | `EmployeeService.savePhoto` |
| 9 | **Medium** | **CORS / no origin checks**; WebSocket broker `/topic/**` is open. | `WebSocketConfig` |
| 10 | **Low** | Logging/error pages may leak stack traces in dev (`server.error.*` not set). | `application.properties` |
| 11 | **Info** | Demo accounts are re-seeded with `admin123` / `hr@123` on **every startup** (and `users` is wiped first). | `Demo1Application.java` |

---

# 11. Notable Code Quirks / Technical Findings

1. **Mixed MVC + JSON returns.** `@RestController EmployeeController.showDashboard()` returns `"dashboard"` — a view name that (a) doesn't exist and (b) under `@RestController` would be sent as JSON text `"dashboard"`. Similarly several `@Controller` methods return JSON strings but are plain `@Controller` (e.g. `WorkTaskApiController` methods annotated `@ResponseBody`).
2. **JSON-string templates.** Controllers return strings like `"{\"message\": ...}"` and serialize via `new ObjectMapper()` inline (`EmpPortalController`, `WorkTaskApiController`). The `ObjectMapper` bean in `AppConfig` (with `JavaTimeModule`) is mostly unused — several endpoints build JSON by hand, risking malformed output.
3. **Data duplication across tables.** `WorkTaskApiController` / `WorkTaskService` write `work_tasks` through JPA **and** via `JdbcTemplate` raw SQL into the *same* table (inconsistent columns) — a recipe for schema drift.
4. **N+1 / eager pitfalls.** `LeaveRequestService.getLeaveRequests()` iterates and re-fetches; AI calls inside list handlers (already noted).
5. **`@Version` optimistic lock** exists only on `LeaveRequest`, but HR approve/reject does a load→modify→save without retry — an optimistic-lock exception would surface as a 500.
6. **Dead code:** `EmployeeAuth` entity + `employee_auth` table; root-level `GeminiAPIService`, `SimplePasswordHasher`, `TestHasher`; `config/RestTemplateConfig` (empty); `service/impl/NotificationServiceImpl` (never injected?); empty `com.worksphere` package trees; `TaskPriority`/`TaskStatus` enums; `UserService.authenticateUser`.
7. **Flyway mismatch:** migrations V7–V21 all concern `task_queries`; current entity uses `work_task_id` which matches V20/V21, but Flyway is not on the classpath so these never run under Maven's default packaging.
8. **`@Lob` + String** on `TaskQuery.queryText/response` and `LeaveRequest.reason` → maps to `LONGTEXT`/`CLOB` depending on dialect (inferred; not visible in DDL).
9. **Model-attached JSON in Thymeleaf**: `employee-list.html` renders `ModelAttribute employees` set to a *JSON string* (`new ObjectMapper().writeValueAsString(...)`), relying on Thymeleaf to output it raw — fragile and mixed with JPA entities in the same model.
10. **Payroll `health_insurance`** field is named as a monthly insurance while the payroll math treats it as a flat 1800 — a naming/semantics smell (likely intended as annual).
11. **Number formatting:** `getLeaveBalance` returns map keyed `"SICK"`, `"CASUAL"`, `"PAID"`, `"LOP"` while entity `leaveType` values are `SICK_LEAVE`, etc. — template must map or shows nothing.
12. **Admin HR employee creation gap:** `AdminController` routes to `admin-employee-details`, but the update POST goes through `employeeService.updateEmployee` — requires the update template to carry all fields, including ones not in the form.

---

# 12. Open Questions / Unknowns (not resolvable from the repo)

1. **Production deployment** — no Docker, no `.env`, no deployment config; `application.properties` is dev-oriented (`localhost:3306`, `ddl-auto=update`). Unknown.
2. **Where are V1–V6 migrations?** Only V7+ exist. Unknown — possibly deleted; the schema pre-existed.
3. **Does the seeded admin actually log in?** Per §10 finding 5, admin auth appears broken. Only verifiable at runtime.
4. **Real Stripe integration** — test amounts; no live keys; no webhook endpoint. Real-world payment behavior unknown/not implemented.
5. **Real Gemini access** — needs a live key; the orphan `GeminiAPIService` has one that may or may not be valid; the *used* service reads the property.
6. **Flyway intention** — author clearly intended Flyway migrations; the current app does not run them. Unknown if a local Maven run ever had them.
7. **Data volumes** — all DB data is in the live MySQL instance; the repo ships none. Dashboard "stats" that come from DB are accurate; any hardcoded numbers in templates (e.g. attendance counts) are fabricated.
8. **WebSocket end-to-end** — `/api/notify` pushes to `/topic/notifications`; the SockJS client connects to `/ws`; it is unclear if any page actually subscribes and whether notifications persist correctly (Notification entity unused by controllers).

---

# 13. Executive Summary

**What this is:** A feature-rich, MVC-style Spring Boot 3 monolith named "WorkSphere" for employee self-service, HR, admin, leaves (with Gemini AI), payroll (with PDFs and a Stripe UI), and task management — served by Thymeleaf with a JSON `/api` layer and a WebSocket/notification experiment.

**What works (to the level of code shown):**
- Full login/logout with three roles (with the admin-auth caveat above).
- Employee CRUD with photo upload and auto-ID generation.
- Leave application with AI annotation and HR/admin approval.
- Payroll processing + pay-slip PDFs via iText.
- Task assignment (AI-suggested), queries, completions with file proofs.
- Static pages and dashboards.

**What is broken / risky:**
- SecurityConfig permitAll → all `/api/**` unprotected; committed secrets; hand-rolled auth with a broken admin branch.
- Flyway configured but not present → schema evolution actually driven by Hibernate `update` against a live DB.
- Several pages/actions wired to non-existent endpoints (Settings, Attendance, some dashboard actions); a `dashboard.html` view is missing.
- Dead/orphan code everywhere; inconsistent storage paths; JSON built by hand.

**Suggested next steps (for whoever owns the repo):**
1. Move secrets out of the repo (env vars) and rotate the committed Google key + DB password.
2. Decide on a single auth mechanism (Spring Security filter chain) and protect `/api/**`.
3. Fix `AuthService` admin login.
4. Either add Flyway properly or remove the Flyway config; reconcile `task_queries` DDL.
5. Remove dead code (`com.worksphere`, orphan classes, `EmployeeAuth`, unused deps).
6. Wire the missing views/endpoints or remove the menu links.
7. Add real tests (the only test present is the default `contextLoads`).

---

*Report generated from a static audit of the repository on 2026-08-16. Claims marked "inference" are best-effort deductions from the code; all file/class names are directly observed.*


