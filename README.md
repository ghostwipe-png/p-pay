### Deliverable 1 — Repository Skeleton (`1/1` — File 3: `README.md`)

```markdown
# P-Pay — Multi-Tenant Rent & Collections Ledger for Kenya

P-Pay is a security-hardened Android application (Kotlin + Jetpack Compose) and Ktor backend API backed by Neon PostgreSQL for Kenyan landlords, property agents, and caretakers managing 15–150 rental units. It automates M-Pesa STK Push payments via Paystack, matches partial payments and alternate tenant phone numbers, enforces an append-only double-entry ledger, and delivers payment confirmations and arrears reminders via Firebase Cloud Messaging (FCM).

## Architecture Overview

* **Android Client (`android/`):** Jetpack Compose, Hilt, Retrofit + OkHttp (`CertificatePinner` with primary and backup SHA-256 SPKI pins), `EncryptedSharedPreferences`, biometric re-authentication after 5 minutes in background, and FCM client. The app never connects directly to Neon PostgreSQL and holds zero backend secrets.
* **Backend API (`backend/`):** Kotlin + Ktor server handling RS256 JWT authentication, unit/tenant/invoice lifecycle, Paystack payment initialization and HMAC SHA512 webhook processing, append-only ledger mutations, FCM push dispatch, and scheduled arrears/invoice jobs.
* **Database (`Neon PostgreSQL`):** Serverless PostgreSQL using a pooled connection string (`-pooler` hostname, `sslmode=verify-full&channel_binding=require`) for runtime API queries and a separate direct connection string for Flyway migrations.

## Quick Start (VS Code)

1. **Clone and prepare environment files:**
   ```bash
   cp backend/.env.example backend/.env
   cp android/local.properties.example android/local.properties

```

Populate `backend/.env` with your Neon pooled/direct URLs, Paystack test keys/secret, RS256 keys, and FCM service account path. Never commit `.env`, `local.properties`, keystores, or `google-services.json`.

2. **Run Flyway migrations against a Neon branch (direct connection):**
```bash
cd backend
./gradlew flywayMigrate

```


3. **Run the backend locally or via Docker:**
```bash
docker-compose up --build

```


Verify health at `http://localhost:8080/healthz`.
4. **Build the Android app:**
```bash
cd android
./gradlew :app:assembleDebug

```



## Security Posture & Runbooks

* Detailed architecture and trust boundaries: [`docs/architecture.md`](https://www.google.com/search?q=docs/architecture.md)
* Threat model and certificate pin rotation: [`docs/security.md`](https://www.google.com/search?q=docs/security.md)
* API specification: [`docs/api-contract.md`](https://www.google.com/search?q=docs/api-contract.md)
* Neon branch and connection setup: [`docs/neon-setup.md`](https://www.google.com/search?q=docs/neon-setup.md)
* Paystack test mode and webhook setup: [`docs/paystack-setup.md`](https://www.google.com/search?q=docs/paystack-setup.md)
* Incident and operations runbook: [`docs/runbook.md`](https://www.google.com/search?q=docs/runbook.md)

```

---

### Progress & Review Summary
* **Completed in this step:** `README.md` `[DONE]`
* **Deliverable 1 status (`[IN PROGRESS]`):**
  * `.gitignore` `[DONE]`, `.editorconfig` `[DONE]`, `README.md` `[DONE]`
  * Remaining in Deliverable 1: `CONTRIBUTING.md`, `LICENSE`, `docker-compose.yml`, `render.yaml`, `railway.json`, `backend/settings.gradle.kts`, `backend/build.gradle.kts`, `backend/gradle.properties`, `backend/gradle/wrapper/*`, `backend/.env.example`, `android/settings.gradle.kts`, `android/build.gradle.kts`, `android/gradle.properties`, `android/gradle/wrapper/*`, `android/local.properties.example`, `docs/*.md` `[PENDING]`
* **Section 2 constraints covered so far:** Documents **2.1–2.8** boundaries and setup rules in project documentation.
* **Next file:** `CONTRIBUTING.md` (continuing Deliverable 1: Repository skeleton).

```
