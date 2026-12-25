# AccessFlow — 2–3 Minute Demo Script

Use this script with [VIDEO-CHECKLIST.md](VIDEO-CHECKLIST.md) to record `docs/assets/accessflow-demo.mp4` at 1080p, 30 FPS.

**Scope.** The walkthrough covers project introduction, requester login, request submission, approver login, stage approval, updated status, admin dashboard/audit history, and a brief architecture explanation. It uses the real UI and real endpoints; no screens or states are fabricated.

**Accounts.** Use **fictional, disposable demo accounts** in a local demo environment (`APP_DEMO_ENABLED=true`, see `DemoDataSeeder`), or dedicated non-personal test accounts on the deployed application. Never show real passwords, JWTs, database URLs, or private user data on screen. Type credentials with a password manager or pause the recording during sign-in and cut to the authenticated dashboard.

**Target timing:** ~2:30 (150 seconds). Pauses at loading states are fine; trim dead air in editing.

---

## 0. Pre-flight (before recording)

- Browser at 1440×900 or 1920×1080 zoom 100%, dark/light theme consistent, no bookmarks bar or password autofill overlays, notifications muted.
- Start from a clean state and a known-safe environment: either a disposable, **already-migrated** local database with `APP_DEMO_ENABLED=true` (fictional `DemoDataSeeder` accounts only), or dedicated non-personal test accounts on the deployed application. On this branch a fresh local database cannot be initialized by `docker compose up --build` due to the duplicate V1 Flyway migration issue described in [README.md](../README.md#option-a--docker-compose-local-development); disabling Flyway does not initialize an empty database.
- Confirm the seeded two-stage `DATABASE` routing: **Team Lead** → **Database Owner**, with a backup approver configured.
- Have the 1440×900 screenshots from [screenshots/README.md](screenshots/README.md) available as fallback cutaways if a page is slow to load.

---

## 1. Project introduction (0:00–0:20)

**Narration**
> "Hi, I'm [Your Name]. AccessFlow is a full-stack access request and approval automation platform. It replaces email-based approvals for VPN, database, and tool access with database-driven routing, ordered approval stages, SLA tracking, escalation, and a complete audit trail. The frontend is a React and TypeScript SPA; the backend is a Java Spring Boot REST API backed by Flyway-managed MySQL or PostgreSQL."

**On screen**
- Show the GitHub repository landing page briefly (README title + live demo link), then switch to the AccessFlow login screen (`/login`).
- Hold for 2 seconds so the branding and form are readable.

---

## 2. Requester login & dashboard (0:20–0:40)

**Narration**
> "I'll sign in as a requester. After authentication with a JWT, the dashboard shows my totals and recent requests, and the sidebar is tailored to my role."

**On screen**
- Sign in with the fictional requester demo account (hide credential entry).
- Show **My dashboard**: Total / Pending / Approved / Rejected cards and the Recent requests table.
- Point out that no admin or approver-only navigation appears for `ROLE_USER`.

---

## 3. Request submission (0:40–1:00)

**Narration**
> "To request access, I choose a resource type, name the resource, and provide a business justification. Submitting creates the request, resolves the workflow rule for my department, snapshots ordered approval stages with SLA deadlines, writes audit and activity records, and notifies the first approver."

**On screen**
- Click **Submit request** (`/submit`).
- Choose `DATABASE`, enter a clearly fictional resource name such as `Production Reporting DB`, and type a business justification.
- Click **Submit request**; show the confirmation banner and the automatic redirect to the new request's detail page (`/requests/{id}`).
- Show status `PENDING`, the **Approval workflow** stage list starting with Team Lead, and the **Activity timeline** with `SUBMITTED` and `ASSIGNED` events.

---

## 4. Approver login & queue (1:00–1:20)

**Narration**
> "Now I'll switch to the Team Lead approver. The approver queue only shows the active stage of requests assigned to me or to me as backup, along with the SLA deadline."

**On screen**
- Click **Logout** and sign in as the Team Lead approver (hide credential entry).
- Open **Approver queue** (`/queue`); show the new request row, its stage name, and the deadline.
- Optionally click the row to show the Request Detail view with the assigned approver and deadline.

---

## 5. Stage approval & advancement (1:20–1:40)

**Narration**
> "I approve stage one with a short remark. Because the database workflow has a second stage, the request stays pending while the stage is marked approved and the Database Owner is notified."

**On screen**
- In the approver queue, click **Approve** and enter a short non-sensitive remark when prompted (for example, `Approved for reporting`).
- Show the row disappearing from the queue as the item advances.
- Open the same request's detail page (`/requests/{id}`) and highlight: stage 1 `APPROVED`, stage 2 `PENDING`, and the new `APPROVED` timeline event.

---

## 6. Final approval & updated request status (1:40–2:00)

**Narration**
> "The Database Owner completes the final stage. Once the last pending stage is approved, the request status becomes APPROVED and the requester receives a notification."

**On screen**
- Log out, sign in as the Database Owner approver (hide credential entry), open **Approver queue**, and click **Approve** with a short remark.
- Log out and sign in as the requester; show **My requests** with the row now showing `APPROVED`, then open **Request detail** to show both stages `APPROVED` and the full activity timeline.
- Open **Notifications** to show the requester's approval notification (and click it to mark read if desired).

---

## 7. Admin dashboard & audit history (2:00–2:20)

**Narration**
> "From the admin view, the operations dashboard aggregates all requests: distribution by resource type, bottleneck stages, average decision hours, SLA compliance, and overdue stages. The audit log records sign-ups, logins, submissions, decisions, escalations, and workflow updates."

**On screen**
- Sign in as the administrator (hide credential entry).
- Show **Admin dashboard** (`/admin`): the four status cards, resource distribution donut chart, bottleneck bar chart, and service-level metrics.
- Open **Workflow rules** (`/workflows`) briefly to show the ordered stage templates and SLA hours.
- Open **Audit logs** (`/audit`) and scroll through `REQUEST_CREATED`, `REQUEST_APPROVED`, and `USER_LOGIN` entries tied to the request from step 3.

---

## 8. Architecture wrap-up (2:20–2:35)

**Narration**
> "Under the hood, a React SPA talks to a stateless Spring Boot API with JWT authentication and role-based access control. Workflow rules and runtime approval stages are stored in a relational schema managed by Flyway, with Hibernate validating the schema on startup. A scheduled service escalates overdue active stages to backup approvers, while audit and activity tables provide a full history. Thanks for watching."

**On screen**
- Show the architecture diagram from [architecture.md](architecture.md) on screen (or the README architecture section) for ~8 seconds.
- End on the live frontend URL and GitHub repository URL as text — no credentials or tokens.

---

## Recording notes

- Keep mouse movement deliberate and pause 1–2 seconds on each key state change so reviewers can read the UI.
- Do not display the browser DevTools Network tab with `Authorization` headers, the database console, or `.env` values.
- If the live Render free-tier service is spinning down, wait for `/actuator/health` to return `UP` before starting; consider recording the local demo environment for deterministic performance.
