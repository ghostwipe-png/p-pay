# Paystack Integration, Test Mode, and Webhook Setup

P-Pay uses Paystack to initiate M-Pesa STK Push and mobile money checkout sessions for Kenyan rent and utility invoices, while keeping all secret keys, signing secrets, and ledger writes strictly on the Ktor backend server. The Android app never calls Paystack's initialization endpoint directly and never stores `PAYSTACK_SECRET_KEY`.

## Test Mode and Environment Configuration

1. **Configure Backend Secrets in Environment Variables:** Set `PAYSTACK_SECRET_KEY` (using `sk_test_...` in development/staging and `sk_live_...` in production) and `PAYSTACK_PUBLIC_KEY` (`pk_test_...` or `pk_live_...`) in `backend/.env` or your cloud deployment platform's secret store. Never commit real keys or `.env` files to Git.
2. **Currency and Subunit Conversion:** All P-Pay database tables store monetary amounts as whole integer Kenyan shillings (`KES`). When calling Paystack's transaction initialization endpoint (`POST /transaction/initialize`), the backend sets `currency: "KES"`, `channels: ["mobile_money"]`, metadata containing `invoice_id` and `tenant_id`, and converts the integer KES amount to Paystack subunits (`amount_kes * 100`) only at the payment boundary.
3. **Local Webhook Tunneling:** Because Android devices cannot receive Paystack webhooks directly and local developer machines sit behind NAT or firewalls, use `scripts/paystack-webhook-tunnel.sh` to expose `http://localhost:8080/api/webhooks/paystack` over HTTPS during local testing and configure that URL in your Paystack dashboard webhook settings.

## Webhook Verification, Idempotency, and Amount Checks

Every request hitting `POST /api/webhooks/paystack` must pass strict checks before mutating state:

* **Raw-Body HMAC SHA512:** Read the raw request bytes prior to JSON parsing, compute the HMAC SHA512 hex digest using `PAYSTACK_SECRET_KEY`, and compare against `x-paystack-signature` using a constant-time comparison function. Invalid or missing signatures immediately return HTTP `400`.
* **Idempotency via `processed_webhooks`:** Extract `data.reference` and attempt `INSERT INTO processed_webhooks (paystack_reference, raw_payload) VALUES (?, ?::jsonb) ON CONFLICT DO NOTHING`. If zero rows were inserted, the event was already processed—return HTTP `200` immediately with no side effects.
* **Amount Mismatch Handling:** Compare the incoming payment amount against the expected amount recorded when `POST /api/payments/initialize` created the payment reference. If amounts differ, log the discrepancy with a correlation ID and record an `ADJUSTMENT` entry rather than auto-crediting the full expected payment.
