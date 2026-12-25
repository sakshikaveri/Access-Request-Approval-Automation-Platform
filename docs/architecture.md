# AccessFlow Architecture

This document describes the system as implemented in the repository: a React single-page frontend, a Spring Boot REST API, a relational database with Flyway migrations, and scheduled SLA escalation.

## 1. System overview

```mermaid
flowchart TB
    Browser["Web browser<br/>React 19 + TypeScript SPA"]
    subgraph Frontend["Frontend hosting"]
        Static["Render static site / Vite dev server / nginx"]
    end
    subgraph Backend["Spring Boot 4 modular monolith (Java 17)"]
        Security["Spring Security<br/>JwtAuthFilter + SecurityConfig"]
        Controllers["REST controllers<br/>AuthController, AccessRequestController,<br/>PlatformController, UserController"]
        Services["Services<br/>AccessRequestService, EscalationService"]
        Scheduler["@Scheduled SLA escalation"]
        Repositories["Spring Data JPA repositories"]
    end
    DB[("MySQL 8.4 locally<br/>PostgreSQL 17 on Render")]

    Browser -->|"HTTPS / fetch + Authorization: Bearer JWT"| Static
    Static -->|"Vite /api proxy or nginx /api/ proxy (local)<br/>VITE_API_URL (Render)"| Security
    Security --> Controllers
    Controllers --> Services
    Scheduler --> Services
    Services --> Repositories
    Repositories --> DB
    Services -->|"Notifications, AuditLog, ActivityEvent"| Repositories
```

Backend packages under `src/main/java/com/example/access_management/`:

| Package | Responsibility |
|---|---|
| `controller` | REST endpoints, request DTO binding, `GlobalExceptionHandler` |
| `service` | `AccessRequestService` (submission and decisions), `EscalationService` (scheduled SLA escalation) |
| `repository` | Eight Spring Data JPA repositories |
| `entity` | Eight JPA entities mapped to the Flyway-managed tables |
| `dto` | `SignUpRequest`, `LoginRequest`, `AccessRequestCreateDto`, `DecisionDto` |
| `security` | `SecurityConfig`, `JwtService`, `JwtAuthFilter`, `CustomUserDetailsService` |
| `config` | `DemoDataSeeder` (dev-only), `RenderDataSourceConfiguration` (`render` profile) |

There is no separate message broker, cache, or external identity provider. All state lives in the relational database.

## 2. Frontend-to-backend communication

The SPA is built with Vite, React Router 7 (`BrowserRouter`), Recharts, lucide-react, and Tailwind CSS 4. `frontend/src/api.ts` is the single API client used by all pages.

- `VITE_API_URL` sets the API base URL at build time; when unset, requests use relative `/api/...` paths.
- Each request sends `Content-Type: application/json` and, when present, `Authorization: Bearer <token>` from `localStorage['accessflow.token']`.
- On a `401` response, the API client removes `accessflow.token` from `localStorage` and sets `window.location.hash = '/login'`. Because the app uses `BrowserRouter`, setting the hash is not a router path navigation, so a redirect to `/login` is not guaranteed. Other non-2xx responses read `error` or `message` from the JSON body and surface it in the page.
- Local development: the Vite dev server proxies `/api` to `http://localhost:8080`; in Docker Compose, nginx proxies `/api/` to `http://backend:8080` and exposes the app on port `5173`, while the API is published on `8081`.
- Production: the static site rewrites all paths to `/index.html` (SPA routing) and the browser calls the Render API origin configured via `VITE_API_URL`; CORS is configured on the API via `APP_CORS_ALLOWED_ORIGINS`.

```mermaid
sequenceDiagram
    participant U as User
    participant SPA as React SPA
    participant API as Spring Boot API
    participant DB as Database

    U->>SPA: Navigate / login
    SPA->>API: POST /api/auth/login
    API->>DB: Find user by email (case-insensitive)
    DB-->>API: User with BCrypt hash + role
    API->>DB: Save USER_LOGIN audit log
    API-->>SPA: 200 { token, email, role }
    SPA->>SPA: Store token in localStorage
    SPA->>API: GET /api/user/profile (Bearer token)
    API->>DB: Load active user for roles
    API-->>SPA: Profile JSON
    SPA->>API: GET /api/dashboard or /api/admin/dashboard
    API->>DB: Query requests / stages
    API-->>SPA: Metrics JSON
    SPA-->>U: Render charts and tables
```

