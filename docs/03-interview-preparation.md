# ERP System — Interview Preparation Guide

**Project:** `D:\Java Project\ERP_System\ERP_System` (Spring Boot 3.4.2, Java 17, MySQL 8)
**Built:** February–April 2025
**This guide is grounded in the ACTUAL codebase** (verified by reading every controller, service, repository, model and config class). It is designed for *genuine understanding*, not memorized scripts.

Companion docs: `docs/01-codebase-overview.md`, `docs/02-feature-audit.md`.

> **Honesty rule that protects you:** never claim something the code doesn't do. If asked about a feature that is broken or missing (attendance, settings, AI with a dead key), say exactly that. This guide flags every gap.

---

# 1. Project Explanation — 30 Seconds

> "It's a full-stack **Employee Management / HRMS-style ERP** web app I built with Spring Boot and MySQL. There are three roles — Admin, HR, and Employee. Admins and HR manage **employees, leave requests, monthly payroll, and work-task assignment**. Employees log in to a self-service portal where they apply for leave, view their pay slips, and manage assigned tasks. Two things make it stand out: leave decisions and task-assignment suggestions are processed by the **Gemini AI API**, and I added a **Stripe payment-intent flow** and **real-time WebSocket notifications**. The backend is a classic layered REST architecture — Controller → Service → Repository → JPA → MySQL — with Thymeleaf templates for the UI and JavaScript `fetch` calls for the APIs."

---

# 2. Project Explanation — 2 Minutes

Use this for "Tell me about your ERP System project." Every claim below is backed by code. Do NOT add anything not listed here.

1. **Three roles, one login.** `LoginController` (`POST /authenticate`) authenticates Admin/HR against the `users` table and employees against the `employees` table using BCrypt password hashing (`AuthService`), then stores `userType` + `userEmail` in the HTTP session. Dashboard pages (e.g. `AdminController.showAdminDashboard`, `HRController.showHRDashboard`, `EmpPortalController.showDashboard`) read that session attribute and redirect to `/login` if the wrong role.

2. **Employee management.** `EmployeeController` (`/api/employees`) is a REST API: add employees (multipart JSON + optional photo), update, delete, list, `check-email`, `next-id`. `EmployeeService` validates fields, generates IDs like `2501`, hashes the password, and saves the photo file. Deleting an employee also deletes their leave requests and payroll records.

3. **Leave management with AI.** Employees apply for leave via `EmpPortalController` (`POST /emp-portal/leave/apply`). `LeaveRequestService` validates dates, counts working days, checks the pro-rated leave balance (24 days/year), then sends the request to **Gemini AI** for a recommendation (`GeminiAIService`). HR/Admin approve or reject via `HRController` / `AdminLeaveController`, with an admin "override" flag.

4. **Payroll.** `PayrollService.processPayroll` computes monthly salary from annual salary (basic 50%, HRA 30%, special allowance 20% of monthly), PF at 12% of basic, progressive income tax slabs, employer PF + ₹5000 health insurance → net salary and CTC. `PayrollController` exposes process, month, totals, pending, and **PDF pay-slip generation** (iText 5).

5. **Work tasks.** `WorkTaskApiController` (`/api/tasks`) — HR assigns tasks, optionally letting `TaskAIService` (Gemini) suggest the best employee. Employees set status to `IN_PROGRESS`, upload proof files to complete, and ask task-related queries. Every state change is pushed over **WebSocket** (`/topic/tasks`, `/topic/task-queries`).

6. **Payments.** `PaymentService` uses the Stripe Java SDK to create a PaymentIntent (clientSecret returned to the browser for Stripe Elements), with a confirmation/error page.

7. **Real-time notifications.** STOMP over WebSocket (`WebSocketConfig`), `WebSocketController` (`@MessageMapping("/notify")`).

8. **Stack details:** Thymeleaf server-rendered pages for the UI, jQuery/Bootstrap + `fetch` for API calls, Hibernate (`ddl-auto=update`) for schema, BCrypt via Spring Security's `PasswordEncoder` (note: security is **not** enforced by the filter chain — see §8).

**Optional add-on sentence (only if interviewer asks about scale):** "It's a monolith — one Spring Boot app serving both pages and JSON APIs."

---

# 3. Architecture Explanation

Teach this flow using YOUR classes. Walk the interviewer through a real request: **"Employee applies for leave."**

```
Browser (Thymeleaf page + fetch)
   │  POST /emp-portal/leave/apply   (JSON body)
   ▼
EmpPortalController  (presentation layer)
   │  reads session "employeeId", builds LeaveRequest, calls service
   ▼
LeaveRequestService  (business logic: validation, leave balance, AI)
   │  calls GeminiAIService (external AI) + repository
   ▼
LeaveRequestRepository (Spring Data JPA interface)
   │  Spring Data generates implementation at runtime
   ▼
Hibernate (JPA provider) — manages Entity lifecycle, SQL, transactions
   │  INSERT INTO leave_requests (...)
   ▼
MySQL (employee_database)
```

**Layer-by-layer with your classes:**

| Layer | Your class | Responsibility |
|---|---|---|
| Client | `login.html`, `emp-portal/leave.html` + JS `fetch` | Render data, send HTTP requests |
| Controller | `EmpPortalController`, `EmployeeController`, `WorkTaskApiController` | Map URLs to methods, parse request, choose response (page vs JSON) |
| Service | `LeaveRequestService`, `EmployeeService`, `PayrollService`, `AuthService` | Business rules, orchestration, validation |
| Repository | `LeaveRequestRepository`, `EmployeeRepository` | Data access; Spring Data builds the SQL |
| ORM | Hibernate via `@Entity`, `@Table` | Maps Java objects ↔ rows, relationships, caching |
| Database | `employee_database` (MySQL) | Persistent storage, FK constraints |

**Key architectural points to be able to state:**

- **Why layers?** Each layer has one job. Controllers shouldn't contain SQL; repositories shouldn't contain business rules. If payroll tax rules change, you only edit `PayrollService` — no controller or DB change.
- **Controller types:** `@Controller` returns view names (Thymeleaf templates) and can also return `@ResponseBody` JSON (see `ReportsController`, `PaymentController`). `@RestController` is shorthand for `@Controller + @ResponseBody` on every method (see `EmployeeController`, `WorkTaskApiController`) — used for pure JSON APIs.
- **Session-aware pages:** Page controllers take `HttpSession` and check `userType` — this is your *authorization* (see §8).
- **Where external calls happen:** `GeminiAIService`/`TaskAIService` (RestTemplate → Gemini), `PaymentService` (Stripe SDK). Controllers never call external APIs directly.

---

# 4. Java Concepts I Must Revise

All examples are from your actual code. Read each, then re-read the referenced file.

### Classes and Objects
- **Where:** `model/Employee.java`, every controller/service.
- **Why:** The core of OOP — blueprints and instances. `Employee` is a class; a DB row is an instance.
- **Simple explanation:** A class is a template; an object is one concrete thing made from it.
- **Example:** `new Payroll()` then `payroll.setEmployee(employee)` in `PayrollService.processPayroll`.
- **Question:** "Where do you instantiate objects?" → "Entities are created with `new` in services (e.g. `PayrollService`), and JPA maps them to rows. Spring creates controllers/services as singleton beans."

### Encapsulation
- **Where:** Every model — **private fields + getters/setters**. Note `Payroll.setNetSalary` guards `Math.max(netSalary, 0)` — logic inside a setter.
- **Why:** Control access; never expose fields directly.
- **Example:** `Employee.id` is private; the rest of the app uses `getId()`. `TaskQuery.setTask` throws if you pass null.
- **Question:** "How is data protected?" → "All entity fields are private; external code only goes through getters/setters, and some setters enforce invariants (e.g. net salary can't be negative)."

### Interfaces
- **Where:** `repository/EmployeeRepository extends JpaRepository<Employee, Long>`, `service/NotificationService` (interface) + `NotificationServiceImpl`.
- **Why:** Contracts. Spring Data reads the interface method names and *implements* them at runtime.
- **Example:** `findByEmployeeId(String)` — Spring Data parses "find By EmployeeId" and generates the query.
- **Question:** "How does a repository method become SQL?" → "Spring Data proxies the interface; it derives a JPQL query from the method name. `findByEmployee_EmployeeId` navigates the `employee.employeeId` property path."

