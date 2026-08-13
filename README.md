# Access Request Approval Automation Platform

A backend Spring Boot service that automates access request approvals (VPN, database, and tool access), replacing manual email-based workflows with a secure, JWT-authenticated, auditable API.

> This project does not include a frontend. Interact with the APIs using Postman, curl, or the included Postman collection (`src/postman/`).

## Tech Stack
- **Backend:** Java 17, Spring Boot, Spring Security (JWT, stateless)
- **Database:** MySQL (production), H2 (tests)
- **Auth:** JWT (io.jsonwebtoken / jjwt)
- **Other:** Spring Data JPA, Maven, GitHub Actions CI, Docker

## Core Workflow
1. A user signs up and logs in, receiving a JWT.
2. The user submits an access request (`resourceType`, `resourceName`, `justification`).
3. An admin views pending requests and approves or rejects them, with an optional decision note.
4. Every signup, login, submission, and decision is recorded in an audit log.

## API Endpoints

| Endpoint                     | Method | Auth        | Description                    |
|-------------------------------|--------|-------------|---------------------------------|
| `/`                            | GET    | Public      | Health check                    |
| `/api/auth/signup`             | POST   | Public      | Register a new user             |
| `/api/auth/login`              | POST   | Public      | Log in, returns a JWT           |
| `/api/requests`                | POST   | USER, ADMIN | Submit a new access request     |
| `/api/requests/mine`           | GET    | USER, ADMIN | View your own requests          |
| `/api/requests/pending`        | GET    | ADMIN       | View all pending requests       |
| `/api/requests/{id}/approve`   | POST   | ADMIN       | Approve a pending request       |
| `/api/requests/{id}/reject`    | POST   | ADMIN       | Reject a pending request        |
| `/api/admin/dashboard`         | GET    | ADMIN       | Admin dashboard stub            |
| `/api/user/profile`            | GET    | USER, ADMIN | User profile stub               |

All protected endpoints require `Authorization: Bearer <token>`, where the token comes from `/api/auth/login`.

## Running locally
```bash
export MYSQLHOST=localhost MYSQLPORT=3306 MYSQLDATABASE=access_management MYSQLUSER=root MYSQLPASSWORD=yourpassword JWT_SECRET=some-long-random-string
./mvnw spring-boot:run
```

## Tests
```bash
./mvnw clean test
```
Covers the approval-workflow service logic (status transitions, re-decision guard) and role-based access control on the request endpoints.
