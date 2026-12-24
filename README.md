# AccessFlow

AccessFlow is an enterprise access-management and approval platform for VPN, database, and tool permissions. It replaces email/meeting-based approvals with routed, SLA-aware, auditable workflows.

## Features
- JWT authentication, role restrictions, profile and persistent notifications
- User dashboard, request submission, history, search and detail timeline
- Database-driven routing rules and ordered approval stages
- Approver/backup authorization, concurrent terminal-state protection and SLA escalation
- Admin analytics, workflow management and audit logs
- Explicit development-only demo seeding

## Architecture
The frontend is a React 19 + TypeScript SPA built with Vite. The API is a Java 17 / Spring Boot 4 modular monolith using Spring Data JPA and Flyway. Docker Compose runs MySQL 8.4 locally; Render uses PostgreSQL with a database-specific Flyway migration.

```mermaid
flowchart LR
  Browser[React SPA] -->|JWT| API[Spring Boot API]
  API --> Security[Spring Security]
  API --> Workflow[Workflow Engine]
  API --> JPA[Spring Data JPA]
  Workflow --> SLA[SLA Scheduler]
  JPA --> DB[(MySQL locally / PostgreSQL on Render)]
```

```mermaid
sequenceDiagram
  participant R as Requester
  participant API as AccessFlow
  participant A1 as Stage Approver
  participant A2 as Final Approver
  R->>API: Submit database request
  API->>API: Resolve rule and create stages
  A1->>API: Approve stage 1
  API->>A2: Assign stage 2
  A2->>API: Approve final stage
  API-->>R: Approved notification
```

## Repository structure
- `src/main/java/...` - Spring Boot modular monolith
- `src/main/resources/db/migration` - baseline Flyway migration
- `frontend/src` - React + TypeScript UI
- `docs/DEMO.md` - showcase sequence
- `docker-compose.yml` - local full-stack environment

## Local setup

### Backend
```bash
export JAVA_HOME=/path/to/jdk17
export PATH=$JAVA_HOME/bin:$PATH
./mvnw spring-boot:run
```

The default backend on `http://localhost:8080`. Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`.

### Frontend
```bash
cd frontend
npm install
npm run dev
```

Frontend: `http://localhost:5173`. API calls proxy to port 8080.

### Docker Compose
```bash
docker compose up --build
```
Open `http://localhost:5173`; the API is also published at `http://localhost:8081`. Demo seeding is off by default. Set `APP_DEMO_ENABLED=true` only when using a disposable development database.

### Database and migrations
MySQL data is stored in the Compose named volume `mysql_data`. A new empty database is initialized by Flyway migration `V1__accessflow_schema.sql`. Flyway records the migration in `flyway_schema_history`; later starts do not rerun it. Hibernate uses `ddl-auto=validate` and will fail startup on schema drift instead of silently changing tables.

For a pre-existing, populated schema without Flyway history, `baseline-on-migrate=true` with baseline version `1` records a baseline and does not execute V1. Before enabling the application against that database, verify all eight tables and their columns, indexes, and foreign keys match V1. Baseline does not repair or reconcile a mismatched schema. Take and verify a backup before the first startup that may baseline the database:

```bash
set -eu
backup="accessflow-$(date +%Y%m%d-%H%M%S).sql"
mysqldump --single-transaction --routines --triggers \
  -h "${MYSQLHOST:-localhost}" -P "${MYSQLPORT:-3306}" \
  -u "${DB_USERNAME:-accessflow}" -p accessflow > "$backup"
test -s "$backup"
```

The `-p` option prompts for the database password. Keep the backup outside the repository and verify it using your normal restore-validation procedure before proceeding. Never point Compose at a production-like database until its target, schema, and backup have been confirmed.

Stop and remove the Compose containers while retaining database records:
```bash
docker compose down
```
Do not add `-v` or manually remove `mysql_data` when the database must be preserved.

## Demo accounts
Development-only, fictional accounts. Password: `Demo123!`

| Role | Email |
|---|---|
| Administrator | `admin@accessflow.local` |
| Requester | `requester@accessflow.local` |
| IT approver | `it.approver@accessflow.local` |
| Team Lead | `lead.approver@accessflow.local` |
| Database Owner | `db.owner@accessflow.local` |
| Backup approver | `backup.approver@accessflow.local` |

Demo seeding requires `SPRING_PROFILES_ACTIVE=dev` and `APP_DEMO_ENABLED=true`. Never enable these settings in production.

## Environment variables
| Variable | Purpose |
|---|---|
| `DB_URL` | JDBC MySQL URL for Docker Compose/local use |
| `DATABASE_URL` | Render PostgreSQL connection string (provided by the Render Blueprint) |
| `DB_USERNAME` / `DB_PASSWORD` | Database credentials |
| `JWT_SECRET` | Long random JWT signing secret |
| `JWT_EXPIRATION_MS` | Token lifetime |
| `APP_DEMO_ENABLED` | Explicit demo seeding switch |
| `APP_ESCALATION_DELAY_MS` | Scheduler interval |
| `APP_CORS_ALLOWED_ORIGINS` | Allowed frontend origins |
| `PORT` | Backend port |

## API
- `POST /api/auth/signup`, `POST /api/auth/login`
- `GET /api/user/profile`
- `POST /api/requests`, `GET /api/requests/mine`
- `GET /api/requests/{id}`, `GET /api/requests/queue`
- `POST /api/requests/{id}/approve`, `POST /api/requests/{id}/reject`
- `GET /api/dashboard`, `GET /api/admin/dashboard`
- `GET/POST /api/admin/workflows`
- `GET /api/admin/audit`
- `GET /api/notifications`, `POST /api/notifications/{id}/read`

All protected endpoints require `Authorization: Bearer <JWT>`. Existing Postman collection: `src/postman/Auth Service.postman_collection.json`.

Screenshot capture instructions: `docs/SCREENSHOTS.md`.

## Metrics
- Average decision turnaround uses time from request submission to completed stage decision, averaged across completed stages.
- SLA compliance is the percentage of completed stages decided at or before their persisted deadline.
- Overdue count counts pending stages whose deadline is before the current time.
- Bottlenecks group pending stages by stage name.

## Testing
```bash
./mvnw clean test -Dspring.profiles.active=test
cd frontend
npm test
npm run lint
npm run build
```

The H2 test profile disables Flyway; validate the MySQL migration against MySQL 8.4 and the Render migration against PostgreSQL before release. The security-related test suite requires a separate authorized review and was not part of this execution.

## Deployment
Render deployment configuration and exact dashboard steps are in [docs/RENDER_DEPLOYMENT.md](docs/RENDER_DEPLOYMENT.md). The root `render.yaml` defines the backend, static frontend, PostgreSQL database, and non-secret environment wiring.

Production deployment is not verified by the local Compose setup. Review [security review notes](docs/SECURITY_REVIEW_NOTES.md) before exposing any service publicly.

See `.env.example` for placeholders.
