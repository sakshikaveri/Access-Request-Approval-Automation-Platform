# AccessFlow REST API

Base URL (local Docker Compose): `http://localhost:8081`
Base URL (deployed backend): `https://accessflow-api-yuo4.onrender.com`

All request and response bodies are JSON unless noted otherwise. Protected endpoints expect `Authorization: Bearer <JWT>`, obtained from `POST /api/auth/login`. The token subject is the user's email; `JwtAuthFilter` validates the signature and expiry, looks up the user in the database, and builds the security authorities from the persisted `role` (so role changes take effect without waiting for token expiry). Inactive or deleted users are not authenticated.

## Authentication and authorization summary

| Role | Access |
|---|---|
| Public | `POST /api/auth/signup`, `POST /api/auth/login`, `GET /`, `GET /actuator/health`, `GET /actuator/info` |
| `ROLE_USER`, `ROLE_APPROVER`, `ROLE_ADMIN` | `/api/user/**`, `/api/requests/**`, and all other authenticated routes (`/api/dashboard`, `/api/requests/{id}`, `/api/requests/queue`, `/api/notifications/**`) |
| `ROLE_APPROVER`, `ROLE_ADMIN` | `GET /api/requests/pending`, `POST /api/requests/{id}/approve`, `POST /api/requests/{id}/reject` |
| `ROLE_ADMIN` | `/api/admin/**` (dashboard, audit, workflow rules) |

Service-level checks add to role checks: a decision can only be made by the assigned or backup approver of the current pending stage, a request can only be decided while `PENDING`, and a notification can only be marked read by its recipient.

## Standard error responses

`GlobalExceptionHandler` (`@RestControllerAdvice`) maps exceptions to:

| Status | Body | Cause |
|---|---|---|
| `400 Bad Request` | `{"error": "..."}` | `IllegalArgumentException` handled by `GlobalExceptionHandler` (for example, an invalid `resourceType` passed to `POST /api/admin/workflows`) |
| `400 Bad Request` | Spring's default error response (not `{"error": "..."}`) | Request-body deserialization failures before reaching the controller, such as an unknown `resourceType` enum value in `POST /api/requests` |
| `401 Unauthorized` | plain text `"Invalid email or password"` | Invalid login credentials or inactive account |
| `403 Forbidden` | `{"error": "..."}` | `AccessDeniedException` (insufficient role, wrong approver, or not your notification) |
| `404 Not Found` | `{"error": "..."}` | `NoSuchElementException` (unknown user or request id) |
| `409 Conflict` | `{"error": "..."}` | `IllegalStateException` (request already decided or no pending approval stage) |

Missing/invalid JWTs on protected endpoints result in Spring Security's `401` / `403` responses. Validation of `@RequestBody` fields relies on persistence constraints and enum parsing rather than Bean Validation annotations; missing required columns can produce a `500` from the database layer.

---

## Authentication

### `POST /api/auth/signup`

Creates a new account. Public endpoint. The `role` field in the request body is ignored: new accounts always receive `ROLE_USER`, `active = true`, and department `GENERAL`. Writes a `USER_SIGNUP` audit log entry.

**Request body** (`SignUpRequest`)

| Field | Type | Notes |
|---|---|---|
| `name` | string | Required (stored in `users.name`) |
| `email` | string | Required, unique (case-insensitive lookup) |
| `password` | string | Required, BCrypt-hashed before storage |
| `role` | string | Present in the DTO but ignored by the controller |

```json
{
  "name": "Jamie Rivera",
  "email": "jamie@example.com",
  "password": "a-strong-password"
}
```

**Response** `200 OK` — plain text `"User registered successfully"`.

**Errors**: `400` plain text `"Email already exists"` for a duplicate email.

### `POST /api/auth/login`

Authenticates an active user and issues a JWT containing the email as subject and `role` as a claim, signed with HMAC-SHA using `jwt.secret` and valid for `jwt.expiration-ms` (default `3600000` ms / 1 hour). Writes a `USER_LOGIN` audit log entry.

