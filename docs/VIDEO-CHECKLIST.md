# AccessFlow — Video Recording Checklist

Target output: `docs/assets/accessflow-demo.mp4` — 1080p, 30 FPS, 2–3 minutes, clear text, smooth navigation, no credentials or sensitive information.

Pair this checklist with [DEMO-SCRIPT.md](DEMO-SCRIPT.md). Follow the same privacy rules for the README GIF ([accessflow-demo.gif](assets/accessflow-demo.gif)).

> **Status:** No 2–3 minute video has been recorded or bundled in this repository. Use this checklist to record one. A genuine 13-second animated GIF of the local demo UI is already available at [accessflow-demo.gif](assets/accessflow-demo.gif).

---

## 1. Privacy & safety (mandatory before recording)

- [ ] Use only fictional demo accounts from `DemoDataSeeder` (local `APP_DEMO_ENABLED=true` on a disposable database) or dedicated non-personal test accounts.
- [ ] Never show real passwords, JWT tokens, `Authorization` headers, `JWT_SECRET`, `DATABASE_URL`, `.env` values, or real user/customer data.
- [ ] Hide credential entry: sign in before starting the capture and cut to the authenticated screen, or use a password manager without revealing the stored value.
- [ ] Close password-manager auto-fill popups, browser extension overlays, chat apps, terminal windows with environment variables, and desktop notifications.
- [ ] Confirm the browser profile has no saved production sessions or personal bookmarks visible.

## 2. Environment pre-flight

- [ ] Local stack healthy against an **already-migrated** disposable MySQL database with `APP_DEMO_ENABLED=true` (fictional `DemoDataSeeder` accounts only): `GET http://localhost:8081/actuator/health` returns `UP`, frontend opens at `http://localhost:5173`. Fresh local databases cannot be initialized by `docker compose up --build` on this branch due to the duplicate V1 Flyway migration issue documented in [README.md](../README.md#option-a--docker-compose-local-development); `SPRING_FLYWAY_ENABLED=false` does not initialize an empty database.
      *Alternatively*, deployed frontend `https://accessflow-frontend-foix.onrender.com` and backend `https://accessflow-api-yuo4.onrender.com/actuator/health` are reachable (free tier may spin down).
- [ ] Demo data present: fictional admin, requester, Team Lead, Database Owner, backup approver, and a `DATABASE` workflow with two ordered stages.
- [ ] Browser viewport set to 1920×1080 (or 1440×900 scaled to 1080p), zoom 100%, full-screen or clean Chrome window.
- [ ] Disable browser "save password" prompts and autofill in the recording profile.

## 3. OBS Studio settings

- [ ] Install OBS Studio (or another screen recorder capable of 1080p 30 FPS H.264 MP4).
- [ ] **Settings → Video:** Base resolution `1920x1080`, Output resolution `1920x1080`, Downscale filter `Lanczos` (if scaling from 1440×900), FPS `30`.
- [ ] **Settings → Output → Recording:** Format `mkv` (recommended for crash-safe capture; remux to `mp4` afterward) or `mp4`, Encoder `x264` / hardware H.264, Quality `High Quality` or CBR 8–12 Mbps, Audio: microphone + optional system audio (disable desktop audio if it captures notifications).
- [ ] **Sources:** add a `Window Capture` of the browser window (or `Display Capture` on a clean desktop). Crop to the browser content so no taskbar or other windows appear.
- [ ] Set a hotkey to start/stop recording and do a 10-second test capture to verify text sharpness and frame rate.

## 4. Capture workflow (follow DEMO-SCRIPT.md)

- [ ] Record the 8 segments in order: introduction → requester login → submission → approver login → stage approval → final status → admin dashboard & audit → architecture wrap-up.
- [ ] If recording in one take, pause briefly on each status change (1–2 seconds) instead of rushing clicks.
- [ ] For cleaner pacing, record segments separately and join them in an editor with short cross-dissolves (0.2–0.4 s) — no flashy transitions or zoom spasms.
- [ ] Capture the request ID submitted in step 3 so the same request can be followed through approval and audit history.

## 5. Editing & export

- [ ] Trim dead air, loading spinners, and login credential entry.
- [ ] Keep resolution `1920x1080`, frame rate `30 FPS`, H.264 video + AAC audio (or silent if narrated via captions).
- [ ] Add minimal lower-third or caption only if it improves readability; keep all UI text unobstructed.
- [ ] Target duration: 2:00–3:00; aim for a file size suitable for GitHub (typically < 50 MB for a 2–3 minute 1080p clip).
- [ ] Export to `docs/assets/accessflow-demo.mp4`.

## 6. Optional GIF extraction (10–20 s, < 8 MB)

If you want to regenerate the README GIF from the recording:

1. Pick a 10–20 second highlight covering login/dashboard → submission → approval → updated status.
2. Export at 720p (or 960px wide), 10–12 FPS with a palette-optimized GIF encoder:
   ```bash
   ffmpeg -ss 00:00:20 -t 15 -i docs/assets/accessflow-demo.mp4 \
     -vf "fps=10,scale=960:-1:flags=lanczos,split[a][b];[a]palettegen=stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=3" \
     -loop 0 docs/assets/accessflow-demo.gif
   ```
3. Confirm the GIF is under 8 MB and that key text remains legible at README display size.

## 7. Final quality review

- [ ] Watch the full export once: no credentials, tokens, secrets, private user data, or unrelated desktop content visible.
- [ ] Verify every claimed state matches real behavior: `PENDING` after submission, intermediate approval keeps request `PENDING`, final approval sets `APPROVED`, audit log contains the events.
- [ ] Confirm 1080p, 30 FPS, 2–3 minutes, readable text, smooth navigation.
- [ ] Reference the file in [README.md](../README.md) only after it exists.
- [ ] Do not commit demo database dumps, browser profiles, or `.env` files.

## 8. Manual input required

- [ ] Provide the recording itself (`docs/assets/accessflow-demo.mp4`), or confirm that capturing a clean recording using only fictional local `DemoDataSeeder` accounts in a disposable, already-migrated local database is acceptable. Do not share real credentials.
