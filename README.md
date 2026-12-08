<div align="center">

# WorkSphere — ERP System

**A full-stack HR / employee-management ERP built with Spring Boot 3, Thymeleaf, and MySQL.**

Role-based dashboards for **Admin**, **HR**, and **Employees** · Leave management with AI recommendations · Payroll with PDF pay slips · Task workflows with file proofs · Real-time notifications

[![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.2-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![MySQL](https://img.shields.io/badge/MySQL-8-blue?logo=mysql)](https://www.mysql.com/)
[![Thymeleaf](https://img.shields.io/badge/Thymeleaf-3.1-green)](https://www.thymeleaf.org/)

</div>

---

## Overview

**WorkSphere** is a monolithic, server-rendered web application for managing people operations inside an organisation. It combines HR administration, employee self-service, payroll and task management in one Spring Boot application.

The UI is built with **Thymeleaf** templates and vanilla JavaScript that calls the app's own JSON endpoints. The backend is a classic layered Spring application (`Controller → Service → Repository → JPA → MySQL`), with a few external integrations:

- **Google Gemini** for AI leave recommendations and task-assignment suggestions
- **Stripe** (test mode) for the pay-slip payment flow
- **WebSocket / STOMP** for real-time task and notification updates
- **iText** for generating PDF pay slips

> This is a **learning / portfolio project**, not a production system. Known gaps are documented honestly in [Known Limitations](#known-limitations).

---

## Features

### Implemented

- **Authentication & roles** — session-based login for `ADMIN`, `HR`, and `EMPLOYEE`; BCrypt password hashing for employee accounts.
- **Employee management** — create, list, view, update, delete, photo upload, and auto-generated employee IDs.
- **Leave management** — employees apply for leave, the app calculates duration and detects overlaps, and Gemini records an AI recommendation. HR/Admin make the final approve/reject decision (with an AI-override option).
- **Leave balance** — yearly allowances tracked per leave type.
- **Payroll** — monthly payroll calculation (basic, HRA, special allowance, PF, tax slabs, net, CTC), batch processing, summary dashboards, and **PDF pay-slip generation**.
- **Task management** — HR assigns tasks (with AI-suggested employees), employees start tasks, ask questions, and submit completion with proof files; HR resolves queries.
- **Dashboards & reports** — Admin, HR and Employee dashboards with live statistics and Chart.js charts.
- **Real-time notifications** — STOMP-over-WebSocket broker with SockJS client.
- **Stripe payment flow** — PaymentIntent created from the pay-slip page in **test mode**.
- **REST API layer** — JSON endpoints under `/api/**` alongside the server-rendered pages.

### Known Limitations

These are intentional, documented gaps — useful as a roadmap rather than hidden surprises:

- **Security hardening is incomplete.** Spring Security is configured with `permitAll()` and CSRF disabled; many `/api/**` endpoints are not protected by a filter chain.
- **Attendance tracking is not implemented** — the admin attendance page is not backed by working endpoints.
- **AI integration requires your own Gemini API key.** Without `GEMINI_API_KEY`, AI recommendations are skipped.
- **Reports download is a stub**, and a few dashboard figures are hardcoded.
- **Flyway is configured but not on the classpath**, so schema changes are actually driven by Hibernate `ddl-auto=update`. The SQL files under `db/migration` are retained for reference only.
- **Minimal automated tests** — a single Spring context-load test.
- **Demo seed accounts** are re-created on every startup, and a few pages/actions reference endpoints that are not fully wired.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language / runtime | Java 17 |
| Framework | Spring Boot 3.4.2 |
| Web | Spring MVC, Thymeleaf 3.1, embedded Tomcat |
| Persistence | Spring Data JPA, Hibernate 6, MySQL 8 |
| Security | Spring Security 6, BCrypt |
| Real-time | Spring WebSocket, STOMP, SockJS |
| Payments | Stripe Java SDK 22 (test mode) |
| Documents | iText 5 |
| AI | Google Gemini REST API |
| Build | Maven 3.9 (wrapper included) |
| UI assets | Bootstrap 5, Font Awesome, Chart.js |

---

## Architecture

```
Browser
  │  GET /page              → Thymeleaf view
  │  fetch() /api/**        → JSON REST
  ▼
Controllers  (com.example.demo.controller)
  ▼
Services     (com.example.demo.service)
  ▼
Repositories (Spring Data JPA)
  ▼
MySQL  `employee_database`
  ▲
  └── External: Gemini API · Stripe API · iText (in-memory PDF)
```

**Package layout**

```
com.example.demo
├── Demo1Application.java   Application entry point + demo user seeding
├── config/                 Security, Web, WebSocket, Stripe, RestTemplate config
├── controller/             MVC page controllers + JSON REST controllers
├── model/                  JPA entities and enums
├── repository/             Spring Data JPA interfaces
└── service/                Business logic (AI, payroll, leave, tasks, files…)
```

---

## Database

Schema is derived from the JPA entities and created/updated by Hibernate (`ddl-auto=update`) against a MySQL database named `employee_database`.

| Table | Purpose |
|---|---|
| `users` | Admin / HR login accounts |
| `employees` | Employee records (profile, salary, role, photo) |
| `addresses` | Permanent / residential addresses |
| `leave_requests` | Leave applications + AI/admin decisions |
| `payrolls` | Monthly payroll per employee |
| `work_tasks` | Assigned tasks and status |
| `task_queries` | Employee questions on tasks |
| `task_completions` | Completion notes and proof files |
| `notification` | Notification records |

Key relationships: one **Employee** has many leave requests, payrolls, tasks, and addresses; a **WorkTask** has many queries and one optional completion.

---

## API Overview

A selection of the JSON endpoints (see the controllers for the full list):

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/employees` | List employees |
| `POST` | `/api/employees` | Create employee |
| `PUT` | `/api/employees/{id}` | Update employee |
| `DELETE` | `/api/employees/{id}` | Delete employee |
| `GET` | `/api/payroll/{employeeId}` | Payroll for an employee |
| `GET` | `/api/payroll/{employeeId}/{month}` | Payroll for a specific month |
| `GET` | `/api/tasks` | List tasks |
| `POST` | `/api/tasks` | Create task |
| `GET` | `/api/tasks/{taskId}/queries` | Task questions |
| `GET` | `/api/tasks/suggestion` | AI-suggested assignee |
| `GET` | `/api/emp-portal/leave-balance/{employeeId}` | Leave balance |
| `GET` | `/api/payment/intent` | Create Stripe PaymentIntent (test) |

> ⚠️ Do not expose this app publicly as-is — most API routes are unauthenticated (see [Known Limitations](#known-limitations)).

---

## Getting Started

### Prerequisites

- **JDK 17+**
- **MySQL 8.x** running locally
- Maven (the wrapper `mvnw` / `mvnw.cmd` is included — no global install needed)

### 1. Create the database

```sql
CREATE DATABASE employee_database;
```

Hibernate will create/update the tables on first run.

### 2. Configure secrets locally

Real credentials are **not** committed. Copy the template and fill in your own values:

```powershell
Copy-Item .env.example application-local.properties
```

Then edit `application-local.properties` (it is git-ignored) or set the variables as environment variables:

| Variable | Description |
|---|---|
| `DB_URL` | JDBC URL, e.g. `jdbc:mysql://localhost:3306/employee_database` |
| `DB_USERNAME` | MySQL username |
| `DB_PASSWORD` | MySQL password |
| `GEMINI_API_KEY` | Google Gemini API key (optional; AI features are skipped without it) |
| `GEMINI_API_URL` | Gemini model endpoint (has a default) |
| `STRIPE_SECRET_KEY` | Stripe secret key (test mode) |
| `STRIPE_PUBLISHABLE_KEY` | Stripe publishable key (test mode) |

`application.properties` imports `application-local.properties` automatically when present.

### 3. Run the application

```powershell
# Windows
.\mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

Open **http://localhost:8080**.

### 4. Default demo accounts

The application seeds demo users on startup (see `Demo1Application.java`):

| Role | Email |
|---|---|
| Admin | `admin.worksphere@gmail.com` |
| HR | `hr.worksphere@gmail.com` |

> Change these credentials before using the app for anything beyond local development.

### Build

```powershell
.\mvnw.cmd clean package
# Produces target/ERP_System-0.0.1-SNAPSHOT.jar
java -jar target/ERP_System-0.0.1-SNAPSHOT.jar
```

---

## Project Structure

```
ERP_System/
├── src/main/java/com/example/demo/   Application source
├── src/main/resources/
│   ├── application.properties        Config with environment placeholders
│   ├── db/migration/                 Reference SQL migrations (Flyway not active)
│   ├── static/                       CSS, JS, images
│   └── templates/                    Thymeleaf pages
├── src/test/                         Tests
├── docs/                             Deeper design / audit documentation
├── .env.example                      Template for local configuration
├── mvnw / mvnw.cmd                   Maven wrapper
└── pom.xml
```

---

## Documentation

More detailed notes live in [`docs/`](docs):

- [`01-codebase-overview.md`](docs/01-codebase-overview.md) — full codebase audit
- [`02-feature-audit.md`](docs/02-feature-audit.md) — feature-by-feature status
- [`03-interview-preparation.md`](docs/03-interview-preparation.md) — architecture and interview notes
- [`04-github-readiness.md`](docs/04-github-readiness.md) — publication and security checklist
- [`05-portfolio-and-project-story.md`](docs/05-portfolio-and-project-story.md) — project narrative

---

## Roadmap

- [ ] Harden security: enable the Spring Security filter chain and protect `/api/**`
- [ ] Add a real attendance module
- [ ] Add `flyway-core` and make migrations the source of truth for schema
- [ ] Move AI calls off the request thread (async + retries/timeouts)
- [ ] Replace the report-download stub and hardcoded dashboard figures
- [ ] Add unit and integration tests
- [ ] Add Docker / deployment configuration

---

## License

No license has been chosen yet. If you plan to use or distribute this project, add a `LICENSE` file (MIT is a good default for portfolio projects).
