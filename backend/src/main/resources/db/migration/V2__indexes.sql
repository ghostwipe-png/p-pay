CREATE INDEX IF NOT EXISTS idx_tenants_mpesa_phone
  ON tenants (mpesa_phone);

CREATE INDEX IF NOT EXISTS idx_tenants_alternate_phones_gin
  ON tenants USING GIN (alternate_phones);

CREATE INDEX IF NOT EXISTS idx_ledger_entries_invoice_id
  ON ledger_entries (invoice_id);

CREATE INDEX IF NOT EXISTS idx_ledger_entries_paystack_reference
  ON ledger_entries (paystack_reference)
  WHERE paystack_reference IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_invoices_status_billing_month
  ON invoices (status, billing_month);

CREATE INDEX IF NOT EXISTS idx_payment_intents_invoice_id
  ON payment_intents (invoice_id);