**Request body** (`LoginRequest`)

| Field | Type |
|---|---|
| `email` | string |
| `password` | string |

```json
{
  "email": "requester@accessflow.local",
  "password": "<your-password>"
}
```

**Response** `200 OK`

```json
{
  "token": "<JWT>",
  "email": "requester@accessflow.local",
  "role": "ROLE_USER"
}
```

**Errors**: `401 Unauthorized` with plain text `"Invalid email or password"` when the email is unknown, the password does not match the BCrypt hash, or the account is inactive.

---

## User profile

### `GET /api/user/profile`

**Auth**: required (`ROLE_USER`, `ROLE_APPROVER`, `ROLE_ADMIN`).

**Response** `200 OK`

```json
{
  "id": 2,
  "name": "Jamie Rivera",
  "email": "requester@accessflow.local",
  "role": "ROLE_USER",
  "department": "Engineering",
  "active": true
}
```

**Errors**: `401`, `403`, `404` if no user exists for the token subject.

---

## Access requests

### `POST /api/requests`

Submits a new access request. Creates the `PENDING` request, writes `REQUEST_CREATED` (audit) and `SUBMITTED` (activity) records, resolves the matching workflow rule, instantiates ordered `approval_stages` with SLA deadlines, writes `ASSIGNED` activity events, and notifies the stage 1 approver.

**Auth**: required (`ROLE_USER`, `ROLE_APPROVER`, `ROLE_ADMIN`).

**Request body** (`AccessRequestCreateDto`)

| Field | Type | Notes |
|---|---|---|
| `resourceType` | enum | `VPN`, `DATABASE`, or `TOOL` |
| `resourceName` | string | e.g. `"Production Reporting DB"` |
| `justification` | string | Up to 1000 characters |

```json
{
  "resourceType": "DATABASE",
  "resourceName": "Production Reporting DB",
  "justification": "Quarterly reporting for the finance team"
}
```

**Response** `201 Created` — `AccessRequest` entity:

```json
{
  "id": 21,
  "requester": { "id": 2, "name": "Jamie Rivera", "email": "requester@accessflow.local", "role": "ROLE_USER", "department": "Engineering", "active": true },
  "resourceType": "DATABASE",
  "resourceName": "Production Reporting DB",
  "justification": "Quarterly reporting for the finance team",
  "status": "PENDING",
  "requestedAt": "2026-12-25T12:00:00",
  "decidedAt": null,
  "decidedBy": null,
  "decisionNote": null
}
```

**Errors**: `400` (unknown `resourceType`), `401`, `403`, `404` (requester not found).

### `GET /api/requests/mine`

Lists the authenticated user's requests.

**Auth**: required (`ROLE_USER`, `ROLE_APPROVER`, `ROLE_ADMIN`).

**Response** `200 OK` — array of summaries: `id`, `resourceType`, `resourceName`, `justification`, `status`, `requestedAt`, `decidedAt`.

### `GET /api/requests/pending`

Lists all requests with status `PENDING`.

**Auth**: required (`ROLE_APPROVER`, `ROLE_ADMIN`); `ROLE_USER` receives `403`.

**Response** `200 OK` — array with the same summary fields as `/api/requests/mine`.

### `GET /api/requests/{id}`

Returns full request details, ordered approval stages, and an ascending activity timeline.

**Auth**: required (any authenticated role; `/api/requests/**` rule). There is no requester-ownership filter in this endpoint.

**Path parameter**: `id` — request ID (`Long`).

**Response** `200 OK`

