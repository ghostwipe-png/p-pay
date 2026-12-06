### Deliverable 1 — Repository Skeleton (`1/1` — File 21: `docs/api-contract.md`)

```markdown
# P-Pay Backend API Contract

All endpoints return JSON (`Content-Type: application/json`) and require Bearer JWT authentication (`Authorization: Bearer <access_token>`) **except** `POST /api/webhooks/paystack` (verified via HMAC SHA512 `x-paystack-signature`) and public auth/health endpoints as noted below.

All error responses follow the standard envelope:

```json
{
  "error": "error_code",
  "message": "Human readable explanation"
}

```

## Health

### `GET /healthz`

* **Auth:** None (public health probe).
* **Request body:** None.
* **Response body (`200 OK` or `503 Service Unavailable`):**
```json
{
  "status": "UP",
  "database": "CONNECTED"
}

```


* **Error codes:** `503` (`db_unavailable`).

## Auth

### `POST /api/auth/otp/request`

* **Auth:** None (rate-limited per phone and per IP).
* **Request body:**
```json
{
  "phone_number": "+254712345678"
}

```


* **Response body (`200 OK`):**
```json
{
  "status": "OTP_DISPATCHED",
  "expires_in_seconds": 300
}

```


* **Error codes:** `400` (`invalid_phone`), `429` (`rate_limit_exceeded`), `502` (`sms_dispatch_failed`).

### `POST /api/auth/otp/verify`

* **Auth:** None.
* **Request body:**
```json
{
  "phone_number": "+254712345678",
  "otp": "123456",
  "full_name": "Jane Wanjiku",
  "role": "LANDLORD"
}

```


* **Response body (`200 OK`):**
```json
{
  "access_token": "<rs256_jwt>",
  "refresh_token": "<opaque_or_jwt_refresh_token>",
  "expires_in_seconds": 900,
  "user": {
    "id": "uuid",
    "phone_number": "+254712345678",
    "full_name": "Jane Wanjiku",
    "role": "LANDLORD"
  }
}

```


* **Error codes:** `400` (`invalid_request`, `invalid_otp`, `otp_expired`), `401` (`unauthorized`).

### `POST /api/auth/refresh`

* **Auth:** None (valid rotating refresh token in body).
* **Request body:**
```json
{
  "refresh_token": "<current_refresh_token>"
}

```


* **Response body (`200 OK`):**
```json
{
  "access_token": "<new_rs256_jwt>",
  "refresh_token": "<rotated_refresh_token>",
  "expires_in_seconds": 900
}

```


* **Error codes:** `400` (`invalid_request`), `401` (`invalid_refresh_token`, `refresh_token_revoked`).

## Units

### `GET /api/units`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`).
* **Request body:** None.
* **Response body (`200 OK`):** Array of unit objects (`id`, `property_name`, `unit_number`, `monthly_rent_kes`, `water_rate_per_unit`, `garbage_fee_kes`, `is_occupied`, `created_at`).
* **Error codes:** `401` (`unauthorized`), `403` (`forbidden`).

### `POST /api/units`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`).
* **Request body:**
```json
{
  "property_name": "Ananas Gardens",
  "unit_number": "A12",
  "monthly_rent_kes": 18500,
  "water_rate_per_unit": 150,
  "garbage_fee_kes": 500,
  "is_occupied": false
}

```


* **Response body (`201 Created`):** Created unit object.
* **Error codes:** `400` (`invalid_request`), `401` (`unauthorized`), `403` (`forbidden`), `409` (`duplicate_unit`).

### `PATCH /api/units/{id}`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`).
* **Request body:** Partial update fields (`property_name`, `unit_number`, `monthly_rent_kes`, `water_rate_per_unit`, `garbage_fee_kes`, `is_occupied`).
* **Response body (`200 OK`):** Updated unit object.
* **Error codes:** `400` (`invalid_id`, `invalid_request`), `401` (`unauthorized`), `403` (`forbidden`), `404` (`unit_not_found`), `409` (`duplicate_unit`).

## Tenants

### `GET /api/tenants`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`).
* **Request body:** None.
* **Response body (`200 OK`):** Array of tenant objects including joined unit details (`id`, `unit_id`, `property_name`, `unit_number`, `full_name`, `mpesa_phone`, `alternate_phones`, `lease_start`, `is_active`, `created_at`).
* **Error codes:** `401` (`unauthorized`), `403` (`forbidden`).

### `POST /api/tenants`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`).
* **Request body:**
```json
{
  "unit_id": "uuid",
  "full_name": "Brian Otieno",
  "mpesa_phone": "+254722111222",
  "alternate_phones": ["+254733444555"],
  "lease_start": "2026-12-01",
  "is_active": true
}

```


* **Response body (`201 Created`):** Created tenant object.
* **Error codes:** `400` (`invalid_request`, `invalid_phone`), `401` (`unauthorized`), `403` (`forbidden`), `404` (`unit_not_found`).

### `PATCH /api/tenants/{id}`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`).
* **Request body:** Partial update fields (`full_name`, `mpesa_phone`, `alternate_phones`, `lease_start`, `is_active`, `unit_id`).
* **Response body (`200 OK`):** Updated tenant object.
* **Error codes:** `400` (`invalid_id`, `invalid_request`), `401` (`unauthorized`), `403` (`forbidden`), `404` (`tenant_not_found`).

