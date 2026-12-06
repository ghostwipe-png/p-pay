CREATE TABLE notifications (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id UUID NOT NULL REFERENCES tenants (id) ON DELETE RESTRICT,
  invoice_id UUID REFERENCES invoices (id) ON DELETE SET NULL,
  escalation_day INTEGER NOT NULL CHECK (escalation_day IN (3, 7, 10)),
  billing_month DATE NOT NULL CHECK (billing_month = date_trunc('month', billing_month)::DATE),
  channel TEXT NOT NULL DEFAULT 'SMS_WHATSAPP_LOG',
  recipient_phone TEXT NOT NULL,
  message_body TEXT NOT NULL,
  delivery_status TEXT NOT NULL DEFAULT 'SENT' CHECK (delivery_status IN ('SENT', 'FAILED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_notifications_tenant_month_day UNIQUE (tenant_id, billing_month, escalation_day)
);

CREATE INDEX IF NOT EXISTS idx_notifications_billing_month_day
  ON notifications (billing_month, escalation_day);