```json
{
  "id": 21,
  "resourceType": "DATABASE",
  "resourceName": "Production Reporting DB",
  "justification": "Quarterly reporting for the finance team",
  "status": "PENDING",
  "requestedAt": "2026-12-25T12:00:00",
  "decidedAt": null,
  "requester": { "name": "Jamie Rivera", "email": "requester@accessflow.local" },
  "currentStage": {
    "name": "Team Lead",
    "order": 1,
    "assignedApprover": "Marcus Lee",
    "backupApprover": "Taylor Kim",
    "deadline": "2026-12-26T12:00:00",
    "escalated": false
  },
  "stages": [
    {
      "id": 41,
      "name": "Team Lead",
      "order": 1,
      "status": "PENDING",
      "assignedApprover": "Marcus Lee",
      "backupApprover": "Taylor Kim",
      "deadline": "2026-12-26T12:00:00",
      "decidedAt": "",
      "escalated": false
    }
  ],
  "timeline": [
    {
      "type": "SUBMITTED",
      "actor": "requester@accessflow.local",
      "timestamp": "2026-12-25T12:00:00",
      "stage": "",
      "remarks": "Requested DATABASE access"
    }
  ]
}
```

`currentStage` is `null` once all stages are decided. Empty `backupApprover`, `decidedAt`, `stage`, and `remarks` values are serialized as `""`.

**Errors**: `404` when the request id does not exist.

### `GET /api/requests/queue`

Returns the active approval items for the authenticated user: only `PENDING` stages whose assigned or backup approver is the current user and whose `stageOrder` is the earliest pending stage for that request.

