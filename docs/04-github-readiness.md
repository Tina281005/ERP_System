# ERP System — GitHub Readiness Report

**Project:** `D:\Java Project\ERP_System\ERP_System`
**Audit date:** 2026-08-16
**Status:** ⚠️ **NOT READY to publish** — real secrets are committed in source files. Fix sections 1–4 first.

This report is based on a full repository scan (every tracked-able file was inspected for secret patterns and sensitive content). **No secrets are printed in this document** — all real values are shown as `[SECRET REDACTED]`.

---

# 1. Secrets Audit

## What was found (values redacted)

| # | Location | What it is | Severity |
|---|---|---|---|
| 1 | `src/main/resources/application.properties` | MySQL username + **password** (`spring.datasource.*`), Gemini API key (`gemini.api.key`), **Stripe secret key** (`stripe.secret.key`), **Stripe publishable key** (`stripe.publishable.key`) | 🔴 CRITICAL |
| 2 | `src/main/java/com/example/demo/GeminiAPIService.java` | **Hardcoded Gemini API key** in a `static final String API_KEY` | 🔴 CRITICAL |
| 3 | `src/main/resources/credentials.json` | **Google service-account private key** (RSA `BEGIN ... PRIVATE KEY`, `private_key`, `client_email`, `project_id`) | 🔴 CRITICAL |
| 4 | `src/main/resources/gemini-credentials.json` | **Second Google service-account private key** | 🔴 CRITICAL |
| 5 | `src/main/resources/templates/payroll-slip.html` | **Stripe publishable key** hardcoded in the page's JavaScript (`stripeKey`), with a literal fallback comparison | 🔴 HIGH |
| 6 | `target/classes/application.properties`, `target/classes/credentials.json`, `target/classes/gemini-credentials.json` | **Copies of all the above secrets** inside the build output | 🔴 HIGH (mitigated by ignoring `target/`) |
| 7 | `src/main/java/com/example/demo/controller/TestController.java` | `POST /api/test/update-admin-password` and `GET /api/test/fix-admin-password` — unauthenticated endpoints that **set the admin password to a hardcoded plaintext** `[SECRET REDACTED]` and reveal password metadata (`/api/test/admin-info` returns hash length + first 10 chars) | 🔴 HIGH |
| 8 | `src/main/java/com/example/demo/service/AuthService.java` | **Hardcoded SHA-256 password hash** of the admin password compared in a "special case" branch | 🟠 MEDIUM |
| 9 | `src/main/java/com/example/demo/Demo1Application.java` | **Default admin/HR credentials** seeded at startup (`admin.worksphere@gmail.com` / `[SECRET REDACTED]`, `hr.worksphere@gmail.com` / `[SECRET REDACTED]`) — these are default login credentials visible in source | 🟠 MEDIUM |
| 10 | `uploads/task_9_*.zip` (×2) | Backup zip archives containing the **entire project including `application.properties`, `credentials.json`, `gemini-credentials.json`, and compiled classes** — i.e. the secrets again | 🔴 HIGH |
| 11 | `src/main/resources/static/images/2501..2507.*` | **Employee profile photos of real people** | 🟠 PRIVACY |
| 12 | `uploads/*.png` | Screenshots + user-uploaded images | 🟢 LOW |

## What was checked and is CLEAN

- `mvnw`, `mvnw.cmd` — only Maven Wrapper env-var placeholders (`MVNW_USERNAME/MVNW_PASSWORD`), no real credentials.
- `db/migration/*.sql` (V7–V21) — only schema DDL; the `PASSWORD` match is the SQL keyword, **no secrets**.
- `pom.xml` — no credentials.
- `docs/` — audit docs; note `docs/02-feature-audit.md` and `docs/03-interview-preparation.md` reference the *location* of secrets (as `[SECRET / CREDENTIAL REDACTED]`) — safe.
- `.github/` (parent dir) — tooling hooks only, no secrets.
- `.vscode/settings.json`, `.settings/*` — IDE config, no secrets.
- All templates (except `payroll-slip.html`) — no hardcoded secrets; `settings.html` calls APIs that don't exist but that's a code issue, not a secret.
- No `.env`, `.env.example`, or `application.yml` files exist.

## What is NOT committed but must never be