### Inheritance
- **Where:** Repositories inherit `JpaRepository` (→ `CrudRepository`); controllers implement `WebSocketMessageBrokerConfigurer`; classes don't extend domain base classes.
- **Why:** Reuse CRUD methods (`save`, `findAll`, `findById`, `deleteById`) without writing them.
- **Example:** `leaveRequestRepository.save(leaveRequest)` is inherited, not declared in `LeaveRequestRepository`.
- **Question:** "What does JpaRepository give you for free?" → "Generic CRUD, pagination, sorting, transactions."

### Polymorphism
- **Where:** `JpaRepository<Employee, Long>` — the SAME interface used with different entity types; `RestTemplate`/`ObjectMapper` beans injected into two different services.
- **Why:** One interface, many concrete implementations.
- **Example:** `LeaveRequestRepository` and `EmployeeRepository` both `save()` but operate on different entities.
- **Question:** "Give an example of polymorphism." → "`PasswordEncoder` is an interface; `BCryptPasswordEncoder` is the implementation — `AuthService` and `EmployeeService` both inject the interface, so I could swap hashing algorithms without touching them."

### Abstraction
- **Where:** The whole layered design — controller/service/repository. `NotificationService` interface hides the impl.
- **Why:** Hide complexity behind simple contracts.
- **Example:** `EmployeeService.addEmployee(Employee, MultipartFile)` hides photo saving, ID generation, and hashing from the controller.
- **Question:** "How do you achieve abstraction?" → "Services expose high-level business operations; callers never see SQL or file I/O."

### Collections (List, Map, Optional)
- **Where:** Everywhere — `List<Employee>`, `Map<String, Object>` responses, `Map.of(...)`.
- **Why:** Group data; build JSON responses.
- **Example:** `EmployeeController.addEmployee` returns `Map.of("status","success", ...)`; `ReportsController.getStatistics` builds a `HashMap`.
- **Question:** "When do you use Map vs a DTO class?" → "Small ad-hoc JSON payloads I use `Map.of`; larger structured data is returned as entities or I'd introduce DTOs."

### Generics
- **Where:** `JpaRepository<Employee, Long>` — entity type + ID type.
- **Why:** Type-safe reuse of the base interface.
- **Example:** `interface EmployeeRepository extends JpaRepository<Employee, Long>` — `findById` returns `Optional<Employee>`, not `Object`.
- **Question:** "Why `JpaRepository<Employee, Long>`?" → "The first generic is the entity, the second is the primary-key type; that's what lets Spring Data give type-safe CRUD."

### Streams
- **Where:** `LeaveRequestService.getLeaveBalance` (`stream().mapToInt(...).sum()`), `AdminAttendanceController` (`stream().filter(...).toList()`).
- **Why:** Declarative iteration/filtering without loops.
- **Example (leave balance):**
```java
int usedDays = approvedLeaves.stream()
        .mapToInt(leave -> (int) leave.getStartDate().until(leave.getEndDate()).getDays() + 1)
        .sum();
```
- **Question:** "Explain the leave-balance calculation." → "Filter approved leaves, map each to its day count, sum them, subtract from the pro-rated annual allowance."

### Lambda Expressions
- **Where:** `Demo1Application.initUsers` (`return args -> {...}`), stream filters, `Optional.orElseThrow(() -> new RuntimeException(...))`.
- **Why:** Pass behavior (a block of code) as an argument.
- **Example:** `employeeRepository.findByEmployeeId(employeeId).orElseThrow(() -> new RuntimeException("Employee not found"))`.
- **Question:** "What is a lambda?" → "An anonymous function. Here `() -> ...` is a `CommandLineRunner` that runs at startup to seed admin/HR users."

### Optional
- **Where:** Every repository `findBy*` returns `Optional<Employee>`; services return/consume them.
- **Why:** Avoid null pointer bugs — force the caller to handle "not found."
- **Example:** `Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId); if (employee.isEmpty()) throw ...`
- **Question:** "Why Optional instead of returning null?" → "It's explicit about absence; `orElseThrow`, `isPresent`, `map` make the not-found path visible at compile time."
- **Gotcha to mention:** `EmployeeService.findByEmail` does `...orElse(null)` — this throws away the safety. An interviewer may flag this; say "that's a spot where I went back to null; I'd rather return `Optional`."

### Enums
- **Where:** `LeaveStatus` (PENDING, APPROVED, REJECTED); `TaskStatus`, `TaskPriority`.
- **Why:** Fixed set of values; type safety over magic strings.
- **Example:** `@Enumerated(EnumType.STRING)` on `LeaveRequest.status` stores "APPROVED" (not an ordinal).
- **Question:** "Why `EnumType.STRING`?" → "Readable values in the DB and safe against reordering; ordinals break if you insert a value in the middle."
- **Note:** `WorkTask` uses plain `String priority`/`status` instead of the enums that exist — a valid "what would you improve?" answer: I'd switch those to the enums.

### Annotations
- **Where:** `@Entity`, `@Table`, `@Id`, `@Column`, `@Service`, `@Autowired`, `@RestController`, `@PostMapping`, `@Transactional`, `@Version`, `@Value`, `@PrePersist`.
- **Why:** Declarative configuration — metadata that Spring/Hibernate act on.
- **Example:** `@Version private Long version;` on `LeaveRequest` enables optimistic locking.
- **Question:** "What is an annotation?" → "Metadata on classes/methods/fields that frameworks read and act on — Spring sees `@Service` and registers the bean, Hibernate sees `@Entity` and maps the table."

### Access Modifiers
- **Where:** `private` fields everywhere; `protected void onCreate()` in `TaskQuery`/`TaskCompletion` `@PrePersist`.
- **Why:** Encapsulation; `protected` lets JPA call the callback.
- **Example:** `TaskQuery.onCreate` is `protected` — visible to JPA and subclasses, hidden from external callers.
- **Question:** "Why protected on @PrePersist?" → "JPA (in the same package/same hierarchy) needs to invoke it, but external code shouldn't."

### static
- **Where:** `LeaveRequestService.TOTAL_LEAVE_DAYS = 24` (`private static final`), logger fields (`private static final Logger log`).
- **Why:** Belongs to the class, not instances; no per-request copy.
- **Question:** "Why static final for constants?" → "It's a class-level constant shared by all instances and immutable."

### final
- **Where:** `GeminiAIService` fields `private final RestTemplate restTemplate;` (set via constructor).
- **Why:** Immutability; the dependency never changes after construction.
- **Example:** Constructor injection in `GeminiAIService` uses `final` fields; field injection elsewhere uses plain `@Autowired`.
- **Question:** "Why final fields in GeminiAIService but not elsewhere?" → "Constructor injection requires final fields; it makes the bean immutable and easy to unit-test."

### Exceptions (checked vs unchecked)
- **Where:** Checked: `IOException` (file ops in `EmployeeService`, `FileStorageService`), `StripeException` (`PaymentService`), `JsonProcessingException`. Unchecked: `RuntimeException`, `IllegalArgumentException` thrown by services.
- **Why:** Services throw; controllers catch and translate to HTTP status.
- **Example:** `EmployeeService.addEmployee` throws `IllegalArgumentException("Email already exists")` → `EmployeeController` catches it → returns `400`.
- **Question:** "How do you handle exceptions?" → "Services throw meaningful runtime exceptions; controllers catch and map to 400/404/500. There's no `@ControllerAdvice`, so this is duplicated per controller — a weakness I'd fix with a global handler."

### java.time (LocalDate, LocalDateTime, YearMonth, ChronoUnit)
- **Where:** `Employee.dateOfJoining`, `Payroll.month`, `LeaveRequest` date logic, `@DateTimeFormat` on `YearMonth` params.
- **Why:** Modern, immutable date/time API.
- **Example:** `ChronoUnit.DAYS.between(start, end) + 1` and weekday counting in `LeaveRequestService.submitLeaveRequest`.
- **Question:** "How do you count leave days?" → "Days between start and end plus one, counting only weekdays (day-of-week 1–5)."

### BigDecimal (money)
- **Where:** `PaymentService.createPaymentIntent(BigDecimal amount, ...)`.
- **Why:** Floating point can't represent currency exactly.
- **Example:** `amount.multiply(new BigDecimal(100)).longValue()` converts rupees to Stripe's minor units (paise/cents).
- **Question:** "Why BigDecimal for money?" → "Precision. `0.1 + 0.2` with `double` gives `0.30000000000000004`; Stripe needs exact minor-unit amounts." *Interviewer follow-up:* "Then why is Payroll using `double` everywhere?" → honest answer: "Inconsistent — salary math uses `double`; for real payroll I'd refactor to `BigDecimal` or use minor units."

