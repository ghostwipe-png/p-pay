# Neon PostgreSQL Setup, Pooling, and Branching Guide

P-Pay uses Neon serverless PostgreSQL as its single system of record for users, rental units, tenants, invoices, append-only ledger entries, webhook idempotency records, device tokens, and notification dispatch history. Because Neon supports instant copy-on-write branching and separates pooled connection endpoints from direct endpoints, developers and CI pipelines can run isolated migrations and integration tests safely without touching production data.

## Pooled vs. Direct Connection Strings

Neon exposes pooled connection strings (hostnames containing `-pooler`, backed by PgBouncer) and direct (non-pooled) connection strings. P-Pay enforces a strict separation between the two so runtime API traffic scales cleanly while schema migrations run deterministically:

* **Runtime API Traffic (`DATABASE_POOLED_URL`):** Must use the `-pooler` Neon hostname and include `sslmode=verify-full` and `channel_binding=require`. Plain `sslmode=require` is forbidden in production configuration. HikariCP is configured with a maximum pool size of no more than 10 connections per backend instance so multiple instances never exhaust Neon connection limits.
* **Schema Migrations (`DATABASE_DIRECT_URL`):** Used exclusively by Flyway during out-of-band migration runs or CI jobs. It also enforces `sslmode=verify-full` and `channel_binding=require`, and must never be used for ordinary runtime API queries.

## Creating Branches for Local Development and CI

1. **Provision the Primary Project and Branch:** Create the P-Pay project in Neon and keep a protected `main` (or `production`) branch representing the schema and state of the deployed environment.
2. **Create an Isolated Branch per Feature or CI Run:** Use `scripts/neon-branch-create.sh` (or the Neon CLI/console) to branch off `main` before running Flyway migrations or webhook integration tests. Each branch gets an isolated database endpoint with its own connection credentials.
3. **Run Flyway Against the Branch:** Point `DATABASE_DIRECT_URL`, `DATABASE_DIRECT_USER`, and `DATABASE_DIRECT_PASSWORD` at the test branch and run Flyway migrations before executing integration tests.
4. **Tear Down Ephemeral Branches:** Delete temporary CI or feature branches once testing completes so database branches stay clean and organized.

## Health Verification

The Ktor backend exposes `GET /healthz`, which executes a lightweight `SELECT 1` query through the pooled HikariCP data source. If the query succeeds over the TLS-verified pooled connection, `/healthz` returns HTTP `200`; if the database is unreachable or unhealthy, it returns HTTP `503`.
