### Deliverable 6 — Repository Docs, Security/Config & CI Workflows (`1/3` — File 53: `README.md`)

```markdown
# P-Pay Kenya

Production-grade rental property, lease, invoice, M-Pesa/Paystack payment, append-only ledger, and FCM arrears platform for Kenyan landlords, agents, and tenants.

## Architecture Overview

* **Android Client (`android/`):** Kotlin, Jetpack Compose (Material 3), and Ktor OkHttp client (`PPayApiClient`). Tokens and session state are stored at rest in `EncryptedSharedPreferences`. The Android client never connects to PostgreSQL directly and contains zero backend secrets, database credentials, or Paystack/FCM server keys.
* **Backend API (`backend/`):** Kotlin and Ktor server backed by Neon PostgreSQL and Flyway migrations (`V1__init.sql` through `V5__seed_dev.sql`).
* **Database Connectivity (`Neon`):**
  * **Migrations:** Flyway runs against the **direct** Neon endpoint (`sslmode=verify-full&channel_binding=require`).
  * **Runtime Traffic:** Pooled runtime connections target the Neon **`-pooler`** hostname (`sslmode=verify-full&channel_binding=require`).
* **Ledger & Webhook Integrity:**
  * Ledger entries are append-only (`DEBIT` and `CREDIT` in integer `KES`), enforced by database triggers and restricted database privileges (`UPDATE` and `DELETE` blocked on ledger rows).
  * Paystack webhooks (`POST /api/v1/webhooks/paystack`) verify the raw request body using HMAC SHA-512 (`x-paystack-signature`) and enforce idempotency via `processed_webhooks` and row locking (`FOR UPDATE`).

## Environment Variables

Configure these environment variables on the backend runtime (never commit secrets or `.env` files with real credentials):

* `DATABASE_DIRECT_URL` — Direct Neon PostgreSQL JDBC/URI connection string (`sslmode=verify-full&channel_binding=require`) used by Flyway.
* `DATABASE_POOLED_URL` — Pooled Neon PostgreSQL (`-pooler`) JDBC/URI connection string (`sslmode=verify-full&channel_binding=require`) used by the Ktor runtime pool.
* `JWT_SECRET` — Strong HMAC signing secret for access/refresh tokens.
* `JWT_ISSUER` / `JWT_AUDIENCE` — Token issuer and audience claims.
* `OTP_PEPPER` — Server-side secret pepper used when hashing OTP codes.
* `PAYSTACK_SECRET_KEY` — Paystack secret key (`sk_test_...` or `sk_live_...`) used server-side for charge initialization and HMAC SHA-512 webhook verification.
* `PAYSTACK_BASE_URL` — Paystack API base URL (default `https://api.paystack.co`).
* `PAYSTACK_CALLBACK_URL` — Optional HTTPS callback URL.
* `FCM_PROJECT_ID` — Firebase project ID for FCM HTTP v1 pushes.
* `FCM_CREDENTIALS_JSON` or `FCM_CREDENTIALS_FILE` — Service account credentials loaded server-side for FCM HTTP v1.

## Build & Verification Commands

### Backend (Kotlin / Ktor / Flyway)
```bash
cd backend
./gradlew test
./gradlew run

```

### Android (Kotlin / Jetpack Compose)

```bash
cd android
./gradlew testDebugUnitTest
./gradlew assembleDebug

```

```

---

### Progress & Review Summary
* **Completed in this step:** `README.md` `[DONE]`
* **Deliverable 6 status (`[IN PROGRESS]`):**
  * `README.md` `[DONE]`
  * Remaining in Deliverable 6: `.env.example`, `.github/workflows/ci.yml` `[PENDING]`
* **Section 2 constraints covered so far:** Documents the Android-to-Ktor-to-Neon boundary, direct Flyway vs. `-pooler` runtime Neon connections with `sslmode=verify-full&channel_binding=require`, append-only ledger enforcement, and HMAC SHA-512 + `processed_webhooks` Paystack webhook idempotency.
* **Next file:** `.env.example` (continuing Deliverable 6: Repository docs, security/config & CI workflows).

```