### String formatting
- **Where:** `String.format(...)` building the Gemini prompt in `LeaveRequestService.submitLeaveRequest`; `String.format("25%02d", nextNumber)` in `EmployeeService.generateNextEmployeeId`.
- **Why:** Safe, readable string construction.
- **Example:** employee IDs: `25` + zero-padded 2-digit number → `2501`, `2502`.

---

# 5. Spring Boot Concepts I Must Understand

### Spring Boot
- **My code:** `Demo1Application` with `@SpringBootApplication`; `pom.xml` (Spring Boot 3.4.2 parent).
- **What it does:** Auto-configures the app (embedded Tomcat, datasource, JPA, MVC) based on the classpath and `application.properties`.
- **Why needed:** No external server; one command starts everything.
- **Interview question:** "What does Spring Boot give you over plain Spring?" → "Auto-configuration, embedded Tomcat, and starter dependencies."
- **Strong answer:** "`@SpringBootApplication` = `@Configuration + @EnableAutoConfiguration + @ComponentScan`. Spring Boot reads `spring-boot-starter-web`, sees `spring-webmvc`, and configures DispatcherServlet; sees `spring-boot-starter-data-jpa` + a MySQL driver, and auto-configures `DataSource` + `LocalContainerEntityManagerFactoryBean` from `spring.datasource.*`."
- **Follow-up:** "How did you run it?" → "`mvnw spring-boot:run`, or build a jar and run it; it boots an embedded Tomcat on port 8080 (I used 9099 during testing because 8080 was taken on my machine)."

### Inversion of Control (IoC) Container
- **My code:** Every `@Service`, `@Controller`, `@Repository`, `@Configuration` bean.
- **What it does:** Spring owns object creation/lifetime; you declare beans, Spring wires them.
- **Why needed:** Removes `new` everywhere; centralizes lifecycle; enables DI and AOP (transactions).
- **Question:** "What is the IoC container?" → "Spring's application context that creates and manages beans instead of the code doing `new`."
- **Follow-up:** "Bean scopes?" → "Default is singleton — one `EmployeeService` instance shared by all controllers. `@Bean` methods in `AppConfig` also default to singleton."

### Dependency Injection
- **My code:** Two styles — **field injection** `@Autowired private EmployeeService employeeService;` (most classes) and **constructor injection** in `GeminiAIService`/`TaskAIService` (`public GeminiAIService(LeaveRequestRepository r, RestTemplate rt, ObjectMapper om)`).
- **What it does:** Provides required collaborators automatically.
- **Why needed:** Loose coupling + testability.
- **Question:** "What's the difference between field and constructor injection, and which is better?" → "Constructor injection makes dependencies explicit, enables `final`, and works without reflection in tests — it's preferred. Field injection (used in most of my controllers) is quicker but harder to unit-test and hides dependencies. Honest: I used field injection for speed, constructor injection where I wanted immutability."
- **Follow-up:** "Can Spring inject by type or by name?" → "By type first; `@Qualifier`/`@Primary` resolve ambiguity."

### @SpringBootApplication
- **My code:** `Demo1Application.java:12`.
- **What it does:** Enables auto-configuration, component scanning (`com.example.demo.*`), and declares the app config.
- **Why needed:** Entry point; `SpringApplication.run(Demo1Application.class, args)`.
- **Question:** "What three annotations does it combine?" → "`@Configuration`, `@EnableAutoConfiguration`, `@ComponentScan`."
- **Follow-up:** "Where is component scanning rooted?" → "The package of the annotated class — `com.example.demo` and below. That's why all my classes live under `com.example.demo`."

### @RestController vs @Controller
- **My code:** `@RestController` on `EmployeeController`, `WorkTaskApiController`, `TestController` (JSON). `@Controller` on `LoginController`, `EmpPortalController`, `PayrollController`, `PaymentController`, `ReportsController` (views; some methods also `@ResponseBody`).
- **What it does:** `@RestController` = `@Controller` + `@ResponseBody` on every method (return value serialized to JSON). `@Controller` methods return Thymeleaf view names.
- **Why needed:** Clean separation: page-rendering vs API.
- **Question:** "Why is EmployeeController a RestController but EmpPortalController a Controller?" → "Employee APIs return JSON consumed by `fetch()`; portal endpoints return Thymeleaf view names. ReportsController is a Controller that also has `@ResponseBody` methods for its JSON stats endpoint."

### @Service
- **My code:** `AuthService`, `EmployeeService`, `LeaveRequestService`, `PayrollService`, `WorkTaskService`, `PaymentService`, `FileStorageService`, `GeminiAIService`, `TaskAIService`, `AdminService`.
- **What it does:** Marks a business-logic bean for the component scanner.
- **Why needed:** Layering + bean registration.
- **Question:** "Difference between @Service, @Component, @Repository?" → "All register beans; the names are semantic. `@Repository` also adds exception translation to Spring's `DataAccessException` hierarchy."

### @Autowired / Constructor Injection
- **My code:** `@Autowired private EmployeeService employeeService;` everywhere; constructor DI in `GeminiAIService`/`TaskAIService`.
- **What it does:** Wires dependencies.
- **Question:** "How does @Autowired resolve?" → "By type from the context; if a bean isn't found, startup fails (fail-fast)."
- **Follow-up:** "Why did you use constructor injection in the Gemini services?" → "Their fields are `final` and they're the most testable classes; controllers' deps are also injectable but I used field style for brevity."

### Configuration (@Configuration, @Bean)
- **My code:** `AppConfig` (`restTemplate()`, `objectMapper()` beans), `SecurityConfig` (filter chain + `PasswordEncoder`), `StripeConfig` (`@PostConstruct` sets `Stripe.apiKey`), `WebSocketConfig`, `WebConfig`.
- **What it does:** Declares beans and cross-cutting setup.
- **Why needed:** Third-party objects (RestTemplate, ObjectMapper with JavaTimeModule) need Spring to know how to build them.
- **Question:** "Why an ObjectMapper bean?" → "So JSON handling of `LocalDate`/`LocalDateTime` (via `JavaTimeModule`) is consistent — controllers and AI services all inject the same instance. Without it, Jackson can't serialize `LocalDate` by default."
- **Follow-up:** "What is @PostConstruct used for in StripeConfig?" → "After the bean is built, set the static Stripe API key from `application.properties` so the SDK can authenticate."

### application.properties
- **My code:** `src/main/resources/application.properties` — datasource URL/credentials, `ddl-auto=update`, `spring.flyway.enabled=true`, `gemini.api.key`, `stripe.secret.key`, multipart limits.
- **What it does:** Externalized configuration.
- **Why needed:** Change DB/keys without recompiling; `@Value("${...}")` reads it.
- **Question:** "What's in your application.properties?" → "MySQL connection, Hibernate DDL mode, Gemini URL/key, Stripe keys, file-upload limits." *(Do NOT read the actual key values out loud — say "I keep real keys in environment variables in production.")*
- **Follow-up:** "ddl-auto=update — good or bad for production?" → "Fine for a demo; in production you'd use Flyway. Note: my config has `spring.flyway.enabled=true` but flyway-core isn't a dependency, so migrations never actually run — the schema is created by Hibernate. That's an inconsistency I can explain honestly."

### Profiles
- **My code:** None used.
- **What it does:** Environment-specific config (`application-prod.properties`).
- **Question:** "Do you use profiles?" → "No — I kept a single properties file. I'd add `dev`/`prod` profiles to separate secret keys from local settings."

### REST APIs, HTTP methods, status codes
- **My code:** `EmployeeController` (`POST /api/employees`, `GET /api/employees`, `PUT/DELETE /api/employees/{employeeId}`), `PayrollController` (`POST /api/payrolls/process-all`, `GET /api/payrolls/month/{month}`), `AdminLeaveController` (`POST /api/leave-requests/{id}/status`).
- **What it does:** HTTP verbs map to CRUD operations; status codes communicate outcomes.
- **Why needed:** Uniform, client-agnostic interface.
- **Question:** "Why POST for create, GET for read?" → "POST sends a body to create a resource (not idempotent by design here); GET fetches without side effects; PUT updates; DELETE removes."
- **Follow-up:** "What status codes do you return and when?" → "200 success; 400 for bad input (`IllegalArgumentException` → `badRequest`); 404 when entity not found (`getEmployeeById` → `notFound()`); 500 for unexpected errors. Some of my controllers return 400 even for server errors because there's no global exception handler — a weakness."