- The **MySQL database** itself (local `employee_database`) — it contains real employee records (salary, PII) and the seeded user hashes. It is not in the repo; keep it that way.

---

# 2. GitHub Risk Report

| File | Risk | Reason | Recommended Action |
| ---- | ---- | ------ | ------------------ |
| `src/main/resources/application.properties` | 🔴 **DO NOT COMMIT** | Live DB password, Gemini key, Stripe keys | Replace values with placeholders / env vars (see §4) |
| `src/main/java/com/example/demo/GeminiAPIService.java` | 🔴 **DO NOT COMMIT** | Hardcoded Gemini API key | Remove the key; read from `@Value`/env |
| `src/main/resources/credentials.json` | 🔴 **DO NOT COMMIT** | Google service-account private key | Delete or gitignore; never publish |
| `src/main/resources/gemini-credentials.json` | 🔴 **DO NOT COMMIT** | Google service-account private key | Delete or gitignore; never publish |
| `src/main/resources/templates/payroll-slip.html` | 🟠 **REVIEW** | Hardcoded Stripe publishable key in JS | Inject via `@Value`/env; publishable key is public but shouldn't be a literal |
| `src/main/java/com/example/demo/controller/TestController.java` | 🟠 **REVIEW** | Unauth admin-password reset + password metadata leak | Remove file or annotate `@Profile("dev")`; fix/delete the hardcoded password |
| `src/main/java/com/example/demo/service/AuthService.java` | 🟠 **REVIEW** | Hardcoded admin hash; plaintext password fallbacks | Remove the special-case branch |
| `src/main/java/com/example/demo/Demo1Application.java` | 🟠 **REVIEW** | Default admin/HR credentials in code | Document as demo defaults OR read from env; never `deleteAll()` on startup in prod |
| `uploads/task_9_*.zip` (×2) | 🔴 **DO NOT COMMIT** | Backup zips embedding all secrets + full project | Delete from `uploads/` |
| `src/main/resources/static/images/2501..2507.*` | 🟠 **REVIEW** | Real-person photos | Replace with placeholders or confirm consent |
| `target/` | 🟢 **SAFE** (if ignored) | Build output; contains secret copies | Already in `.gitignore` — verify before first commit |
| `uploads/` | 🟠 **REVIEW** | Runtime-uploaded task proof files + screenshots | Add `uploads/` to `.gitignore` |
| `.mvn/wrapper/maven-wrapper.properties` | 🟢 SAFE | Maven wrapper config, no secrets | Commit (or not — your choice) |
| `mvnw`, `mvnw.cmd` | 🟢 SAFE | Maven wrapper scripts | Commit |
| `pom.xml` | 🟢 SAFE | Build config | Commit |
| `docs/` | 🟢 SAFE | Markdown docs (secrets already redacted) | Commit |
| `src/main/java/...` (all other code) | 🟢 SAFE | Application source | Commit |
| `src/main/resources/templates/`, `static/` | 🟢 SAFE | UI templates, CSS, JS, logos | Commit |
| `.classpath`, `.project`, `.settings/`, `.vscode/` | 🟢 SAFE (ignored) | IDE files | Keep ignored (already in `.gitignore`) |
| `HELP.md` | 🟢 SAFE | Spring initializer boilerplate | Optional — remove or keep |
| `.gitattributes` | 🟢 SAFE | Line-ending config | Commit |

---

# 3. .gitignore

The existing `.gitignore` already covers: `target/`, Eclipse/STS, IntelliJ, NetBeans, VS Code, and Maven wrapper jar exclusions. **Additions needed:**

```gitignore
# Build output
target/

# Runtime uploads (task proof files, employee photos, screenshots, backup zips)
uploads/
!uploads/.gitkeep

# Secrets — NEVER commit
*.json
# (only if you remove the credential JSONs; see warning below)

# Environment / local config
.env
.env.*
!.env.example
application-local.properties
application-prod.properties

# Logs
*.log
logs/

# OS files
.DS_Store
Thumbs.db
desktop.ini

# IDE extras not already covered
*.swp
*.swo
.idea/
*.iws
*.iml

# Maven local repo
.m2/
```

