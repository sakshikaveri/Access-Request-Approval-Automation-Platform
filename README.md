# AccessFlow — Access Request & Approval Automation Platform

![Java 17](https://img.shields.io/badge/Java-17-007396?logo=openjdk&logoColor=white)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.0.1-6DB33F?logo=springboot&logoColor=white)
![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-5.9-3178C6?logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

A full-stack access-governance application that replaces ad-hoc email and meeting approvals for **VPN, database, and tool access** with ordered, SLA-aware, auditable workflows.

> **Live demo:** [accessflow-frontend-foix.onrender.com](https://accessflow-frontend-foix.onrender.com) · **API health:** [accessflow-api-yuo4.onrender.com/actuator/health](https://accessflow-api-yuo4.onrender.com/actuator/health) · **Repository:** [github.com/sakshikaveri/Access-Request-Approval-Automation-Platform](https://github.com/sakshikaveri/Access-Request-Approval-Automation-Platform)

---

## Problem & Solution

**Problem.** Access requests handled through email threads and informal chats are easy to lose, have no consistent routing or approval chain, give no visibility into who is responsible at each step, and leave no reliable audit trail.

**Solution.** AccessFlow models access governance explicitly in the database:

- Requesters submit structured requests with a business justification and track them from a personal dashboard.
- **Workflow rules** map `(resourceType, department)` to an ordered list of approval stages with named approvers, backup approvers, and per-stage SLA hours.
- On submission, the API snapshots those templates into concrete `approval_stages` with deadlines, notifies the first approver, and advances one stage at a time.
- A scheduled job flags overdue active stages, records an escalation event, and notifies the backup approver.
- Every login, submission, decision, escalation, and workflow update is persisted in `audit_logs` and, for requests, in `activity_events`.

The goal is a single source of truth for *who requested what, who approved it, when, and why*.

---

## Key Features

| Area | What is implemented |
|---|---|
| Authentication | Stateless JWT signup/login, BCrypt password hashing, active-user enforcement, token-based API access |
| Role-based access control | `ROLE_USER`, `ROLE_APPROVER`, `ROLE_ADMIN` enforced in Spring Security and, for decisions, against assigned/backup stage approvers |
| Requester experience | Personal dashboard with status counts and recent requests, request submission, searchable/filterable history, detailed stage and activity timeline |
| Workflow engine | Database-driven routing rules with ordered stages, assigned + backup approvers, SLA deadlines, and terminal-state protection |
| SLA escalation | Scheduled scan (`@Scheduled`) of overdue active stages with escalation flag, notification, activity event, and audit entry |
| Admin operations | Cross-org metrics (average decision hours, SLA compliance, distribution, overdue and bottleneck stages), workflow rule/stage editor, full audit log |
| Notifications | Per-user inbox with unread state and links to the related request |
| Persistence | Eight relational tables managed by Flyway with Hibernate schema validation; MySQL locally, PostgreSQL on Render |
| Developer experience | Docker Compose one-command stack, explicit dev-only demo seeding, Maven + Vitest test suites, GitHub Actions CI |

---

## Technology Stack

| Layer | Choice | Why |
|---|---|---|
| Frontend | React 19, TypeScript 5.9, Vite 7 | Typed component tree with fast dev builds and a small static bundle suitable for CDN hosting |
| Routing & UI | React Router 7, Recharts 3, lucide-react, Tailwind CSS 4 | Client-side SPA routing, dashboard charts, consistent iconography, utility styling |
| Backend | Java 17, Spring Boot 4.0.1, Spring Web, Spring Security | A single modular monolith keeps the workflow, auth, and audit logic in one transactional boundary |
| API auth | jjwt 0.12.6 (HMAC-SHA JWT) + BCrypt | Stateless authentication that scales horizontally without server-side sessions |
| Data | Spring Data JPA / Hibernate, Flyway | Schema versioning with `ddl-auto=validate` prevents silent schema drift |
| Databases | MySQL 8.4 (local), PostgreSQL 17 (Render) | Separate V1 migrations for each engine; the `render` profile parses Render's `DATABASE_URL` |
| Scheduling | Spring `@Scheduled` | Built-in periodic SLA escalation with no external queue dependency |
| Runtime | Docker, nginx (frontend), Render Blueprint | Reproducible local stack and a static-site + container web deployment |
| Tests | JUnit 5, Mockito, MockMvc, Vitest, Testing Library | Slice, unit, scheduler, and component tests; H2 in-memory DB for the Maven `test` profile |

---

## Architecture Overview

The frontend is a static React SPA that calls a single Spring Boot REST API. The API owns authentication, workflow execution, notifications, and audit logging; all state is stored in the relational database.

```mermaid
flowchart LR
    Browser["React SPA"] -->|"Bearer JWT over HTTPS"| API["Spring Boot API"]
    API --> Security["Spring Security + JwtAuthFilter"]
    API --> Services["AccessRequestService<br/>EscalationService"]
    Services --> Repos["Spring Data JPA"]
    Repos --> DB[("MySQL 8.4 local<br/>PostgreSQL 17 on Render")]
```

**Design decisions**

- **Modular monolith over microservices.** Approval decisions span requests, stages, notifications, and audit rows; a single `@Transactional` service method keeps those writes atomic without distributed coordination.
- **Templates vs. runtime stages.** `workflow_rules` / `workflow_stages` define reusable routing; `approval_stages` snapshots the approvers and deadlines at submission time so later rule edits do not rewrite in-flight requests.
- **Authorities from the database.** `JwtAuthFilter` validates the JWT signature and expiry, then loads the active user to build `GrantedAuthority` values from the persisted role. Deactivating or changing a user's role takes effect on the next request.
- **Explicit CORS allowlist.** Credentials-enabled CORS accepts origins configured through `APP_CORS_ALLOWED_ORIGINS` rather than a wildcard.

Full diagrams and flow descriptions: [docs/architecture.md](docs/architecture.md).

---

## Approval Workflow

1. **Submit.** `POST /api/requests` creates a `PENDING` request and writes `REQUEST_CREATED` / `SUBMITTED` records.
2. **Resolve routing.** `AccessRequestService` looks for an active `WorkflowRule` matching the resource type and requester's department, falling back to the `GENERAL` rule.
3. **Instantiate stages.** Ordered `WorkflowStage` templates become `ApprovalStage` rows with `deadline = now + slaHours`. The first assigned approver receives an in-app notification.
4. **Decide.** Only the earliest pending stage is active. `POST /api/requests/{id}/approve` or `/reject` requires `ROLE_APPROVER` or `ROLE_ADMIN` **and** that the caller is the assigned or backup approver of that stage.
   - **Reject** → stage `REJECTED`, request `REJECTED`.
   - **Approve with a later stage** → stage `APPROVED`, next approver notified, request stays `PENDING`.
   - **Approve final stage** → stage `APPROVED`, request `APPROVED`.
   - Every decision writes an activity event, a requester notification, and an audit entry.
5. **Escalate.** Every `APP_ESCALATION_DELAY_MS` (default 300000 ms), `EscalationService` marks overdue active stages as `escalated`, logs `SLA_ESCALATED`, and notifies the backup approver. Escalation does not automatically reassign the stage.

```mermaid
sequenceDiagram
    participant R as Requester
    participant API as AccessFlow API
    participant A1 as Stage 1 Approver
    participant A2 as Stage 2 Approver
    R->>API: Submit DATABASE request
    API->>API: Resolve rule + create ordered stages
    API-->>A1: "Approval required" notification
    A1->>API: POST /api/requests/{id}/approve
    API-->>A2: "Approval required" notification
    A2->>API: POST /api/requests/{id}/approve
    API-->>R: "Request approved" notification
```

`GET /api/requests/{id}` returns the current stage, all stages, and the ordered activity timeline used by the Request Detail page.

---

## Authentication & Authorization

`POST /api/auth/login` verifies the email, BCrypt password hash, and `active` flag, then returns `{ token, email, role }`. The frontend stores the token in `localStorage` (`accessflow.token`) and sends `Authorization: Bearer <token>` on every API call. JWTs are signed with `jwt.secret`, carry the email as subject and role as a claim, and expire after `jwt.expiration-ms` (default 1 hour). Sessions are stateless and CSRF is disabled. `POST /api/auth/signup` always creates a `ROLE_USER` account (department `GENERAL`); client-supplied roles are ignored.

| Role | Capabilities |
|---|---|
| `ROLE_USER` | Profile, own dashboard, submit requests, view own request history and details, notifications |
| `ROLE_APPROVER` | Everything above plus pending requests list, approver queue, stage approve/reject for assigned or backup stages |
| `ROLE_ADMIN` | Everything above plus admin dashboard metrics, workflow rule editor, full audit log |

Public endpoints are limited to `POST /api/auth/signup`, `POST /api/auth/login`, `GET /`, `GET /actuator/health`, and `GET /actuator/info`. CORS is configured with `allowCredentials = true` and an explicit origin allowlist from `APP_CORS_ALLOWED_ORIGINS`.

> Security review notes and hardening considerations are in [docs/SECURITY_REVIEW_NOTES.md](docs/SECURITY_REVIEW_NOTES.md).

---

## Database Design

Flyway V1 migrations create **eight tables**; Hibernate runs with `ddl-auto=validate` so the application fails fast if the schema drifts from the migration.

| Table | Purpose |
|---|---|
| `users` | Accounts: name, unique email, BCrypt password, role, department, active flag |
| `access_requests` | Request header: requester, resource type/name, justification, status, decision fields |
| `approval_stages` | Runtime ordered stages per request: approver/backup, status, deadline, escalation and decision fields |
| `workflow_rules` | Unique `(resource_type, department)` routing rule, active flag |
| `workflow_stages` | Ordered stage templates for a rule: approver/backup and `sla_hours` |
| `activity_events` | Ascending per-request timeline (`SUBMITTED`, `ASSIGNED`, `APPROVED`, `REJECTED`, `ESCALATED`) |
| `notifications` | Per-user inbox with read flag and optional `request_id` |
| `audit_logs` | Org-wide action log (`USER_SIGNUP`, `USER_LOGIN`, `REQUEST_CREATED`, `REQUEST_APPROVED`, `REQUEST_REJECTED`, `SLA_ESCALATED`, `WORKFLOW_UPDATED`) |

Migrations: `src/main/resources/db/migration/V1__accessflow_schema.sql` (MySQL) and `src/main/resources/db/migration/postgresql/V1__accessflow_schema.sql` (PostgreSQL). The ER diagram is in [docs/architecture.md](docs/architecture.md#6-database-design).

**Admin dashboard metrics** are computed from live data: `averageDecisionHours` averages request-submission-to-stage-decision time across completed stages, `slaCompliance` is the share of completed stages decided on or before their deadline, `overdue` counts pending stages past deadline, and `bottlenecks` groups pending stages by name.

---

## API Documentation

Complete endpoint reference with request bodies, response shapes, roles, and error statuses: **[docs/API.md](docs/API.md)**.

| Method | Endpoint | Access |
|---|---|---|
| `POST` | `/api/auth/signup`, `/api/auth/login` | Public |
| `GET` | `/api/user/profile` | Authenticated |
| `POST` | `/api/requests` | Authenticated |
| `GET` | `/api/requests/mine` | Authenticated |
| `GET` | `/api/requests/pending` | `ROLE_APPROVER`, `ROLE_ADMIN` |
| `GET` | `/api/requests/{id}`, `/api/requests/queue` | Authenticated (queue filtered to the caller) |
| `POST` | `/api/requests/{id}/approve`, `/api/requests/{id}/reject` | `ROLE_APPROVER`, `ROLE_ADMIN` + assigned/backup approver |
| `GET` | `/api/dashboard` | Authenticated |
| `GET` | `/api/admin/dashboard`, `/api/admin/audit`, `/api/admin/workflows` | `ROLE_ADMIN` |
| `POST` | `/api/admin/workflows` | `ROLE_ADMIN` |
| `GET` | `/api/notifications`, `POST /api/notifications/{id}/read` | Authenticated (owner only for read) |

A starter Postman collection is at `src/postman/Auth Service.postman_collection.json`.

---

## Local Setup

### Option A — Docker Compose (local development)

Requires Docker with Compose v2. No JDK or Node installation needed.

| Service | URL | Notes |
|---|---|---|
| Frontend | http://localhost:5173 | nginx serves the Vite build, proxies `/api/` to the backend |
| Backend | http://localhost:8081 | `SPRING_PROFILES_ACTIVE=dev`, Flyway MySQL V1 |
| MySQL 8.4 | `localhost:3306` | Persistent named volume `mysql_data` |

> **Known limitation on this branch — fresh local database does not start.** The `dev` profile uses Flyway's default location `classpath:db/migration`, which recursively scans `db/migration/postgresql/` as well and fails startup with `Found more than one migration with version 1` (two `V1__accessflow_schema.sql` files: one for MySQL, one for PostgreSQL). As a result, `docker compose up --build` — with or without `APP_DEMO_ENABLED=true` — **does not initialize an empty local MySQL database**. Disabling Flyway (`SPRING_FLYWAY_ENABLED=false`) only allows the backend to start against an **already-migrated** MySQL database; it does not create tables in an empty one, and Hibernate's `ddl-auto=validate` rejects an unmigrated schema. The migration layout must be fixed in the repository before fresh local setup works. The `render` profile explicitly selects `classpath:db/migration/postgresql` and is unaffected.

On a disposable, **already-migrated** local database, `APP_DEMO_ENABLED=true` seeds fictional demo users, rules, and 20 sample requests via `DemoDataSeeder`; demo seeding is off by default. To stop containers while preserving the database, run `docker compose down` (do not add `-v`).

### Option B — Run backend and frontend directly

Requires JDK 17, Maven (via `./mvnw`), Node 22, and a local MySQL 8.4 database.

```bash
# 1. Export local configuration (see .env.example for placeholders)
export DB_URL='jdbc:mysql://localhost:3306/accessflow?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
export DB_USERNAME=accessflow
export DB_PASSWORD='<your-local-db-password>'
export JWT_SECRET='<a-long-random-local-secret-at-least-32-bytes>'

# 2. Start the API on http://localhost:8080
./mvnw spring-boot:run

# 3. In another terminal, start the SPA on http://localhost:5173
cd frontend
npm ci
npm run dev
```

The Vite dev server proxies `/api` to `http://localhost:8080`.

### Demo accounts (local development only)

Fictional accounts are created only when `APP_DEMO_ENABLED=true` with `SPRING_PROFILES_ACTIVE=dev` (or `render`) by `DemoDataSeeder`. The seeder defines the development-only demo password; no password is published here and no demo accounts are enabled in the deployed environment.

| Role | Seeded email |
|---|---|
| Administrator | `admin@accessflow.local` |
| Requester | `requester@accessflow.local` |
| IT Operations approver | `it.approver@accessflow.local` |
| Team Lead approver | `lead.approver@accessflow.local` |
| Database Owner approver | `db.owner@accessflow.local` |
| Application Owner approver | `app.owner@accessflow.local` |
| Backup approver | `backup.approver@accessflow.local` |

### Environment configuration

Copy `.env.example` as a starting point. All secrets must be injected at runtime; none belong in Git.

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (or `MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER`, `MYSQLPASSWORD`) | Local/Compose MySQL JDBC connection |
| `DATABASE_URL`, `DATABASE_SSLMODE` | Render PostgreSQL URI and SSL mode (default `require`), used by the `render` profile |
| `JWT_SECRET` | HMAC signing key (32+ bytes); injected by Render in production |
| `JWT_EXPIRATION_MS` | JWT lifetime in milliseconds (default `3600000`) |
| `PORT` | Backend listen port (default `8080`) |
| `APP_DEMO_ENABLED` | Explicit switch for fictional demo seeding (default `false`) |
| `APP_ESCALATION_DELAY_MS` | Fixed delay between SLA escalation scans (default `300000`) |
| `APP_CORS_ALLOWED_ORIGINS` | Comma-separated exact frontend origins allowed by CORS with credentials |
| `VITE_API_URL` | Backend origin embedded into the frontend at build time (Render static site) |

Deployment details, including Render Blueprint setup and migration notes: [docs/RENDER_DEPLOYMENT.md](docs/RENDER_DEPLOYMENT.md).

---

## Testing

```bash
# Backend (H2 in-memory DB, Flyway disabled)
./mvnw clean test -Dspring.profiles.active=test

# Frontend
cd frontend
npm ci
npm test        # Vitest + Testing Library
npm run lint    # TypeScript type-check
npm run build   # Production bundle
```

Backend test coverage: `AccessManagementApplicationTests`, `AuthControllerTest`, `AccessRequestControllerTest`, `JwtServiceTest`, `JwtAuthFilterTest`, `AccessRequestServiceTest`, and `EscalationServiceTest`. Frontend: `src/pages/Auth.test.tsx`. CI runs all of these on pushes and pull requests to `main` (`.github/workflows/ci.yml`).

---

## Live Demo, Screenshots & Video

| Asset | Location |
|---|---|
| Live frontend | [accessflow-frontend-foix.onrender.com](https://accessflow-frontend-foix.onrender.com) |
| Live API health | [accessflow-api-yuo4.onrender.com/actuator/health](https://accessflow-api-yuo4.onrender.com/actuator/health) |
| Animated GIF | [docs/assets/accessflow-demo.gif](docs/assets/accessflow-demo.gif) |
| Screenshots | [docs/screenshots/README.md](docs/screenshots/README.md) (checklist + capture instructions) |
| Video demo | Recording workflow ready (MP4 not yet bundled): [docs/DEMO-SCRIPT.md](docs/DEMO-SCRIPT.md) · [docs/VIDEO-CHECKLIST.md](docs/VIDEO-CHECKLIST.md) |

![AccessFlow demo GIF](docs/assets/accessflow-demo.gif)

[View the animated GIF (docs/assets/accessflow-demo.gif)](docs/assets/accessflow-demo.gif)

### Screenshots

Captured from the running application using fictional, dev-only demo accounts in a local Docker environment (no credentials or tokens shown). Full capture checklist: [docs/screenshots/README.md](docs/screenshots/README.md).

| Login | Requester dashboard |
|---|---|
| ![Login page](docs/screenshots/01-login.png) | ![Requester dashboard](docs/screenshots/03-requester-dashboard.png) |

| Create request | Request details & timeline |
|---|---|
| ![Create access request](docs/screenshots/04-create-request.png) | ![Request details](docs/screenshots/07-request-details.png) |

| Approver queue | Approval action |
|---|---|
| ![Approver dashboard](docs/screenshots/05-approver-dashboard.png) | ![Approval action](docs/screenshots/06-approval.png) |

| Admin dashboard | Audit history |
|---|---|
| ![Admin dashboard](docs/screenshots/02-admin-dashboard.png) | ![Audit logs](docs/screenshots/08-audit-logs.png) |

---

## Future Improvements

These are **not implemented** today; they are natural next steps for production hardening:

- Refresh-token rotation and HTTP-only, Secure, SameSite cookies instead of storing the access token in `localStorage`.
- Bean Validation on DTOs, centralized pagination/filtering for large request tables, and an admin UI for user activation and role management.
- Outbound email/Slack delivery for notifications in addition to the in-app inbox, with user notification preferences.
- Escalation policies that auto-reassign to the backup approver after a configurable grace period, plus reminder notifications before SLA deadlines.
- Broader automated integration coverage (end-to-end multi-stage approval, CORS, workflow CRUD) and load testing before high-volume use.
- Rate limiting on authentication endpoints and secret-manager integration for JWT signing keys and database credentials.

---

## Documentation Index

- [Architecture](docs/architecture.md) — diagrams for system design, auth, submission, approvals, data model, and deployment
- [REST API Reference](docs/API.md) — every endpoint, role, payload, and error response
- [Screenshot Checklist](docs/screenshots/README.md) — eight views to capture for the portfolio
- [Demo Script](docs/DEMO-SCRIPT.md) and [Video Checklist](docs/VIDEO-CHECKLIST.md) — 2–3 minute walkthrough workflow
- [Render Deployment](docs/RENDER_DEPLOYMENT.md) — Blueprint and database migration procedure
- [Demo Sequence](docs/DEMO.md) — short showcase outline
- [Security Review Notes](docs/SECURITY_REVIEW_NOTES.md) — items for security review before public exposure