**Auth**: required (any authenticated role; the result is filtered by the token's user).

**Response** `200 OK` — array of objects with `id`, `resourceType`, `resourceName`, `justification`, `status`, `requestedAt`, `requester` (name string), `stage`, `deadline`, `escalated`.

### `POST /api/requests/{id}/approve` and `POST /api/requests/{id}/reject`

Decides the currently active approval stage. If the stage is not the final one, approving advances the request to the next stage (status remains `PENDING` and the next assigned approver is notified); rejecting, or approving the final stage, sets the request status to `REJECTED` or `APPROVED`. Writes an activity event, a requester notification, and a `REQUEST_APPROVED` / `REQUEST_REJECTED` audit log entry.

**Auth**: required (`ROLE_APPROVER`, `ROLE_ADMIN`) **and** the user must be the assigned or backup approver of the earliest `PENDING` stage.

**Path parameter**: `id` — request ID (`Long`).

**Request body** (`DecisionDto`, optional):

| Field | Type | Notes |
|---|---|---|
| `note` | string | Optional decision remarks, up to 1000 characters |

```json
{ "note": "Approved for demonstration" }
```

**Response** `200 OK` — updated `AccessRequest` entity (same shape as `POST /api/requests`). On final approval, `status` is `APPROVED`; on an intermediate approval, `status` remains `PENDING` while `decidedAt`, `decidedBy`, and `decisionNote` reflect the intermediate decision.

**Errors**: `401`, `403` (role or not the assigned/backup approver), `404` (request or approver missing), `409` (request already decided or no pending stage).

---

## Dashboards and reporting

### `GET /api/dashboard`

Personal dashboard for the authenticated user, based on requests where they are the requester.

**Auth**: required (any authenticated role).

**Response** `200 OK`

```json
{
  "total": 20,
  "pending": 3,
  "approved": 16,
  "rejected": 1,
  "recent": [
    { "id": 20, "resourceType": "VPN", "resourceName": "Corporate VPN", "status": "PENDING", "requestedAt": "2026-12-25T10:00:00" }
  ]
}
```

`recent` contains the 5 newest requests.

### `GET /api/admin/dashboard`

Operational metrics across all requests and approval stages:

- `averageDecisionHours`: mean of `Duration.between(request.requestedAt, stage.decidedAt)` in hours over completed stages with `decidedAt`, rounded to one decimal (`0.0` when none).
- `slaCompliance`: percentage of completed stages decided at or before `deadline` (`100.0` when no completed stages).
- `overdue`: count of `PENDING` stages whose `deadline` is in the past.
- `bottlenecks`: count of `PENDING` stages grouped by stage name.

**Auth**: required (`ROLE_ADMIN`).

**Response** `200 OK`

```json
{
  "total": 20,
  "pending": 3,
  "approved": 16,
  "rejected": 1,
  "averageDecisionHours": 9.4,
  "slaCompliance": 92.3,
  "distribution": [
    { "name": "DATABASE", "value": 7 },
    { "name": "TOOL", "value": 7 },
    { "name": "VPN", "value": 6 }
  ],
  "overdue": 1,
  "bottlenecks": [
    { "name": "IT Operations", "value": 2 }
  ]
}
```

---

## Notifications

### `GET /api/notifications`

Lists notifications for the authenticated user, newest first.

**Auth**: required (any authenticated role).

**Response** `200 OK` — array of `{ id, title, message, read, requestId, createdAt }`. `requestId` is `0` when no request is associated.

### `POST /api/notifications/{id}/read`

Marks one of the user's notifications as read.

**Auth**: required (any authenticated role) and the recipient must match the authenticated user.

**Path parameter**: `id` — notification ID.

**Response** `200 OK` — `{"read": true}`.

**Errors**: `403` if the notification belongs to someone else, `404` if the id does not exist.

---

## Admin audit and workflow configuration

### `GET /api/admin/audit`

Returns all audit log rows in descending timestamp order.

**Auth**: required (`ROLE_ADMIN`).

**Response** `200 OK` — array of `{ id, action, actor, requestId, timestamp, details }`, where `actor` is `performedByEmail` and `requestId` is `0` when null. Actions written by the application include `USER_SIGNUP`, `USER_LOGIN`, `REQUEST_CREATED`, `REQUEST_APPROVED`, `REQUEST_REJECTED`, `SLA_ESCALATED`, and `WORKFLOW_UPDATED`.

### `GET /api/admin/workflows`

Lists workflow rules and their ordered stage templates.

**Auth**: required (`ROLE_ADMIN`).

**Response** `200 OK`

```json
[
  {
    "id": 1,
    "resourceType": "VPN",
    "department": "GENERAL",
    "active": true,
    "stages": [
      {
        "id": 1,
        "order": 1,
        "name": "IT Operations",
        "approver": "it.approver@accessflow.local",
        "backupApprover": "backup.approver@accessflow.local",
        "slaHours": 8
      }
    ]
  }
]
```

### `POST /api/admin/workflows`

Creates or updates the workflow rule for a `(resourceType, department)` pair and, when `stages` is supplied, replaces its ordered stage templates. Writes a `WORKFLOW_UPDATED` audit log entry with actor `"ADMIN"`.

**Auth**: required (`ROLE_ADMIN`).

**Request body** (plain `Map<String, Object>`; no DTO validation):

| Field | Type | Notes |
|---|---|---|
| `resourceType` | string | `VPN`, `DATABASE`, or `TOOL` (case-insensitive) |
| `department` | string | Optional, defaults to `"GENERAL"` |
| `stages` | array | Optional; if omitted, existing stages are left untouched |

Each item in `stages`:

| Field | Type | Notes |
|---|---|---|
| `name` | string | Optional, defaults to `"Approval"` |
| `approver` | string | Email of an existing `User` (required when `stages` is provided) |
| `backupApprover` | string | Optional email of an existing `User` |
| `slaHours` | number | Optional, defaults to `24` |

```json
{
  "resourceType": "DATABASE",
  "department": "GENERAL",
  "stages": [
    { "name": "Team Lead", "approver": "lead.approver@accessflow.local", "backupApprover": "backup.approver@accessflow.local", "slaHours": 24 },
    { "name": "Database Owner", "approver": "db.owner@accessflow.local", "backupApprover": "backup.approver@accessflow.local", "slaHours": 24 }
  ]
}
```

**Response** `200 OK` — `{"id": <workflowRuleId>}`.

**Errors**: `400` on invalid `resourceType` or non-integer `slaHours`, `404` if an approver email is not found, `401`, `403`.

---

## Other endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/` | Public | Plain text health banner: `"Access Management API is running!"` |
| `GET` | `/actuator/health` | Public | Spring Boot Actuator liveness/readiness JSON (`{"status":"UP"}`) |
| `GET` | `/actuator/info` | Public | Spring Boot Actuator info |

A Postman collection covering signup and login is available at `src/postman/Auth Service.postman_collection.json`.
