# P-Pay Operational and Incident Runbook

This runbook covers routine operations, incident response, certificate pin rotation, and credential compromise recovery for P-Pay in production and staging environments. Operators should follow these procedures calmly, record correlation IDs from structured logs, and preserve append-only ledger history at all times.

## Health Checks, Migrations, and Scheduled Jobs

* **Liveness and Database Readiness (`/healthz`):** Monitor `GET /healthz`. A `200` response confirms Ktor is running and `SELECT 1` succeeded over the pooled Neon connection (`-pooler` hostname with `sslmode=verify-full&channel_binding=require`). A `503` response indicates pool exhaustion, network/TLS failure, or database suspension/outage.
* **Schema Migrations:** Always apply Flyway migrations (`V1__init.sql`, `V2__indexes.sql`, etc.) using `DATABASE_DIRECT_URL` against a Neon branch or target database before deploying new application code that depends on schema changes. Never run migrations over the pooled endpoint or rely on unverified ad-hoc SQL edits.
* **Scheduled Arrears & Invoice Jobs:** Verify that the Day 3, Day 7, and Day 10 arrears escalation job and the 28th-of-month invoice generation job run without overlapping duplicates, logging dispatches into `notifications` and sending FCM data messages to registered operator devices.

## Incident Response Procedures

1. **Webhook Signature Failures (`400`) or Amount Mismatches:**
   * Inspect structured logs for the request correlation ID and `paystack_reference`.
   * If signature verification fails repeatedly from unknown sources, check for unauthorized probing or stale/mismatched `PAYSTACK_SECRET_KEY` configuration.
   * If a valid webhook has an amount mismatch, do **not** alter `ledger_entries` in place; review the recorded `ADJUSTMENT` entry and invoice balance, resolve with the payer/landlord, and post a compensating `ADJUSTMENT` or `REVERSAL` entry if required.
2. **Ledger Correction Procedure (Append-Only):**
   * Never execute `UPDATE` or `DELETE` on `ledger_entries`.
   * Record any correction strictly as a new `REVERSAL` or `ADJUSTMENT` entry inside a database transaction while maintaining the zero-sum invariant across `CHARGE` and `PAYMENT` entries for `PAID` invoices.
3. **Key or Secret Compromise:**
   * **Paystack Secret Compromised:** Immediately rotate `PAYSTACK_SECRET_KEY` in the Paystack dashboard and backend environment secrets, restart the backend service, and verify webhook delivery.
   * **JWT Signing Key Compromised:** Rotate the RS256 keypair in backend environment configuration, revoke active refresh sessions, and force re-authentication via OTP.
   * **FCM Service Account or Keystore Compromised:** Revoke the compromised Firebase service account key and issue a new one outside the repository; if an Android signing keystore is exposed, revoke/rotate release signing credentials per `scripts/rotate-cert-pin.md` and `android/README.md`.
