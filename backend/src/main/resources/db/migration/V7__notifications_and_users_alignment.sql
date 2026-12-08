CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. Align notifications columns and relax legacy NOT NULL constraints for app notifications
ALTER TABLE notifications
  ADD COLUMN IF NOT EXISTS recipient_user_id UUID REFERENCES app_users (id) ON DELETE SET NULL,
  ADD COLUMN IF NOT EXISTS title TEXT,
  ADD COLUMN IF NOT EXISTS body TEXT;

ALTER TABLE notifications
  ALTER COLUMN tenant_id DROP NOT NULL,
  ALTER COLUMN escalation_day DROP NOT NULL,
  ALTER COLUMN billing_month DROP NOT NULL,
  ALTER COLUMN recipient_phone DROP NOT NULL,
  ALTER COLUMN message_body DROP NOT NULL;

UPDATE notifications
SET body = message_body
WHERE body IS NULL AND message_body IS NOT NULL;

UPDATE notifications
SET title = COALESCE(title, 'Notification')
WHERE title IS NULL;

CREATE INDEX IF NOT EXISTS idx_notifications_recipient_user_id
  ON notifications (recipient_user_id);

-- 2. Align app_users and provide a writable `users` view for queries expecting `users`
ALTER TABLE app_users
  ADD COLUMN IF NOT EXISTS email TEXT,
  ADD COLUMN IF NOT EXISTS phone_e164 TEXT,
  ADD COLUMN IF NOT EXISTS fcm_token TEXT,
  ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE,
  ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT now();

UPDATE app_users
SET phone_e164 = phone_number
WHERE phone_e164 IS NULL AND phone_number IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_app_users_email_lower
  ON app_users (lower(email))
  WHERE email IS NOT NULL;

CREATE OR REPLACE VIEW users AS
SELECT
  id,
  COALESCE(phone_e164, phone_number) AS phone_e164,
  phone_number,
  email,
  full_name,
  role,
  fcm_token,
  is_active,
  created_at,
  updated_at
FROM app_users;

CREATE OR REPLACE RULE users_insert AS
ON INSERT TO users
DO INSTEAD
INSERT INTO app_users (id, phone_number, phone_e164, email, full_name, role, fcm_token, is_active, created_at, updated_at)
VALUES (
  COALESCE(NEW.id, gen_random_uuid()),
  COALESCE(NEW.phone_number, NEW.phone_e164),
  COALESCE(NEW.phone_e164, NEW.phone_number),
  NEW.email,
  COALESCE(NEW.full_name, ''),
  COALESCE(NEW.role, 'LANDLORD'),
  NEW.fcm_token,
  COALESCE(NEW.is_active, TRUE),
  COALESCE(NEW.created_at, now()),
  COALESCE(NEW.updated_at, now())
)
RETURNING
  id,
  COALESCE(phone_e164, phone_number) AS phone_e164,
  phone_number,
  email,
  full_name,
  role,
  fcm_token,
  is_active,
  created_at,
  updated_at;

-- 3. Align units, leases, and invoices columns used by arrears queries
ALTER TABLE units
  ADD COLUMN IF NOT EXISTS code TEXT;

UPDATE units
SET code = unit_number
WHERE code IS NULL AND unit_number IS NOT NULL;

ALTER TABLE leases
  ADD COLUMN IF NOT EXISTS status TEXT NOT NULL DEFAULT 'ACTIVE';

UPDATE leases
SET status = CASE WHEN is_active THEN 'ACTIVE' ELSE 'INACTIVE' END
WHERE status IS NULL;

ALTER TABLE invoices
  ADD COLUMN IF NOT EXISTS lease_id UUID REFERENCES leases (id) ON DELETE RESTRICT,
  ADD COLUMN IF NOT EXISTS due_date DATE;

UPDATE invoices
SET due_date = (billing_month + INTERVAL '1 month - 1 day')::DATE
WHERE due_date IS NULL AND billing_month IS NOT NULL;
