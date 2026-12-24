# Security Review Notes

Security-sensitive implementation was intentionally left unchanged and security-focused tests were not run during the platform and migration work. Review these items separately before any public deployment:

- `application.properties` supplies a known JWT secret fallback, and `docker-compose.yml` contains fixed local MySQL credentials and a fixed JWT secret. Production deployments must inject unique secrets through a secret manager and must not use Compose development defaults.
- The README and `.env.example` describe `APP_CORS_ALLOWED_ORIGINS`, but the current security configuration hardcodes localhost origins. Verify and align the production CORS policy in a dedicated security change.
- Re-review authentication, authorization, token handling, signup policy, and role enforcement before exposing the API to untrusted networks.

These are review findings, not claims that the current controls have been penetration-tested.