Role-driven navigation in `frontend/src/App.tsx` shows the Approver queue to `ROLE_APPROVER` and `ROLE_ADMIN`, and adds Admin dashboard, Workflows, and Audit logs to `ROLE_ADMIN`. The admin-only routes redirect non-admin users to `/`.

## 3. Authentication flow

Authentication is stateless (no HTTP session, CSRF disabled). Passwords are stored as BCrypt hashes; JWTs are signed with HMAC-SHA using `jwt.secret` and expire after `jwt.expiration-ms` (default 1 hour). The token carries the email as subject and `role` as a claim, but authorization uses the role loaded from the database.

```mermaid
flowchart TD
    Start["Request with Authorization: Bearer token"] --> Check{"Header present and valid JWT?"}
    Check -->|"No"| Unauth["No authentication set in SecurityContext"]
    Check -->|"Yes"| Load["JwtAuthFilter extracts email<br/>and loads User from database"]
    Load --> Active{"User exists and active?"}
    Active -->|"No"| Unauth
    Active -->|"Yes"| Context["SecurityContext gets authorities<br/>from persisted user.role"]
    Context --> Rules["SecurityConfig authorizeHttpRequests"]
    Unauth --> Rules
    Rules --> Public{"Public route?<br/>signup, login, /, actuator"}
    Public -->|"Yes"| Allow["Permit"]
    Public -->|"No"| Role{"Role matcher satisfied?"}
    Role -->|"Yes"| Controller["Dispatch to controller"]
    Role -->|"No"| Denied["401 / 403"]
```

`POST /api/auth/signup` always creates `ROLE_USER` with `active = true` and `department = "GENERAL"`; any `role` supplied by the client is ignored. `CustomUserDetailsService` is registered as a `UserDetailsService` bean, while `JwtAuthFilter` builds the authentication for bearer requests.

CORS is defined by `SecurityConfig.corsConfigurationSource`: origins come from `app.cors.allowed-origins` (environment variable `APP_CORS_ALLOWED_ORIGINS`, with defaults for local development and the deployed frontend), with `allowCredentials = true`, allowed headers `*`, and methods `GET, POST, PUT, PATCH, DELETE, OPTIONS`.

## 4. Request submission flow

`AccessRequestService.submit` runs inside a single transaction. Routing uses `WorkflowRule` + ordered `WorkflowStage` templates: it first looks for an active rule matching the request's `resourceType` and the requester's `department`, then falls back to `GENERAL`.

```mermaid
sequenceDiagram
    participant R as Requester
    participant C as AccessRequestController
    participant S as AccessRequestService
    participant DB as Database
    participant A as Stage 1 Approver

    R->>C: POST /api/requests
    C->>S: submit(email, resourceType, resourceName, justification)
    S->>DB: Save AccessRequest (PENDING)
    S->>DB: Save REQUEST_CREATED audit + SUBMITTED activity
    S->>DB: Resolve WorkflowRule by (resourceType, department), fallback GENERAL
    S->>DB: Create ordered ApprovalStage rows<br/>deadline = now + template.slaHours
    S->>DB: Save ASSIGNED activity events
    S->>DB: Save "Approval required" notification for stage 1 approver
    S-->>C: AccessRequest
    C-->>R: 201 Created
    A->>DB: Sees item via GET /api/requests/queue
```

All generated stages start as `PENDING`; only the lowest `stageOrder` pending stage is active for decisions, queue display, and escalation.

## 5. Approval workflow

`AccessRequestService.approve` and `reject` both call `decide`, which requires a `PENDING` request, finds the earliest pending `ApprovalStage`, and verifies that the authenticated user is that stage's `assignedApprover` or `backupApprover`. Otherwise it throws `AccessDeniedException` (403) or `IllegalStateException` (409).