> ⚠️ **Warning about `*.json`:** the project *uses* JSON files for logic (e.g. if you later add a `data.json`), so blanket-ignoring `*.json` will hide future non-secret files. **Safer alternative:** ignore the two credential files by name:
>
> ```gitignore
> # Secrets
> src/main/resources/credentials.json
> src/main/resources/gemini-credentials.json
> ```
>
> I recommend **deleting** `credentials.json` and `gemini-credentials.json` entirely (they're unused by `GeminiAIService`, which authenticates via `x-goog-api-key` header, not OAuth service account) — see §4.

---

# 4. Configuration Cleanup Plan

Convert hardcoded config into environment variables. **All examples use placeholders — never your real values.**

## Step 1 — `src/main/resources/application.properties`

Replace the secret lines with env-var references:

```properties
# Database (was: spring.datasource.username/password)
spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/employee_database}
spring.datasource.username=${DB_USERNAME:root}
spring.datasource.password=${DB_PASSWORD:}

# Gemini AI (was: gemini.api.key)
gemini.api.key=${GEMINI_API_KEY:}

# Stripe (was: stripe.secret.key / stripe.publishable.key)
stripe.secret.key=${STRIPE_SECRET_KEY:}
stripe.publishable.key=${STRIPE_PUBLISHABLE_KEY:}
```

The `${VAR:default}` syntax gives a default when the env var is unset — helpful for local dev.

## Step 2 — Create `.env.example` (committed, placeholders only)

```env
# Copy to .env and fill with real values. NEVER commit .env.
DB_URL=jdbc:mysql://localhost:3306/employee_database
DB_USERNAME=your_db_user
DB_PASSWORD=your_db_password
GEMINI_API_KEY=your_gemini_key
STRIPE_SECRET_KEY=sk_test_xxx
STRIPE_PUBLISHABLE_KEY=pk_test_xxx
```

## Step 3 — How to load `.env` locally

Spring Boot does **not** read `.env` files automatically. Options:
- Set them in your OS/IDE run configuration, **or**
- Add a small loader (e.g. a `@Configuration` with `dotenv-java`, or a Spring Boot `spring.config.import=optional:file:.env[.properties]` — supported in Boot 3.x via `spring.config.import`), **or**
- Export them in the shell before `mvnw spring-boot:run`.

## Step 4 — `GeminiAPIService.java` (root package, orphaned)

This class is **dead code** with a hardcoded key. Best: **delete the file**. If you keep it, read the key:

```java
@Value("${gemini.api.key:}")
private String apiKey;
```

## Step 5 — `payroll-slip.html`

Replace the literal with an injected value:

```html
const stripeKey = /*[[${@environment.getProperty('stripe.publishable.key', '')}]]*/ '';
```

(The Thymeleaf inline expression is already the pattern in the file — just remove the hardcoded literal fallback.)

## Step 6 — `TestController.java`

**Delete it** (or move to a `dev` profile). It contains a plaintext admin-password reset and reveals hash metadata. If you need a local password tool, use a `@Profile("dev")` class or a standalone script.

## Step 7 — `Demo1Application.java`

Read seed credentials from env instead of literals:

```java
admin.setPassword(passwordEncoder.encode(System.getenv().getOrDefault("ADMIN_PASSWORD", "ChangeMe123!")));
```

Or gate the seeding behind a profile so it never wipes users in prod.

## Step 8 — Delete the credential JSONs

`credentials.json` and `gemini-credentials.json` are **not used** (Gemini calls use the `x-goog-api-key` header). Delete them. If they are ever needed, load the path from env:

```properties
gemini.credentials.path=${GEMINI_CREDENTIALS_PATH:}
```

---

# 5. Git History Risk

**Determination: LOW.** This directory is **not yet a Git repository** (no `.git` anywhere under `D:\Java Project\ERP_System\ERP_System`, and the parent `D:\Java Project\ERP_System` is not a repo either). There is **no commit history**, so no secrets are burned into history today.

**Prevention is the priority.** If you follow §1–§4 *before* the first `git add`, no secret ever enters history.

**However:** secrets were *created* in this workspace and exist in working files and in `target/`. Action items:

- **Before any commit:** scrub §1 items (delete credential JSONs, remove keys from `application.properties`, delete `TestController` or fix it, remove `uploads/*.zip`).
- **Do NOT use `git add .`** blindly. Use `git add` on specific paths (see §9).
- **If you ever accidentally publish a secret later**, immediately:
  1. `git rm --cached` the file and commit.
  2. **Rotate the credential** (they must be treated as exposed once they touch a remote):
     - MySQL password → change it.
     - Gemini API key → revoke in Google AI Studio, issue a new one.
     - Stripe test keys → regenerate in the Stripe dashboard (they're test-mode, lower risk, but rotate anyway).
     - Google service-account → create a new key, delete the old one in GCP IAM.
  3. Rewrite history if the repo is already pushed: `git filter-repo` (or `filter-branch`), then `git push --force`. Note: any clone/PR/fork that already fetched the history still has the secret → rotation is the only true fix.

---

# 6. Build Verification

Actual results recorded (2026-08-16, Maven 3.9.9 wrapper, JDK 21 targeting Java 17):

| Goal | Command | Result | Notes |
| ---- | ------- | ------ | ----- |
| Clean | `mvnw clean` | ✅ **BUILD SUCCESS** | First offline attempt failed due to a corrupt local `maven-clean-plugin` in `~/.m2` (missing `plexus-utils`); an online run re-downloaded it and succeeded. **Environment issue, not project issue.** |
| Test | `mvnw test` | ✅ **BUILD SUCCESS** — `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0` | Only test is `Demo1ApplicationTests.contextLoads()` (Spring context boots). |
| Package | `mvnw package -DskipTests` | ✅ **BUILD SUCCESS** | Produced `target/ERP_System-0.0.1-SNAPSHOT.jar` (76 MB), `Main-Class: JarLauncher`, `Start-Class: com.example.demo.Demo1Application` — valid executable Spring Boot jar. |

**Takeaways for the README:**
- The project builds and the context-load test passes.
- **Only one test exists.** Be honest in the README ("minimal test coverage").
- Offline builds may fail on a fresh machine until dependencies are fetched once.

---

# 7. GitHub Repository Structure

Recommended layout after cleanup:

```
erp-system/                     # repo root
├── .github/                    # (optional) CI, issue templates, PR templates
│   ├── workflows/
│   │   └── build.yml           # optional: mvn verify on push
│   └── ISSUE_TEMPLATE/
├── .gitignore
├── .gitattributes
├── LICENSE                     # pick one (MIT recommended for portfolio)
├── README.md
├── pom.xml
├── mvnw / mvnw.cmd
├── .mvn/wrapper/
├── docs/
│   ├── 01-codebase-overview.md
│   ├── 02-feature-audit.md
│   ├── 03-interview-preparation.md
│   └── 04-github-readiness.md  # this file
├── src/
│   ├── main/java/com/example/demo/
│   │   ├── Demo1Application.java
│   │   ├── controller/
│   │   ├── service/
│   │   ├── repository/
│   │   ├── model/
│   │   ├── config/
│   │   └── (remove GeminiAPIService.java root copy)
│   ├── main/resources/
│   │   ├── application.properties   # env-var placeholders only
│   │   ├── db/migration/
│   │   ├── schema.sql
│   │   ├── static/                  # css, js, images (review photos)
│   │   └── templates/
│   └── test/java/com/example/demo/
│       └── Demo1ApplicationTests.java
└── uploads/                    # gitignored (runtime files)
```

Notes:
- `schema.sql` and `db/migration/` both exist and **conflict** (migrations don't run — no `flyway-core` dep). Decide: keep `db/migration` for documentation, or delete `schema.sql`. Document the mismatch in the README.
- The root-package `GeminiAPIService.java` (with the hardcoded key) should be deleted — `service/GeminiAIService.java` is the real one.

---

# 8. README Requirements

Use this exact structure. **Do not claim incomplete features as done.**

```markdown
# ERP System (WorkSphere)

Full-stack Employee Management / HR ERP built with Spring Boot 3, Thymeleaf, and MySQL.

## Overview
<2-4 sentences. What it does, who uses it (Admin/HR/Employee).>

## Features
### Working
- Role-based login (Admin / HR / Employee) with BCrypt password hashing
- Employee CRUD (add with photo, update, delete, list, search)
- Leave management: apply, approve/reject, AI recommendation, leave balance
- Payroll processing + PDF pay-slip generation
- Task assignment, status workflow, proof-of-completion file upload, Q&A queries
- Real-time WebSocket notifications for task/query updates
- Stripe PaymentIntent flow (test mode)
- Reports/statistics dashboard

### Incomplete / Known Limitations
- Attendance tracking is NOT implemented (admin attendance page renders 500)
- AI (Gemini) integration exists but the committed API key is invalid/expired
- Report download endpoint is a stub; two dashboard stats are hardcoded
- Employee payroll page 500s for employees with no payroll record
- Minimal automated tests (single context-load test)
- Spring Security is configured permitAll; APIs are not auth-protected

## Tech Stack
Spring Boot 3.4.2 · Java 17 · Spring Data JPA (Hibernate) · MySQL 8 ·
Thymeleaf · Bootstrap/jQuery · WebSocket (STOMP/SockJS) · Stripe SDK · iText 5 · Gemini REST API

## Architecture
<Request flow diagram: Client → Controller → Service → Repository → JPA → MySQL>

## Database
<Entities + relationships: employees, users, leave_requests, payrolls, work_tasks,
task_queries, task_completions, addresses. Note ddl-auto=update creates schema.>

## API Overview
| Method | Endpoint | Purpose |
|--------|----------|---------|
| POST | /api/employees | Add employee (multipart) |
| GET  | /api/employees | List employees |
| ...  | ...          | ...      |

## Screenshots
<Add 2-3 screenshots in docs/screenshots/ — REMOVE any that show real people or real data.>

## Setup
### Prerequisites
- JDK 17+
- Maven 3.9+ (wrapper included)
- MySQL 8.x, database `employee_database`

### Environment Variables
| Variable | Description | Example |
|----------|-------------|---------|
| DB_URL | JDBC URL | `jdbc:mysql://localhost:3306/employee_database` |
| DB_USERNAME | DB user | `root` |
| DB_PASSWORD | DB password | `***` |
| GEMINI_API_KEY | Gemini key | `***` |
| STRIPE_SECRET_KEY | Stripe secret | `sk_test_***` |
| STRIPE_PUBLISHABLE_KEY | Stripe publishable | `pk_test_***` |

### Running Locally
1. `mysql` — create `employee_database` (or let Hibernate `ddl-auto=update` create it)
2. set env vars
3. `./mvnw spring-boot:run`
4. open http://localhost:8080
5. default logins: admin / hr (documented, change on first use)

## Known Limitations
<Same list as the "Incomplete" section, stated plainly.>

## Future Improvements
- Add real attendance module
- Implement Flyway migrations properly (add flyway-core)
- Harden security (enable filter chain, role-based API auth, remove TestController)
- Move AI calls off the request thread (queue/async) with retries + timeouts
- Add proper tests (unit + integration)
```

**Rule:** every feature bullet maps to code that exists. Where the audit showed a feature is broken (attendance, AI key, report download, payroll-500, security), say so in "Known Limitations" — never in "Features."

---

# 9. Git Commands

> ⚠️ I am **not** executing these. The push step is commented out on purpose.

```bash
# 1. (Optional but recommended) Do the cleanup FIRST:
#    - delete credentials.json, gemini-credentials.json
#    - replace secrets in application.properties with ${ENV} placeholders
#    - delete or fix TestController.java
#    - remove uploads/*.zip
#    - update .gitignore (uploads/, secrets, .env, logs)

# 2. Initialize the repository (only if not already a repo)
git init
# Creates a hidden .git folder; the project is now a local repo.

# 3. Check the branch name (modern default is main)
git branch -M main
# Renames the current branch to 'main' (GitHub's default).

# 4. Inspect exactly what will be committed — BEFORE adding anything.
git status
# Shows untracked/modified files. Verify no secrets/files you don't want appear.

# 5. Verify no secret files will be tracked (should print nothing / only expected names)
git status --ignored | Select-String -Pattern 'credentials|application.properties|target|uploads'
# (optional sanity check)

# 6. Stage files explicitly — NEVER 'git add .' until you trust .gitignore
git add README.md pom.xml mvnw mvnw.cmd .mvn .gitignore .gitattributes src docs LICENSE
# Adds only the listed paths.

# 7. Double-check what is staged (look for anything secret)
git diff --cached --stat
git diff --cached --name-only

# 8. Commit
git commit -m "Initial commit: ERP System (Spring Boot HR management app)"
# Snapshots the staged files. Secrets are absent if steps 2-6 were followed.

# 9. (Optional) local-only repo review before pushing
git log --oneline

# 10. Add the remote (use YOUR repo URL)
git remote add origin https://github.com/<your-username>/<repo-name>.git
# Links local repo to GitHub.

# 11. Verify remote
git remote -v

# 12. Push — execute only when YOU are ready
# git push -u origin main
# '-u' sets upstream so future 'git push' works; main is pushed to GitHub.
```

**Pre-push safety checklist:**
- Run `git grep -E 'AIza|sk_(live|test)|pk_(live|test)|BEGIN [A-Z ]*PRIVATE KEY' -- ':!docs'` after committing — it should return **no matches**.
- If anything shows up: `git rm --cached <file>`, commit, then push.
- If you already pushed: rotate credentials + rewrite history (§5).

---

# 10. Final Publication Checklist

- [ ] **Secrets removed** — `application.properties` has placeholders; `GeminiAPIService.java` key gone; credential JSONs deleted
- [ ] **Credentials rotated if necessary** — DB password, Gemini key, Stripe keys, GCP service account (any that touched a remote)
- [ ] **.gitignore configured** — added `uploads/`, `.env`, logs, credential JSONs
- [ ] **Build verified** — `mvnw clean` ✅
- [ ] **Tests verified** — `mvnw test` ✅ (1 context-load test — note minimal coverage)
- [ ] **README written** — per §8 structure, honest about limitations
- [ ] **Known limitations documented** — attendance, AI key, report stub, payroll-500, security
- [ ] **Screenshots checked** — no real employee photos / no real data; use placeholders
- [ ] **No unnecessary IDE files** — `.classpath`, `.project`, `.settings/`, `.vscode/` ignored
- [ ] **Repository name decided** — e.g. `erp-system`, `worksphere-erp`, `spring-boot-erp`
- [ ] **Initial commit reviewed** — `git status` + `git diff --cached --name-only` before commit; `git grep` for secrets after

---

# 11. Recommended Repository Positioning

**Honest assessment:** This is **not** a production-ready project. It is a feature-rich **full-stack ERP learning/demonstration project** with a real layered architecture, working CRUD + payroll + tasks + WebSockets + Stripe test-mode + an (invalid-keyed) AI integration — but with serious gaps (no real security, one test, broken attendance, dead/misnamed code, versioned-but-absent migrations, secrets committed).

**Most defensible positioning — E) Full-stack ERP project** (a portfolio/learning project demonstrating breadth), framed honestly:

> **"A full-stack Spring Boot ERP project I built to learn end-to-end web development — a layered REST backend with JPA/MySQL, Thymeleaf UI, WebSocket real-time updates, a Stripe payment flow, and a Gemini AI integration for leave decisions and task assignment. It's a learning project: several areas are explicitly documented as limitations (auth hardening, test coverage, attendance), which I'm using as a roadmap for production-grade improvements."**

Why this framing works:
- **E (Full-stack ERP) is the truthful core** — it genuinely spans UI + API + DB + external integrations.
- Explicitly labeling it a **learning project (C)** neutralizes the obvious "this isn't production-ready" objection before the interviewer/recruiter raises it.
- Do **not** claim A (Production-ready) — that is indefensible and will collapse under a single security question.
- B (Academic) undersells the breadth; D (Backend engineering) ignores the substantial frontend.

**Positioning statement for profiles/resumes:** *"Full-stack ERP demo built with Spring Boot, Spring Data JPA, MySQL, and Thymeleaf, featuring role-based dashboards, payroll with PDF slips, WebSocket real-time task notifications, Stripe test payments, and a Gemini AI leave-decision integration. A deliberate learning project with documented limitations and a public roadmap for hardening."*

---

### Summary for the user

| Priority | Action |
|----------|--------|
| 🔴 Critical | Remove secrets: `application.properties`, `GeminiAPIService.java`, both `credentials.json`, `payroll-slip.html`, `TestController.java`, `uploads/*.zip` |
| 🟠 High | Update `.gitignore` (uploads, env, logs); replace config with `${ENV}` placeholders; add `.env.example` |
| 🟢 Normal | Write honest README (§8), pick `main` branch, commit only explicit paths |
| 🔴 Future | If any secret ever reaches a remote, **rotate it** (DB pw, Gemini key, Stripe keys, GCP key) and rewrite history |