### `POST /api/tenants/{id}/map-phone`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`).
* **Request body:**
```json
{
  "phone_number": "+254799000111"
}

```


* **Response body (`200 OK`):** Updated tenant object with normalized phone appended to `alternate_phones`.
* **Error codes:** `400` (`invalid_id`, `invalid_phone`), `401` (`unauthorized`), `403` (`forbidden`), `404` (`tenant_not_found`).

## Invoicing

### `POST /api/invoices/generate`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`).
* **Request body:**
```json
{
  "billing_month": "2026-12-01"
}

```


* **Response body (`200 OK`):**
```json
{
  "billing_month": "2026-12-01",
  "generated_count": 24,
  "skipped_existing_count": 2
}

```


* **Error codes:** `400` (`invalid_billing_month`), `401` (`unauthorized`), `403` (`forbidden`).

### `GET /api/invoices?month=YYYY-MM&status=UNPAID`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`).
* **Request body:** None (query params `month` optional `YYYY-MM`, `status` optional `UNPAID` | `PARTIAL` | `PAID`).
* **Response body (`200 OK`):** Array of invoice objects with `total_due_kes`, `amount_paid_kes`, `balance_due_kes`, `status`, tenant info, and unit info.
* **Error codes:** `400` (`invalid_query_param`), `401` (`unauthorized`), `403` (`forbidden`).

### `PATCH /api/invoices/{id}/water-reading`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`).
* **Request body:**
```json
{
  "water_units": 12
}

```


* **Response body (`200 OK`):** Updated invoice object with recomputed `water_amount_kes` and `total_due_kes`, plus corresponding `CHARGE` ledger adjustment if already billed.
* **Error codes:** `400` (`invalid_id`, `invalid_water_units`, `invoice_already_paid`), `401` (`unauthorized`), `403` (`forbidden`), `404` (`invoice_not_found`).

## Payments

### `POST /api/payments/initialize`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`) — rate-limited.
* **Request body:**
```json
{
  "invoice_id": "uuid",
  "amount_kes": 19000,
  "payer_phone": "+254722111222"
}

```


* **Response body (`200 OK`):**
```json
{
  "authorization_url": "[https://checkout.paystack.com/](https://checkout.paystack.com/)...",
  "reference": "PPAY-...",
  "expected_amount_kes": 19000
}

```


* **Error codes:** `400` (`invalid_request`, `invalid_amount`, `invoice_already_paid`), `401` (`unauthorized`), `404` (`invoice_not_found`), `429` (`rate_limit_exceeded`), `502` (`paystack_error`).

### `GET /api/payments/status/{reference}`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`).
* **Request body:** None.
* **Response body (`200 OK`):**
```json
{
  "reference": "PPAY-...",
  "status": "PAID",
  "amount_paid_kes": 19000,
  "invoice_status": "PAID"
}

```


* **Error codes:** `401` (`unauthorized`), `404` (`reference_not_found`).

## Webhook

### `POST /api/webhooks/paystack`

* **Auth:** Unauthenticated by Bearer token; **requires valid `x-paystack-signature` HMAC SHA512 over raw request body**.
* **Request body:** Raw JSON webhook payload from Paystack (`event`, `data.reference`, `data.amount` in subunits, `data.currency`, `data.customer`, `data.metadata`).
* **Response body (`200 OK`):**
```json
{
  "received": true
}

```


* **Error codes:** `400` (`invalid_signature`, `malformed_payload`), `500` (`webhook_processing_failed`).

## Dashboard

### `GET /api/dashboard/summary?month=YYYY-MM`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`).
* **Request body:** None (query param `month` optional `YYYY-MM`, defaults to current month).
* **Response body (`200 OK`):**
```json
{
  "month": "2026-12",
  "total_billed_kes": 450000,
  "total_collected_kes": 320000,
  "total_outstanding_kes": 130000,
  "occupied_units": 22,
  "total_units": 25,
  "arrears": [
    {
      "invoice_id": "uuid",
      "tenant_name": "Brian Otieno",
      "property_name": "Ananas Gardens",
      "unit_number": "A12",
      "days_late": 6,
      "balance_kes": 19000
    }
  ]
}

```


* **Error codes:** `400` (`invalid_month`), `401` (`unauthorized`), `403` (`forbidden`).

## FCM Devices

### `POST /api/devices/register`

* **Auth:** Bearer JWT (`LANDLORD`, `AGENT`, `CARETAKER`).
* **Request body:**
```json
{
  "fcm_token": "<device_fcm_token>",
  "platform": "ANDROID"
}

```


* **Response body (`200 OK`):**
```json
{
  "registered": true
}

```


* **Error codes:** `400` (`invalid_request`), `401` (`unauthorized`).

```

---

### Progress & Review Summary
* **Completed in this step:** `docs/api-contract.md` `[DONE]`
* **Deliverable 1 status (`[IN PROGRESS]`):**
  * Root files, `backend` skeleton files, `android` skeleton files, `docs/architecture.md`, `docs/security.md`, `docs/api-contract.md` `[DONE]`
  * Remaining in Deliverable 1: `docs/neon-setup.md`, `docs/paystack-setup.md`, `docs/runbook.md` `[PENDING]`
* **Section 2 constraints covered so far:** Specifies every endpoint in Section 5 along with auth rules, payloads, responses, and error codes without embedding secrets.
* **Next file:** `docs/neon-setup.md` (continuing Deliverable 1: Repository skeleton).

```