```mermaid
flowchart TD
    Submit["Request PENDING<br/>ordered stages created"] --> Decision{"Assigned or backup approver<br/>decides current stage"}
    Decision -->|"Reject"| Rejected["Stage REJECTED<br/>Request REJECTED"]
    Decision -->|"Approve, another stage exists"| Next["Stage APPROVED<br/>Next approver notified<br/>Request remains PENDING"]
    Next --> Decision
    Decision -->|"Approve, final stage"| Approved["Stage APPROVED<br/>Request APPROVED"]
    Rejected --> Notify["Requester notification<br/>audit + activity event"]
    Approved --> Notify
```

Every decision also sets `decidedAt`, `decidedBy`, and `decisionNote` on the request, writes an activity event, notifies the requester, and writes `REQUEST_APPROVED` or `REQUEST_REJECTED` to `audit_logs`. `GET /api/requests/{id}` exposes the full ordered stage list and ascending activity timeline.

### SLA escalation

`EscalationService.escalateOverdueStages` is annotated with `@Scheduled(fixedDelayString = "${app.escalation.delay-ms:300000}")` (5 minutes by default). For each stage that is `PENDING`, past its `deadline`, not already escalated, has a `backupApprover`, and is the earliest pending stage of its request, it sets `escalated = true` and `escalatedAt`, writes an `ESCALATED` activity event (`actor = SYSTEM`) and `SLA_ESCALATED` audit log, and creates a notification for the backup approver. Escalation notifies the backup; it does not reassign the stage's `assignedApprover`.

## 6. Database design

Flyway manages the schema (`spring.flyway.enabled = true`, `baseline-on-migrate = true`, `baseline-version = 1`), and Hibernate uses `ddl-auto = validate` so startup fails on schema drift instead of altering tables. Two V1 migrations exist: MySQL (`src/main/resources/db/migration/V1__accessflow_schema.sql`) and PostgreSQL (`src/main/resources/db/migration/postgresql/V1__accessflow_schema.sql`, selected by the `render` profile via `application-render.properties`).

```mermaid
erDiagram
    USERS ||--o{ ACCESS_REQUESTS : "requester / decidedBy"
    USERS ||--o{ APPROVAL_STAGES : "assigned / backup / decidedBy"
    USERS ||--o{ WORKFLOW_STAGES : "approver / backup"
    USERS ||--o{ NOTIFICATIONS : recipient
    WORKFLOW_RULES ||--o{ WORKFLOW_STAGES : "stage templates"
    ACCESS_REQUESTS ||--o{ APPROVAL_STAGES : "runtime stages"
    ACCESS_REQUESTS ||--o{ ACTIVITY_EVENTS : timeline
    ACCESS_REQUESTS ||--o{ NOTIFICATIONS : "requestId (not FK)"

    USERS {
        INT id PK
        VARCHAR name
        VARCHAR role
        VARCHAR email UK
        VARCHAR password
        BOOLEAN active
        VARCHAR department
    }
    WORKFLOW_RULES {
        BIGINT id PK
        VARCHAR resource_type
        VARCHAR department
        BOOLEAN active
        TIMESTAMP updated_at
    }
    WORKFLOW_STAGES {
        BIGINT id PK
        BIGINT rule_id FK
        INT stage_order
        VARCHAR name
        INT approver_id FK
        INT backup_approver_id FK
        INT sla_hours
    }
    ACCESS_REQUESTS {
        BIGINT id PK
        INT requester_id FK
        VARCHAR resource_type
        VARCHAR resource_name
        VARCHAR justification
        VARCHAR status
        TIMESTAMP requested_at
        TIMESTAMP decided_at
        INT decided_by_id FK
        VARCHAR decision_note
    }
    APPROVAL_STAGES {
        BIGINT id PK
        BIGINT request_id FK
        INT stage_order
        VARCHAR name
        INT assigned_approver_id FK
        INT backup_approver_id FK
        VARCHAR status
        TIMESTAMP deadline
        TIMESTAMP decided_at
        TIMESTAMP escalated_at
        INT decided_by_id FK
        VARCHAR decision_note
        BOOLEAN escalated
    }
    ACTIVITY_EVENTS {
        BIGINT id PK
        BIGINT request_id FK
        VARCHAR type
        VARCHAR actor_email
        INT stage_order
        VARCHAR stage_name
        VARCHAR remarks
        TIMESTAMP timestamp
    }
    AUDIT_LOGS {
        BIGINT id PK
        VARCHAR action
        VARCHAR performed_by_email
        BIGINT target_request_id
        TIMESTAMP timestamp
        VARCHAR details
    }
    NOTIFICATIONS {
        BIGINT id PK
        INT recipient_id FK
        VARCHAR title
        VARCHAR message
        BOOLEAN read_flag
        BIGINT request_id
        TIMESTAMP created_at
    }
```

