CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE app_users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  phone_number TEXT NOT NULL UNIQUE,
  full_name TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('LANDLORD', 'AGENT', 'CARETAKER')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE units (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  property_name TEXT NOT NULL,
  unit_number TEXT NOT NULL,
  monthly_rent_kes INTEGER NOT NULL CHECK (monthly_rent_kes >= 0),
  water_rate_per_unit INTEGER NOT NULL CHECK (water_rate_per_unit >= 0),
  garbage_fee_kes INTEGER NOT NULL CHECK (garbage_fee_kes >= 0),
  is_occupied BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_units_property_unit UNIQUE (property_name, unit_number)
);

CREATE TABLE tenants (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  unit_id UUID NOT NULL REFERENCES units (id) ON DELETE RESTRICT,
  full_name TEXT NOT NULL,
  mpesa_phone TEXT NOT NULL,
  alternate_phones TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
  lease_start DATE NOT NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE invoices (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id UUID NOT NULL REFERENCES tenants (id) ON DELETE RESTRICT,
  billing_month DATE NOT NULL CHECK (billing_month = date_trunc('month', billing_month)::DATE),
  base_rent_kes INTEGER NOT NULL CHECK (base_rent_kes >= 0),
  water_units INTEGER NOT NULL DEFAULT 0 CHECK (water_units >= 0),
  water_amount_kes INTEGER NOT NULL DEFAULT 0 CHECK (water_amount_kes >= 0),
  garbage_fee_kes INTEGER NOT NULL DEFAULT 0 CHECK (garbage_fee_kes >= 0),
  total_due_kes INTEGER GENERATED ALWAYS AS (base_rent_kes + water_amount_kes + garbage_fee_kes) STORED,
  status TEXT NOT NULL DEFAULT 'UNPAID' CHECK (status IN ('UNPAID', 'PARTIAL', 'PAID')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_invoices_tenant_month UNIQUE (tenant_id, billing_month)
);

CREATE TABLE ledger_entries (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  invoice_id UUID NOT NULL REFERENCES invoices (id) ON DELETE RESTRICT,
  entry_type TEXT NOT NULL CHECK (entry_type IN ('CHARGE', 'PAYMENT', 'REVERSAL', 'ADJUSTMENT')),
  amount_kes INTEGER NOT NULL,
  description TEXT NOT NULL,
  paystack_reference TEXT UNIQUE,
  created_by UUID REFERENCES app_users (id) ON DELETE RESTRICT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE processed_webhooks (
  paystack_reference TEXT PRIMARY KEY,
  processed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  raw_payload JSONB NOT NULL
);

CREATE TABLE payment_intents (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  invoice_id UUID NOT NULL REFERENCES invoices (id) ON DELETE RESTRICT,
  tenant_id UUID NOT NULL REFERENCES tenants (id) ON DELETE RESTRICT,
  paystack_reference TEXT NOT NULL UNIQUE,
  authorization_url TEXT NOT NULL,
  expected_amount_kes INTEGER NOT NULL CHECK (expected_amount_kes > 0),
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PAID', 'MISMATCH', 'FAILED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE auth_otps (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  phone_number TEXT NOT NULL,
  otp_hash TEXT NOT NULL,
  expires_at TIMESTAMPTZ NOT NULL,
  consumed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE refresh_tokens (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_users (id) ON DELETE CASCADE,
  token_hash TEXT NOT NULL UNIQUE,
  expires_at TIMESTAMPTZ NOT NULL,
  revoked_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE device_tokens (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_users (id) ON DELETE CASCADE,
  fcm_token TEXT NOT NULL UNIQUE,
  platform TEXT NOT NULL DEFAULT 'ANDROID',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