### Spring Data JPA
- **My code:** Repository interfaces extending `JpaRepository`; derived queries (`findByEmployee_EmployeeIdAndStatus`), `@Query` JPQL (`PayrollRepository`), `@Modifying` DELETE (`LeaveRequestRepository`).
- **What it does:** Generates data-access implementations from method names/annotations.
- **Why needed:** No manual JDBC.
- **Question:** "How do derived queries work?" → "Spring Data parses `findByStatus(LeaveStatus)` → `WHERE status = ?`. `findByEmployee_EmployeeId` navigates `employee.employeeId`. Underscore means 'property of nested object'."
- **Follow-up:** "When do you use @Query?" → "When a method name would be too long or complex — e.g. `PayrollRepository.findByEmployeeIdAndMonth` with explicit JPQL, and `findLatestByEmployeeId` with a subquery (`MAX(p2.month)`)."

### Hibernate / Entity / JPA Mapping
- **My code:** `@Entity @Table(name="employees")`, `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)`, `@Column(unique=true, nullable=false)`, `@Enumerated(EnumType.STRING)`.
- **What it does:** ORM — objects ↔ tables.
- **Why needed:** DB schema is derived from entities (`ddl-auto=update`).
- **Question:** "What does @GeneratedValue(IDENTITY) do?" → "MySQL auto-increments the PK; Hibernate reads the generated value back."
- **Follow-up:** "What is a JPA lifecycle callback?" → "`@PrePersist` (on `TaskQuery`, `TaskCompletion`) runs before insert to validate fields and set defaults."

### Entity Relationships (see §6)
- **My code:** `@OneToMany` (Employee→Address), `@ManyToOne` (LeaveRequest→Employee, Payroll→Employee, WorkTask→Employee, TaskQuery→WorkTask), `@OneToOne` (WorkTask→TaskCompletion).
- **Question:** "Walk me through your relationships" → see §6.

### Lazy / Eager Loading
- **My code:** `Address.employee` is `@ManyToOne(fetch = FetchType.LAZY)`; `TaskQuery.task` is `@ManyToOne(fetch = FetchType.EAGER)` (default for ManyToOne is EAGER); collections default to LAZY.
- **What it does:** When the related object is loaded.
- **Question:** "Why is TaskQuery.task EAGER but Address.employee LAZY?" → "Honest: inconsistent. Defaults apply — ManyToOne is EAGER by default in JPA, collections LAZY. `@JsonManagedReference`/`@JsonBackReference` on WorkTask↔TaskQuery prevent infinite recursion during JSON serialization."
- **Follow-up:** "What's the risk of EAGER?" → "N+1 queries and loading data you don't need. On a many-to-many or large collection it's a performance hazard — use `JOIN FETCH` or DTOs."

### Transactions
- **My code:** `@Transactional(readOnly = true)` on `EmployeeService.getEmployeeById`; `@Transactional` on `LeaveRequestRepository.deleteByEmployee_EmployeeId`; `@Modifying` queries need transactions.
- **What it does:** Groups operations into atomic units (commit/rollback).
- **Why needed:** Multi-statement operations (delete employee + leave requests + payroll + photo) must all succeed or fail together.
- **Question:** "Where do you need transactions?" → "Any write spanning multiple statements. `EmployeeService.deleteEmployee` deletes leave requests, payrolls, the photo, then the employee — a crash mid-way must not leave orphans. Spring's `@Transactional` (default on repository save) handles it."
- **Follow-up:** "Is @Transactional needed on read methods?" → "Not strictly, but `readOnly=true` signals intent and can improve performance."

### Validation
- **My code:** Bean-validation annotation `@NotNull` (LeaveRequest fields), `@PositiveOrZero` (`Payroll.netSalary`); BUT most validation is manual `if`-checks in `EmployeeService.addEmployee` and `LeaveRequestService.submitLeaveRequest`.
- **What it does:** Ensures data integrity before persistence.
- **Why needed:** Garbage in → garbage out; also DB constraints (`nullable=false`).
- **Question:** "How do you validate?" → "Mixed: JPA annotations exist on some entities, but the real business validation is explicit `if` blocks in services — e.g. dates, duplicate email, leave balance. Controllers catch the resulting `IllegalArgumentException` and return 400."
- **Follow-up:** "Why not @Valid everywhere?" → "That's a real improvement. I'd add `@Valid` + a `@ControllerAdvice` to centralize 400 responses and remove the try/catch duplication."

### Exception Handling
- **My code:** try/catch per controller method; `ResponseEntity.badRequest()` / `notFound()`; **no `@ControllerAdvice` / `@ExceptionHandler`**.
- **What it does:** Translates exceptions to HTTP responses.
- **Question:** "How do you handle errors?" → "Each controller wraps calls in try/catch and returns 400/404. It works but duplicates code — I'd centralize it in a `@RestControllerAdvice`."
- **Follow-up:** "What happens on an uncaught exception?" → "Spring's default error page / 500. That's how `/home` and `/admin/attendance` currently fail — a missing template and a missing property, respectively."

### Spring Security
- **My code:** `SecurityConfig` — **CSRF disabled, `requestMatchers("/**").permitAll()`**. `PasswordEncoder` bean = `BCryptPasswordEncoder`. Real auth logic is manual (`AuthService`) + session checks.
- **What it does:** Frame's security filter chain — but here it's effectively turned off for URL access.
- **Why needed:** (In production) to protect endpoints. Here, "protection" is hand-rolled.
- **Question:** "How is your app secured?" → **Say this honestly:** "I used Spring Security for password hashing (BCrypt via the `PasswordEncoder` bean) and a security filter chain, but I configured it as `permitAll` and disabled CSRF, so the real access control is manual: my controllers check the `userType` session attribute and redirect to `/login` for page routes. The REST APIs don't have server-side auth checks. If asked to improve it, I'd enable the filter chain, protect `/api/**` with role-based rules, and use sessions or JWT for API calls."
- **Follow-up:** "Why disable CSRF?" → "CSRF tokens break simple `fetch`/POST flows; for a real app you'd keep CSRF on for cookie-based sessions or switch to JWT. My choice was a shortcut."

### Authentication
- **My code:** `LoginController.authenticate` → `AuthService.authenticate(email, password)` → BCrypt `matches` against `User` (admin/HR) then `Employee`.
- **Question:** "Walk me through login." → see §8.

### Authorization
- **My code:** `session.getAttribute("userType")` equality checks in page controllers (`if (!"ADMIN".equals(userType)) return "redirect:/login";`).
- **Question:** "How do you restrict pages to roles?" → see §8.

### Password Hashing
- **My code:** `BCryptPasswordEncoder.encode()` on create/change; `matches()` on login.
- **Question:** "Why BCrypt?" → see §8.

### Sessions
- **My code:** `HttpSession` — `setAttribute("userType", ...)`, `setAttribute("employeeId", ...)`, `session.invalidate()` on logout; `EmpPortalController` reads `employeeId`.
- **Question:** "Where do you store login state?" → see §8.

### CORS
- **My code:** `@CrossOrigin(origins = "*")` on `EmployeeController`.
- **What it does:** Allows browsers to call the API cross-origin.
- **Question:** "Why @CrossOrigin('*')?" → "During development the frontend and backend may run on different ports. `*` means any origin — for production you'd restrict to your actual domain."

### API Integrations (RestTemplate)
- **My code:** `GeminiAIService`/`TaskAIService` use `RestTemplate.postForEntity`; `PaymentService` uses Stripe SDK.
- **Question:** "How do you call the Gemini API?" → see §9.

### Configuration Management
- **My code:** `@Value("${gemini.api.key}")`, `@Value("${file.upload-dir:./uploads}")` (with default).
- **Question:** "How do you inject config values?" → "`@Value` pulls from `application.properties`. Defaults let the app run even if a key is missing (e.g. upload dir)."

---

# 6. Database + JPA Interview Questions

### Concepts you must know (with your schema as the example)

**Primary keys:** `@Id @GeneratedValue(IDENTITY)` on every entity (`employees.id`, `leave_requests.id`, ...). `Employee.employeeId` is a separate business unique key (`@Column(unique = true)`).

**Foreign keys:** `@JoinColumn(name = "employee_id")` — the FK column in the child table.