`audit_logs` has no foreign key to `access_requests`, and `notifications.request_id` and `activity_events.actor_email` are plain columns rather than foreign keys. `users`, `access_requests`, `approval_stages`, `workflow_rules`, `workflow_stages`, `activity_events`, `notifications`, and `audit_logs` are the eight tables. Indexes on foreign keys are defined in both migrations.

Demo data (`DemoDataSeeder`) is gated on `@Profile({"dev", "render"})` plus `app.demo.enabled = true`; it creates fictional users, three single-stage rules plus a second `DATABASE` stage, and 20 sample requests with activity, audit, and notification rows. Production sets `APP_DEMO_ENABLED=false`.

## 7. Deployment architecture

```mermaid
flowchart LR
    subgraph Local["Local development (docker-compose.yml)"]
        Vite["Vite dev server :5173<br/>or nginx container :5173"]
        LocalAPI["Spring Boot :8081<br/>SPRING_PROFILES_ACTIVE=dev"]
        MySQL["MySQL 8.4<br/>volume mysql_data"]
        Vite -->|"/api proxy"| LocalAPI
        LocalAPI -->|"V1 MySQL migration"| MySQL
    end
    subgraph Render["Render Blueprint (render.yaml)"]
        Site["Static site<br/>accessflow-frontend-foix.onrender.com<br/>npm ci && npm run build -> dist"]
        API["Docker web service<br/>accessflow-api-yuo4.onrender.com<br/>SPRING_PROFILES_ACTIVE=render"]
        PG[("Render PostgreSQL 17<br/>accessflow-postgres")]
        Site -->|"VITE_API_URL + CORS"| API
        API -->|"V1 PostgreSQL migration"| PG
    end
```

- Local (subject to the Flyway limitation below): `docker-compose.yml` defines MySQL 8.4 (health-checked), the backend on `8081`, and the frontend/nginx on `5173`, and `./mvnw spring-boot:run` can run a standalone backend against a local MySQL instance. With a **fresh** local MySQL volume, the `dev` profile fails startup with `Found more than one migration with version 1` because Flyway's default `classpath:db/migration` location recursively includes both the MySQL and PostgreSQL `V1` migrations. `SPRING_FLYWAY_ENABLED=false` only works against an already-migrated database; it does not initialize an empty one. See [README.md](../README.md#option-a--docker-compose-local-development) for details.
- Render: `render.yaml` defines a Docker web service built from the root `Dockerfile` (Maven/JDK 17 build stage, JRE 17 Alpine runtime), a static frontend built from `frontend/`, and a private PostgreSQL 17 database. `RenderDataSourceConfiguration` (active only in the `render` profile) converts Render's `DATABASE_URL` into a JDBC URL with `sslmode` (default `require`) and a five-connection Hikari pool without logging credentials. `JWT_SECRET` is generated by Render and `APP_CORS_ALLOWED_ORIGINS` / `VITE_API_URL` are non-synced dashboard values.
- CI (`.github/workflows/ci.yml`) runs Maven tests with the `test` profile (H2, Flyway disabled) and frontend `npm test`, TypeScript lint/build on pushes and pull requests to `main`.

See [API.md](API.md) for endpoint details, [RENDER_DEPLOYMENT.md](RENDER_DEPLOYMENT.md) for deployment steps, and [README.md](../README.md) for setup instructions.
