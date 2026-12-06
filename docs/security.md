# P-Pay Security Architecture and Threat Model

Security in P-Pay is designed to protect real-world rent collections, tenant billing records, and operator credentials across mobile devices, transit networks, cloud compute, and Neon PostgreSQL. Every component enforces defense-in-depth so a single compromised layer does not allow forged payments, altered historical balances, or exposed secrets.

## Transport, Certificate Pinning, and Mobile Hardening

* **No Direct Client-to-Database or Secret Storage:** The Android app never connects to Neon PostgreSQL and stores no Paystack secret keys, webhook secrets, database URLs, or Firebase Admin credentials. Only non-secret build fields (such as the backend API base URL and certificate pins) are injected at build time.
* **TLS Everywhere and Strict Network Security:** All client-server traffic uses HTTPS. `network_security_config.xml` sets `cleartextTrafficPermitted="false"` and trusts only `<certificates src="system"/>` so user-installed proxy certificates cannot intercept release traffic.
* **OkHttp Certificate Pinning:** OkHttp enforces SHA-256 Subject Public Key Info (SPKI) pinning with both a primary pin and a backup pin sourced from build-time configuration (`secrets.xml` / `BuildConfig`), never hardcoded or committed to source control.
* **Credential Storage and Background Lock:** Access and refresh tokens reside in `EncryptedSharedPreferences` backed by Android Keystore. Reopening the app after more than five minutes in the background requires biometric authentication before displaying sensitive account data. Release builds enable R8 shrinking and obfuscation and sign artifacts from environment-supplied keystore credentials.

## Webhook Integrity, Ledger Immutability, and API Hardening

* **Raw-Body HMAC SHA512 and Idempotency:** Every incoming Paystack webhook on `POST /api/webhooks/paystack` reads the raw byte payload prior to JSON parsing, verifies `x-paystack-signature` using HMAC SHA512 with constant-time comparison (rejecting mismatches with HTTP `400`), and records `paystack_reference` in `processed_webhooks` via `INSERT ... ON CONFLICT DO NOTHING` so duplicate deliveries return HTTP `200` with zero side effects.
* **Amount Mismatch Protection:** The backend compares Paystack's `data.amount` (converted from subunit to integer KES) against the expected amount recorded when the payment was initialized. Any discrepancy is logged with a correlation ID and recorded as an `ADJUSTMENT` entry requiring review rather than auto-crediting a full balance.
* **Append-Only Ledger Enforcement:** `ledger_entries` prohibits `UPDATE` and `DELETE` at both the service layer and database permission layer; corrections require explicit `REVERSAL` or `ADJUSTMENT` entries inside transactional boundaries that enforce zero-sum balance invariants on `PAID` invoices.
* **Auth, Rate Limiting, and Logging:** Access tokens use RS256 signing with short expiration (15 minutes) paired with rotating 30-day refresh tokens. Rate limits protect OTP requests and payment initialization endpoints, CORS restricts allowed origins explicitly, HSTS is enabled, and structured logs attach correlation IDs while redacting full phone and payment card numbers.

## Certificate Pin Rotation Runbook

1. Provision a new TLS certificate on the API host with a distinct keypair and extract its Base64-encoded SHA-256 SPKI pin via `scripts/generate-cert-pin.sh`.
2. Update the backup pin slot first in your build/CI secret injection pipeline, then roll out a release update containing both the active primary pin and the new backup pin.
3. Once sufficient mobile clients have updated, rotate the active server certificate to the new keypair, promote the new pin to primary, and keep a fresh backup pin ready for the next rotation cycle.