**One-to-Many / Many-to-One:** Two sides of the same relationship.
- `Employee` → `List<Address>` (`@OneToMany(cascade = ALL, orphanRemoval = true)` with `@JoinColumn(name="employee_id")` — unidirectional, join column on the child).
- `LeaveRequest.employee` is `@ManyToOne @JoinColumn(name = "employee_id")` — many leave requests, one employee.
- `WorkTask.employee` `@ManyToOne` — many tasks per employee.

**One-to-One:** `WorkTask` ↔ `TaskCompletion`:
- Owning side: `TaskCompletion.task` `@OneToOne @JoinColumn(name = "task_id")`.
- Inverse side: `WorkTask.completion` `@OneToOne(mappedBy = "task", cascade = ALL)`.

**Many-to-Many:** Not present in this project (you can say so, and mention you'd add it with a `@JoinTable` if needed, e.g. task ↔ skills).

**Joins:** Implicit via `employee.employeeId` navigation in derived queries; explicit subquery in `PayrollRepository.findLatestByEmployeeId` (`MAX(p2.month)`). Hibernate generates `JOIN`s for `@ManyToOne` EAGER fetches.

**Normalization:** `employees`, `leave_requests`, `payrolls`, `work_tasks` separate concerns; `addresses` table exists but the `Employee` also has `permanentAddress`/`residentialAddress` strings (denormalized duplicate — a good honest "what I'd change").

**Indexes:** No explicit `@Index`. `@Column(unique=true)` on email/employeeId creates unique indexes (good for lookup speed on login).

**Cascading:** `Employee.addresses` `cascade = ALL, orphanRemoval = true` (delete address rows when removed from the list). `WorkTask.queries`/`completion` `cascade = ALL`. On `Employee` delete, services manually delete children (`LeaveRequestService`/`PayrollService`), since those FKs don't cascade.

**Fetching:** `TaskQuery.task` EAGER, `Address.employee` LAZY; collections LAZY by default.

**Transactions:** `@Transactional` — see §5.

**Hibernate:** `ddl-auto=update` creates/updates schema from entities. (Schema drift exists vs `schema.sql` — be ready to admit the `addresses` column names differ between `schema.sql` and the entity.)

### Entity relationship diagram (conceptual)

```
users  (admin/HR logins)
employees  ──┬── addresses
             ├── leave_requests
             ├── payrolls
             └── work_tasks ──┬── task_queries
                              └── task_completions (1:1)
```

### Interviewer questions based on MY schema

1. **"Why do you have both `users` and `employees` tables?"**
   → Admin/HR live in `users` (no HR profile data); employees have full profile + salary in `employees`. Both can log in; `AuthService` checks `users` first, then `employees`. *Better:* I'd unify into one `users` table with a role column and a profile link.
2. **"Why is `LeaveRequest.status` an enum but `WorkTask.status` a String?"**
   → Inconsistent. `LeaveStatus` enum + `@Enumerated(STRING)` is the safe approach; `WorkTask.status` uses strings despite `TaskStatus` enum existing. I'd refactor `WorkTask` to use the enum.
3. **"What happens to leave requests/payrolls when you delete an employee?"**
   → `EmployeeService.deleteEmployee` explicitly deletes leave requests (custom `@Modifying` query), then payrolls, then the photo, then the employee. This is manual because the FK columns aren't `ON DELETE CASCADE`.
4. **"Why does WorkTask→TaskCompletion use @OneToOne both ways?"**
   → One task has at most one completion record with a proof file. Owning side (`TaskCompletion.task` + `task_id` FK) is the correct design; `WorkTask.completion` is the inverse `mappedBy`.
5. **"How do you get the latest payroll for an employee?"**
   → `PayrollRepository.findLatestByEmployeeId` uses a subquery: month = `MAX(month)` for that employee. (A "latest by month" — ordered by month, not insertion.)
6. **"What is `@Version` on LeaveRequest?"**
   → Optimistic locking: Hibernate checks/updates `version` on each write; if two requests edit the same row, the second gets an `OptimisticLockException`. Prevents lost updates when admin and AI both modify a request.
7. **"How is leave balance calculated?"**
   → 24 days/year pro-rated by current month (`TOTAL_LEAVE_DAYS * monthsPassed / 12`) minus used approved days (sum of day counts). Noteworthy: it doesn't exclude weekends when *using* days — only when *submitting*.
8. **"What would happen to the FK if I inserted a leave_request with a non-existent employee_id?"**
   → `@JoinColumn(nullable = false)` + DB FK constraint → `DataIntegrityViolationException` (500) unless caught. Services fetch the employee first, so normally it can't happen.
9. **"Why `IDENTITY` generation vs SEQUENCE?"**
   → MySQL has no sequences; `IDENTITY` uses auto-increment, simplest correct choice for MySQL.
10. **"How are addresses related to employees?"**
    → Unidirectional `@OneToMany` with a `@JoinColumn` on the address (shared PK/FK pattern alternative). `orphanRemoval=true` deletes addresses removed from the list. Also, `Employee` duplicates address info as strings — redundant.

---

# 7. API Interview Questions

Use these real endpoints. For each: know the HTTP verb, why that verb, what the code does, what can go wrong, and the right status code.

### Q1: `POST /api/employees` (add employee)
- **Why POST?** Creating a new resource.
- **What happens:** `EmployeeController.addEmployee` receives multipart (`@RequestPart("employee")` JSON string + optional `photo`), parses JSON with `ObjectMapper`, calls `EmployeeService.addEmployee` which validates → checks duplicate email → generates `250x` ID → BCrypt-hashes password → saves photo → `employeeRepository.save`.
- **Failure modes:** bad JSON (400), duplicate email (400), DB down (500).
- **Status codes:** 200/400 here (ideally 201 Created).
- **Securing:** Currently open. I'd require an authenticated ADMIN via Spring Security before this endpoint.

### Q2: `GET /api/employees/{employeeId}` (get one)
- **Why GET?** Read-only.
- **What happens:** `employeeService.getEmployeeByEmployeeId(...)` returns `Optional<Employee>` → `map(ResponseEntity::ok).orElse(ResponseEntity.notFound())`.
- **Answer to practice:** "Optional.map + orElse returns 200 with the employee or 404."
- **Improvement:** never serialize the `password` field (it leaks the BCrypt hash — use `@JsonIgnore` or a DTO).

### Q3: `POST /api/leave-requests/{id}/status` (approve/reject)
- **Why POST, not PUT?** It's an action ("approve"), and the body is a partial update map, not a full replacement. (Purists would use PATCH; POST-for-action is common and defensible.)
- **What happens:** `AdminLeaveController` parses `{"status":"APPROVED","remarks":"...","override":true}` → `LeaveStatus.valueOf` → `updateLeaveStatusWithOverride` → save.
- **Validation:** `LeaveStatus.valueOf` throws `IllegalArgumentException` if the status string is invalid → caught → 400.
- **Securing:** This is `@Controller` + `@ResponseBody` with NO session check — anyone can approve leaves. Big red flag to own up to.

### Q4: `POST /api/payrolls/process-all`
- **Why POST?** Triggers a server-side computation/side effect (not idempotent-ish). 
- **What happens:** `PayrollService.processAllPayrolls` processes every employee for the current month; `processPayroll` checks `findByEmployeeIdAndMonth` first to avoid duplicates (recomputes if exists).
- **Status:** 200 with the list; 400 on error.
- **Failure:** if one employee fails, the whole loop could partially persist — I'd wrap each or the whole thing in a transaction and be careful about atomicity.

### Q5: `GET /api/payrolls/month/2026-06`
- **Why GET?** Fetch list by month.
- **What happens:** `@PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth month` → `payrollService.getPayrollsByMonth(month.atDay(1))`.
- **Answer to practice:** "Spring converts the `2026-06` path variable into a `YearMonth`, then I use the first day of the month to query."

### Q6: `POST /api/tasks` (create/assign task)
- **Why POST?** Create. Body is a `Map<String,Object>`.
- **What happens:** If no `employeeId` in the request, `TaskAIService.suggestEmployeeForTask` picks one via Gemini; otherwise uses provided ID; builds `WorkTask`, saves, pushes to WebSocket `/topic/tasks`.
- **Failure:** AI key dead → the no-employee path fails → 400. Honest answer: "AI suggestion currently fails because the committed API key is invalid; the explicit-employeeId path works."
- **Securing:** open endpoint.

### Q7: `POST /api/tasks/{taskId}/complete` (complete with proof)
- **Why POST + multipart?** Needs a file upload (`@RequestParam("file")`) + `notes`.
- **What happens:** requires task status `IN_PROGRESS` (else 400); `FileStorageService.storeFile` writes to `./uploads`; creates `TaskCompletion`, sets task `COMPLETED` + `completedAt`, pushes WS message.
- **Failure:** wrong status (400), file missing (multipart error).
- **Answer to practice:** "Completion is guarded by status — the task must be IN_PROGRESS before it can be completed, which keeps the state machine consistent."

### Q8: `GET /api/reports/statistics`
- **Why GET?** Read-only aggregation.
- **What happens:** real `totalEmployees` (employee count) + `monthlyPayroll` (sum), but **`activeProjects: 5` and `attendanceRate: 95` are hardcoded** (`// TODO`).
- **Honest answer:** "Two values are real, two are placeholders. I'd wire real attendance/project queries."

### Q9: `POST /emp-portal/leave/apply` (employee applies)
- **Why POST?** Create + side effect (AI processing).
- **What happens:** reads `employeeId` from session (must have visited `/emp-portal/dashboard` first — a subtle bug), validates dates/reason/balance, saves, calls Gemini, stores `aiStatus`/`aiRemarks`, keeps main `status = PENDING` for admin review.
- **Status:** 200 success / 400 validation.

### Q10: `GET /api/payments/create-payment-intent`? — **No, it's POST.**
- Trick to be aware of: `PaymentController` maps `POST /api/payments/create-payment-intent`. A common interviewer trap is asking why a "create" is a GET — in your code it's correctly POST. Say: "Creating a PaymentIntent is a POST because it's a server-side side effect (calls Stripe)."

---

# 8. Security Interview Questions

### The actual implementation (be truthful)

**Authentication flow (code trace):**
1. `login.html` posts email+password → `POST /authenticate` → `LoginController.authenticate` (`LoginController.java:28`).
2. `AuthService.authenticate` (`AuthService.java:29`):
   - `userRepository.findByEmail(email)` → if HR: `passwordEncoder.matches(password, stored)` → return `"HR"`.
   - If admin: try plaintext equality (legacy), then a hardcoded SHA-256 special case, then BCrypt → return `"ADMIN"`.
   - Fallback: `employeeRepository.findByEmail` → BCrypt, then plaintext fallback → `"EMPLOYEE"`.
3. On success, `LoginController` sets `session.setAttribute("userEmail", ...)` and `"userType"`, and returns `{redirect, userType}` JSON. `login.html` JS redirects.
4. Also exists: `POST /employee/login` (`EmployeeAuthController`) which authenticates via `EmployeeService.authenticateEmployee` and sets `employeeId`/`employeeName` in the session. **Two login paths — acknowledge the redundancy.**

**Authorization flow:** Page controllers read `session.getAttribute("userType")` and compare. Example: `AdminController.showAdminDashboard` (`if (!"ADMIN".equals(userType)) return "redirect:/login";`). Same pattern in `HRController`, `EmpPortalController`, `EmployeeDashboardController`.

**Password storage:** BCrypt hashes via `BCryptPasswordEncoder` (Spring Security). Admin/HR seeded in `Demo1Application.initUsers` with `encode("admin123")` / `encode("hr@123")`. Employees hashed on add/change.

**Roles:** Strings `"ADMIN"`, `"HR"`, `"EMPLOYEE"` stored in `users.role` / `employees.role`.

**Sessions:** Server-side `HttpSession`; `userType`/`userEmail`/`employeeId` attributes; logout calls `session.invalidate()`.

**Protected endpoints:** Only page routes check the session. **All `/api/**` endpoints are unauthenticated.**

**Weaknesses (own these):**
1. `SecurityConfig` = `permitAll("/**")` + CSRF disabled → no URL-level protection.
2. API endpoints (add/delete employee, process payroll, approve leave) have zero auth — the *approve-leave* endpoint returns "Unauthorized" JSON only in `HRController` variant, but the admin one (`AdminLeaveController`) has no check at all.
3. `TestController` exposes `/api/test/fix-admin-password` (resets admin password to plaintext `admin123`) and `/api/test/admin-info` (returns password length/first chars). These are debug endpoints that should not ship.
4. AuthService has plaintext-password fallbacks and a **hardcoded SHA-256 hash in source**.
5. Password hash leaks in JSON: `Employee` entity serialized directly includes `password`.

### Likely interviewer questions

**Q: "How does login work?"** → Trace §8 auth flow. Mention BCrypt `matches`, session attributes, and role-based redirect.

**Q: "How are passwords stored?"** → "BCrypt-hashed. `BCryptPasswordEncoder.encode()` before save, `matches()` at login. BCrypt is deliberately slow (salt + work factor), which slows offline brute force. I never store plaintext."

**Q: "How do you prevent SQL injection?"** → "Spring Data JPA uses parameterized/prepared statements (`:employeeId` params in `@Query`), and derived queries are built from validated method names — values are bound, not concatenated. For JPQL, the `@Param` bindings prevent injection. The SQL injection risk is basically nil with JPA; the bigger risk is missing authorization."

**Q: "Session vs JWT — why did you choose sessions?"** → "Simple server-side state for a server-rendered app; `userType` checks are straightforward. JWT would help for a separate frontend/API or stateless services, but adds token storage/expiry concerns. For this project sessions were the fast, correct-enough choice."

**Q: "How would you secure the /api/employees endpoints?"** → "Re-enable the Security filter chain: `requestMatchers("/api/**").hasRole("ADMIN")`, keep CSRF protection for cookie-session APIs or switch to a token, add method-level `@PreAuthorize`, and remove `@CrossOrigin("*")`."

**Q: "What is the difference between authentication and authorization?"** → "Authentication = who you are (verifying the password). Authorization = what you're allowed to do (role checks). In my app, authentication sets `userType`; authorization is the `if (!userType.equals(...))` guard."

**Q: "What are your biggest security issues?"** → The 5 weaknesses above. Own them and propose fixes (filter chain, remove TestController, `@JsonIgnore` on password, env-var keys, CSRF/JWT).

---

# 9. External API / Gemini Integration

### Complete flow (use this when asked)

```
Employee submits leave / HR creates task without an employee
   │
   ▼
Backend (LeaveRequestService / WorkTaskApiController)
   │  builds a prompt string (String.format in submitLeaveRequest;
   │  buildGeminiPrompt in GeminiAIService)
   │
   ▼
GeminiAIService / TaskAIService
   │  RestTemplate.postForEntity(URL, body, String.class)
   │  headers: Content-Type: application/json, x-goog-api-key: [key]
   │  body: { contents:[{parts:[{text: prompt}]}],
   │         generationConfig:{maxOutputTokens, temperature, topP, topK} }
   │
   ▼
External AI service  (generativelanguage.googleapis.com, model gemini-2.0-...)
   │  returns JSON: { candidates:[{content:{parts:[{text:"..."}]}}] }
   │
   ▼
Backend
   │  ObjectMapper parses candidates → parts[0].text
   │  strips markdown fences, extracts {...}, parses to Map
   │  validates "leave_status" + "remarks"; normalizes to enum
   │  saves aiStatus/aiRemarks (LeaveRequest) or assigns employee (task)
   │
   ▼
User  (sees AI decision in UI / task auto-assigned)
```

**Config source:** `gemini.api.key` / `gemini.api.url` in `application.properties`, injected via `@Value`. `AppConfig` provides the shared `RestTemplate` and `ObjectMapper` (with `JavaTimeModule`).

**Two consumers:** `GeminiAIService.processLeaveRequest(LeaveRequest)` (leave) and `TaskAIService.suggestEmployeeForTask` (task). Both share the same HTTP pattern.

**Robustness in the code:** parsing is defensive — strips ```json fences, extracts first `{...}`, falls back to keyword scanning ("approved"/"rejected"), defaults to PENDING, and never lets an AI failure break the request (catch → save with error remarks).

### Interview questions

**Q: "How does the backend call Gemini?"** → RestTemplate POST, JSON body, API key header. Trace the flow above.

**Q: "How is the API key handled?"** → "It's in `application.properties`, injected with `@Value`. That's fine for a demo but the key is committed to the repo — in production I'd use an environment variable or a secrets manager, and never commit it."

**Q: "How do you handle a failing or slow Gemini call?"** → "Wrapped in try/catch. On failure the leave request still saves with `aiStatus=PENDING` and an error remark; the app doesn't crash. There are no explicit timeouts configured on the RestTemplate though — that's a gap (I'd set connect/read timeouts via `RestTemplateBuilder`)."

**Q: "What if Gemini returns invalid JSON?"** → "The parser strips markdown fences, extracts the first `{...}`, and on failure falls back to scanning for 'approved'/'rejected' or defaults to PENDING — a graceful degradation path."

**Q: "How do you prevent prompt injection?"** → "Honest: the employee-provided reason is concatenated directly into the prompt (`buildGeminiPrompt`). I'd sanitize/truncate user input and constrain Gemini to structured JSON output only."

**Q: "How would you handle rate limits / retries?"** → "Not implemented. I'd add: `RestTemplate` timeouts, a retry with exponential backoff on 429/5xx, circuit breaking, and maybe a queue so AI calls don't block the request thread."

**Q: "Why did you choose Gemini?"** → "I chose Gemini because it had a generous free tier and a simple REST `generateContent` API; alternatives were OpenAI and Claude. The decision was pragmatic — the abstraction is isolated in `GeminiAIService`/`TaskAIService`, so swapping providers means changing only those two classes."

**Q: "What is the security concern with sending leave reasons to an external AI?"** → "Employee data leaves your servers. In production: anonymize/PII-strip the prompt, get consent, and consider data-processing agreements. The current prompt includes employee ID + reason."

---

# 10. "Why Did You Use This?" Questions

| Question | What the interviewer is testing | Truthful answer from the project | Production-grade answer |
|---|---|---|---|
| Why Spring Boot? | Tech choice maturity | "Fastest way to get MVC + JPA + DI working; auto-config removed boilerplate." | "Boot gives auto-config, embedded server, starters; right fit for a small monolith ERP. For very high scale I'd consider microservices/cloud." |
| Why MySQL? | DB fundamentals | "It was already on my machine; ACID compliance, FK support, mature driver, free." | "MySQL fits an OLTP HR system. Would add: Flyway migrations, connection pooling config (Hikari defaults are fine), read replicas if reporting grows." |
| Why JPA/Hibernate? | ORM understanding | "Repository interfaces auto-implement CRUD; `ddl-auto=update` created my tables." | "JPA = productive for CRUD; but I'd move to Flyway for schema and use projections/DTOs + `JOIN FETCH` to control queries." |
| Why controller→service→repository layering? | Architecture | "Separation of concerns — HTTP handling, business rules, data access." | "Standard layered monolith; adds testability. I'd add DTOs to stop leaking entities (and password hashes) in responses." |
| Why two login tables (users + employees)? | Schema design | "Admin/HR have no employee profile; employees have salary data. AuthService checks both." | "I'd unify into one `users` table with role + optional profile, or make admin/HR rows reference employees. Current design duplicates login logic." |
| Why POST /api/leave-requests/{id}/status for approve? | REST semantics | "It's an action on a resource with a small body — POST is the action verb." | "Acceptable; alternatively PATCH the status field, or a dedicated `POST /{id}/approve`." |
| Why session auth instead of JWT? | Security design | "Server-rendered pages; session attribute checks were simple." | "Sessions fine for monolith; JWT for API-first/stateless. Either way, move auth into Spring Security instead of hand-rolled checks." |
| Why Gemini? | External integration reasoning | "Free tier, simple REST API, easy to isolate behind a service." | "Isolated behind an interface so the provider is swappable; add timeouts, retries, rate-limit handling." |
| Why `double` for salary? | Data correctness | "Honest: convenience. It works for the demo." | "Use `BigDecimal` or integer minor units for money — floating point can't represent cents exactly." |
| Why a `Map<String,Object>` body for task creation instead of a DTO? | API design quality | "Fast to write; the controller reads keys." | "Use a `@RequestBody` DTO with validation (`@NotBlank` etc.) — type-safe and self-documenting." |
| Why `ddl-auto=update`? | Migration discipline | "Auto-created tables as I changed entities — fast for a demo." | "Use Flyway/Liquibase so schema changes are versioned and reviewable; `update` is unsafe for production." |
| Why WebSockets? | Real-time understanding | "Task and query changes push instantly via `/topic/tasks`." | "Good use case (event notifications). For scale, consider a broker (RabbitMQ) instead of the in-memory simple broker." |
| Why iText for PDF? | Library choice | "Simple programmatic PDF generation for pay slips." | "iText is fine; alternative is OpenPDF (AGPL-friendly fork)." |

---

# 11. Deep-Dive Interview Simulation (30 questions)

Order: L1 Basic → L2 Project → L3 Java → L4 Spring → L5 DB/JPA → L6 Security → L7 Design → L8 Debugging.

### Level 1 — Basic

**Q1. What did you build?** → A 30-second pitch from §1. Focus on roles, modules, and the three standouts (AI, Stripe, WebSockets). Location: whole project.

**Q2. What is a REST API?** → JSON over HTTP using methods/status codes; cite `/api/employees`, `/api/payrolls`.

**Q3. What is MySQL?** → Relational DB storing `employee_database` tables; SQL via JPA.

**Q4. What is a primary key?** → Unique row identifier; `@Id @GeneratedValue` on each entity. Location: `model/Employee.java:11`.

**Q5. What is a foreign key?** → Column referencing another table's PK; `@JoinColumn(name = "employee_id")` on `LeaveRequest`. Location: `model/LeaveRequest.java:14-16`.

### Level 2 — Project Understanding

**Q6. What are the main modules?** → Employees, leave (with AI), payroll (with PDF), work tasks (with WS + AI assignment), payments (Stripe), notifications.

**Q7. Walk through adding an employee.** → `POST /api/employees` multipart → `EmployeeController` → `ObjectMapper` parse → `EmployeeService.addEmployee` (validate, dedupe email, generate ID, hash password, save photo) → `save`. Location: `controller/EmployeeController.java:28`, `service/EmployeeService.java:50`.

**Q8. How does the leave flow work end-to-end?** → apply → validate → balance check → save → Gemini decision (`aiStatus`) → HR/admin approve/reject → status updated, `adminRemarks` set. Location: `service/LeaveRequestService.java:126`.

**Q9. How is payroll calculated?** → 50/30/20 split, PF 12% of basic, slab tax, employer PF + ₹5000 insurance → net + CTC. Location: `service/PayrollService.java:100-156`.

**Q10. How do tasks get assigned?** → explicit `employeeId` or Gemini suggestion; `WorkTaskApiController.createTask`. Location: `controller/WorkTaskApiController.java:53`.

**Q11. Why WebSockets here?** → Instant updates when tasks/query state changes. Location: `config/WebSocketConfig.java`.

**Q12. What role does the session play?** → `userType`/`userEmail`/`employeeId` for role checks and employee context. Location: `LoginController.java:41-42`.

### Level 3 — Java

**Q13. Explain the leave-balance stream.** → `stream().mapToInt(...).sum()`; sum approved days, pro-rate 24 days. Location: `service/LeaveRequestService.java:240-256`.

**Q14. What is Optional and why?** → Absence handling; `findByEmployeeId` returns `Optional<Employee>`, services `orElseThrow`. Location: `repository/EmployeeRepository.java:11`.

**Q15. How do you use enums?** → `LeaveStatus` + `@Enumerated(STRING)`. Location: `model/LeaveStatus.java`, `model/LeaveRequest.java:32-35`.

**Q16. What is a lambda in your code?** → `args -> { ... }` in `Demo1Application`; `orElseThrow(() -> new RuntimeException(...))`. Location: `Demo1Application.java:26`.

**Q17. How do you handle exceptions?** → services throw, controllers catch→400/404; `IOException`, `StripeException`, `RuntimeException`. Location: `controller/EmployeeController.java:47-66`.

**Q18. Why final + constructor injection in GeminiAIService?** → immutable dependencies, easy testing. Location: `service/GeminiAIService.java:34-54`.

### Level 4 — Spring Boot

**Q19. What does @SpringBootApplication do?** → 3-in-1 annotation. Location: `Demo1Application.java:12`.

**Q20. Difference between @RestController and @Controller?** → JSON vs view names; cite both from your code. Location: `controller/EmployeeController.java:18`, `controller/PayrollController.java:20`.

**Q21. How does dependency injection work in your app?** → Field injection (`@Autowired`) + constructor injection; beans from `@Service`/`@Repository`/`@Configuration`. Location: `service/EmployeeService.java:31`, `config/AppConfig.java:12`.

**Q22. How does @Transactional work?** → proxy wraps method, commit/rollback. Cite `@Transactional(readOnly=true)` on `getEmployeeById`. Location: `service/EmployeeService.java:314`.

**Q23. How does Spring Data generate queries?** → method-name parsing; `findByEmployee_EmployeeId`. Location: `repository/LeaveRequestRepository.java:16`.

**Q24. What happens when the app starts?** → Spring context → beans → `CommandLineRunner.initUsers` deletes + seeds admin/HR. Location: `Demo1Application.java:25-47`.

### Level 5 — Database / JPA

**Q25. Map out the entities and relationships.** → Use the diagram in §6.

**Q26. What is @Version used for?** → Optimistic locking on LeaveRequest. Location: `model/LeaveRequest.java:50-51`.

**Q27. Explain the @OneToOne between WorkTask and TaskCompletion.** → owning `task_id` FK; inverse `mappedBy`. Location: `model/TaskCompletion.java:13-15`, `model/WorkTask.java:49-50`.

**Q28. What are cascade and orphanRemoval?** → `cascade=ALL` propagates saves/deletes; `orphanRemoval=true` deletes removed children. Location: `model/Employee.java:59-61`.

**Q29. How do you query the latest payroll?** → subquery with `MAX(month)`. Location: `repository/PayrollRepository.java:35-36`.

### Level 6 — Security

**Q30. How do you authenticate?** → BCrypt + session (see §8). → **What are the weaknesses?** → permitAll, open APIs, TestController backdoor, hashed-password leaks, plaintext fallbacks. Own all five and give fixes.

### Level 7 — System Design (extended)

**Q31. How would you scale this?** → Caching (Redis) for reads, background job queue for payroll/AI, read replica for reports, move AI calls off the request thread.

**Q32. How would you handle 1000 concurrent payroll requests?** → `processAllPayrolls` per employee + transactional isolation; idempotency via unique (employee, month); retry semantics.

### Level 8 — Debugging / Failure Scenarios

**Q33. The leave page shows 500 — how do you debug?** → Check logs; here it's `/admin/attendance` referencing `employee.presentDays` which doesn't exist on the model (`admin/attendance.html:155`). Or the `double`-null bug: `getTotalDeductionsByEmployeeId` returns primitive `double` but the aggregate returns null for a new employee → `AopInvocationException` → 500 on `/emp-portal/payroll` (`PayrollRepository.java:26-27`).

**Q34. Gemini calls fail — why?** → Committed API key invalid (`API_KEY_INVALID`). Graceful degradation keeps the request working; `aiRemarks` stores the error. Fix: valid key / env var.

**Q35. `/home` returns 500 — why?** → `HomeController.home()` returns `"home"` but no `home.html` exists. Fix: add template or redirect.

**Q36. A task can't be completed — why?** → `completeTask` requires status `IN_PROGRESS` and a file part; otherwise 400. Explain the state-machine guard.

---

# 12. Red Flag Questions ("What I'm most likely to get caught on")

1. **"Is your app actually secure?"** — No. `permitAll("/**")`, CSRF disabled, all APIs unauthenticated. **Learn:** exactly what `SecurityFilterChain` would look like to fix it; be ready to write a basic rule set.
2. **"Why does the API response include a password hash?"** — `Employee` serialized directly. **Learn:** `@JsonIgnore` / DTOs to exclude fields.
3. **"What is that hardcoded SHA-256 string in AuthService?"** — Dead legacy code + a credential-ish string in source. **Learn:** why it's there (old fallback) and why it's bad (hardcoded hashes, plaintext compare).
4. **"Your Gemini key — is it real?"** — It's committed AND invalid. **Learn:** config hygiene, env vars, and how to *say* "it's a demo key that expired."
5. **"Your TestController resets the admin password — why is that in production code?"** — Debug endpoints. **Learn:** honest framing: "it was a local testing aid; I would remove it before production."
6. **"Why is /home broken?"** — Missing template. **Learn:** know exactly which routes 500 and why, so you're not surprised.
7. **"Why does attendance show 500?"** — Template references `employee.presentDays`/`absentDays`/`attendancePercentage` that the model doesn't have. **Learn:** the model fields vs the template's expectations.
8. **"Why does /emp-portal/payroll 500 for a new employee?"** — primitive `double` repo method vs `null` result. **Learn:** the `AopInvocationException` cause and the fix (use `Double`/`Long` wrapper or `COALESCE`).
9. **"Why are attendanceRate and activeProjects hardcoded?"** — TODO placeholders in `ReportsController`. **Learn:** be upfront.
10. **"Why two login endpoints (/authenticate and /employee/login)?"** — Redundancy. **Learn:** trace both and explain why one is redundant.
11. **"Flyway is enabled but doesn't run — explain."** — `spring.flyway.enabled=true` but no `flyway-core` dep. **Learn:** the relationship between config and classpath.
12. **"How does your leave AI decision actually affect the status?"** — It sets `aiStatus` and leaves `status=PENDING`; the admin is the final decider. **Learn:** the two-status design and why (AI = recommendation, not authority).

---

# 13. Learning Roadmap

Prioritized. Complete P0 before you speak about the project at all.

### P0 — Must know before mentioning the project
1. **Spring Boot basics:** `@SpringBootApplication`, embedded Tomcat, `mvnw spring-boot:run`.
2. **DI/IoC:** bean creation, `@Component`/`@Service`/`@Repository`, field vs constructor injection.
3. **Spring Data JPA:** repository interfaces, derived queries, `save`/`findById`/`findAll`.
4. **Entities:** `@Entity`, `@Id`, `@GeneratedValue`, `@Column`, `@Table`, `@Enumerated`, `@ManyToOne`/`@OneToMany`/`@OneToOne`.
5. **HTTP + REST:** verbs, status codes, `@RestController`, `@GetMapping`/`@PostMapping`/`@PutMapping`/`@DeleteMapping`, `@RequestBody`, `@PathVariable`, `@RequestParam`.
6. **BCrypt basics:** `PasswordEncoder`, why hashing matters, why not plaintext.
7. **Sessions:** `HttpSession` set/get/invalidate — used throughout.
8. **Your broken spots:** `/home`, `/admin/attendance`, `/emp-portal/payroll` 500s; Gemini key failure; security gaps. You must be able to explain these before an interviewer finds them.

### P1 — Important for the technical interview
9. **Transactions:** `@Transactional`, rollback, readOnly.
10. **Streams + Optional:** the leave-balance stream, `orElseThrow`.
11. **Enums + `@Enumerated(EnumType.STRING)`.**
12. **Relationships in depth:** mappedBy vs owning side; cascade/orphanRemoval; lazy vs eager.
13. **Spring Security filter chain** (conceptually) so you can propose the correct fix for your permitAll config.
14. **Exception handling:** `@ControllerAdvice`/`@ExceptionHandler`, ResponseEntity status mapping (to propose improvements).
15. **Thymeleaf basics:** `th:each`, `th:text`, `th:if` — since pages are Thymeleaf.
16. **RestTemplate + JSON parsing** for the Gemini flow.
17. **Multipart file upload** (`@RequestPart`, `MultipartFile`).

### P2 — Good to know
18. **Optimistic locking** (`@Version`) and when to use it.
19. **JPQL `@Query`, `@Modifying`, `@Param`, subqueries.**
20. **WebSockets/STOMP:** `@MessageMapping`, `/topic`, SockJS.
21. **Stripe PaymentIntent** flow (clientSecret → Elements).
22. **iText PDF generation** basics.
23. **`@Value` / config injection / profiles.**
24. **CORS** semantics and `@CrossOrigin`.
25. **Jackson:** `ObjectMapper`, `JavaTimeModule`, `TypeReference`, `@JsonManagedReference`/`@JsonBackReference` (know why they prevent infinite recursion).

### P3 — Optional (nice-to-have for senior talk)
26. **Flyway/Liquibase** migrations and why `ddl-auto=update` is bad in prod.
27. **Caching (Redis), connection pooling, read replicas.**
28. **Microservices vs monolith** tradeoffs (so you can justify the monolith).
29. **Docker** for deployment.
30. **CI/CD + testing** (JUnit/MockMvc) — you currently have only a context-load test; be ready to say what you'd add.

---

### Final advice

- **Rehearse the 30-second and 2-minute pitches** until they're conversational.
- **Run the project** (`.\mvnw.cmd spring-boot:run` on a free port) and click through every module — muscle memory beats memorization.
- **Be the one who names the flaws.** Interviewers trust candidates who say "this is a demo-grade security setup; here's how I'd harden it" over candidates who claim everything is perfect.
- **When unsure, say "let me look at the code"** — in an interview you can describe the class and its file, which proves you actually wrote it.
