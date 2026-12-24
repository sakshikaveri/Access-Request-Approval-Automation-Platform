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
```mermaid
flowchart LR
  Browser[React SPA] -->|JWT| API[Spring Boot API]
  API --> Security[Spring Security]
  API --> Workflow[Workflow Engine]
  API --> JPA[Spring Data JPA]
  Workflow --> SLA[SLA Scheduler]
  JPA --> DB[(MySQL)]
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
Open `http://localhost:5173`. Compose enables demo data explicitly only in its dev profile.

Stop and remove local containers and volumes:
```bash
docker compose down -v
```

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
| `DB_URL` | JDBC MySQL URL |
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

## Deployment
Use a managed MySQL instance and set environment variables. Deploy the backend as a Render web service with the root Dockerfile. Deploy `frontend/` to Vercel or a static host; set `VITE_API_URL` to the backend origin. Production must use `SPRING_PROFILES_ACTIVE=prod`, `APP_DEMO_ENABLED=false`, HTTPS CORS and a strong JWT secret.

See `.env.example` for placeholders.
