# Contributing to P-Pay

Thank you for contributing to P-Pay. Because P-Pay handles rental billing, financial ledger entries, and payment webhooks, correctness, auditability, and security hygiene are mandatory on every change.

## Development Workflow

1. **Create a feature branch** from `main` using a clear prefix (`feat/`, `fix/`, `sec/`, `docs/`, or `chore/`).
2. **Work against an isolated Neon branch** when testing schema changes or webhook flows (`scripts/neon-branch-create.sh`). Never point local or CI tests at production data.
3. **Keep changes scoped to the repository manifest.** Add or update files according to the project layout and update `backend/.env.example` whenever a new environment variable is introduced in backend Kotlin code.
4. **Run local checks before opening a pull request:**
   * Backend build, unit tests, and integration tests: `./gradlew :backend:check`
   * Android debug/release build, unit tests, and lint: `./gradlew :android:app:assembleDebug :android:app:testDebugUnitTest :android:app:lint`
   * Secret and APK hygiene scan: `./scripts/apk-secret-scan.sh` (when testing release APKs) and verify `git status` contains no untracked or ignored secret artifacts.

## Non-Negotiable Rules

* **Zero secrets in Git:** Never commit `.env`, `local.properties`, keystores (`*.jks`, `*.keystore`), `secrets.xml`, `google-services.json`, or Firebase service account JSON files.
* **Append-only ledger:** Never write `UPDATE` or `DELETE` statements against `ledger_entries`. All accounting corrections must use `REVERSAL` or `ADJUSTMENT` entries.
* **Neon connection rules:** Runtime backend traffic must use the pooled Neon connection string (`-pooler` hostname) with `sslmode=verify-full&channel_binding=require`. Direct connections are for migrations only.
* **Webhook integrity:** Paystack webhook handling must verify the HMAC SHA512 signature against the raw request body using constant-time comparison and enforce idempotency via `processed_webhooks`.
* **No unfinished placeholders:** Do not submit `TODO`, `FIXME`, `NotImplementedError`, or stub implementations in committed code.
