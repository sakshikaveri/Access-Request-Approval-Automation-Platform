# Screenshot Checklist & Capture Guide

Target directory: `docs/screenshots/` (1440×900 PNGs, clean browser window, zoom 100%).

Use **fictional demo accounts** (`DemoDataSeeder`, with `APP_DEMO_ENABLED=true` on a disposable, already-migrated local database) or dedicated non-personal test accounts. On this branch a fresh local database cannot be initialized by `docker compose up --build` due to the duplicate V1 Flyway migration issue documented in [README.md](../../README.md#option-a--docker-compose-local-development); disabling Flyway does not initialize an empty database. Never capture real credentials, JWTs, tokens, `.env` values, or private user data.

> **Capture status:** all eight 1440×900 PNGs below were genuinely captured from the running application in a local Docker Compose demo environment using fictional, dev-only `DemoDataSeeder` accounts. No credentials, tokens, or secrets appear in any image. They depict the same UI deployed at [accessflow-frontend-foix.onrender.com](https://accessflow-frontend-foix.onrender.com); re-capture against the deployed site if you want deployment-specific data.

| # | File | View | Captured | How to reach it |
|---|---|---|---|---|
| 1 | `01-login.png` | Login page | Yes | `/login` before authentication (no credentials typed) |
| 2 | `02-admin-dashboard.png` | Admin dashboard | Yes | Sign in as `ROLE_ADMIN` → **Admin dashboard** (`/admin`); show status cards, resource distribution, bottleneck chart, SLA metrics |
| 3 | `03-requester-dashboard.png` | Requester dashboard | Yes | Sign in as `ROLE_USER` → **Dashboard** (`/`); show status cards and recent requests |
| 4 | `04-create-request.png` | Create access request | Yes | **Submit request** (`/submit`); fill `DATABASE`, a fictional resource name, and a business justification (no secrets) |
| 5 | `05-approver-dashboard.png` | Approver dashboard / queue | Yes | Sign in as an assigned `ROLE_APPROVER` → **Approver queue** (`/queue`); show active stage, requester, and SLA deadline |
| 6 | `06-approval.png` | Approval action | Yes | From the queue, click **Approve** with a benign remark (for example `Approved for demonstration`) |
| 7 | `07-request-details.png` | Request details | Yes | **My requests** (`/requests`) → click a row → `/requests/{id}`; show request info, ordered approval stages, and the activity timeline |
| 8 | `08-audit-logs.png` | Audit history | Yes | Sign in as `ROLE_ADMIN` → **Audit logs** (`/audit`); show `REQUEST_CREATED`, `REQUEST_APPROVED`, `USER_LOGIN`, `SLA_ESCALATED` rows |

## Recommended capture sequence

To keep a single coherent story across all eight images:

1. Capture `01-login.png` first (unauthenticated).
2. Sign in as the requester → `03-requester-dashboard.png` → `04-create-request.png` → submit a `DATABASE` request and note its ID.
3. Sign in as Team Lead approver → `05-approver-dashboard.png` → `06-approval.png` (stage 1 approval).
4. Sign in as Database Owner approver → complete the final approval.
5. Sign in as the requester → open the new request → `07-request-details.png` (both stages `APPROVED` with the full timeline).
6. Sign in as admin → `02-admin-dashboard.png` → `08-audit-logs.png` (find the audit rows for the request ID).

## Capture methods

- **Manual:** Chrome/Edge DevTools (`Ctrl+Shift+M` device toolbar → 1440×900) or a screenshot tool; save as PNG in this directory.
- **Headless Chrome (local environment):**
  ```bash
  google-chrome --headless=new --no-sandbox --window-size=1440,900 \
    --screenshot=docs/screenshots/01-login.png http://localhost:5173/login
  ```
  Authenticated pages require a browser session (CDP/Playwright or manual capture).
- **OBS Studio:** Window Capture of the browser at 1440×900, hotkey to save a PNG snapshot.

## Privacy check before committing

- [ ] No passwords, tokens, or `Authorization` headers visible.
- [ ] No personal names/emails beyond the fictional seeded demo names.
- [ ] No database credentials or environment values visible.
