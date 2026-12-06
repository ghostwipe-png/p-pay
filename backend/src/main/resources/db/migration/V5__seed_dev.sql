INSERT INTO app_users (id, phone_number, full_name, role)
VALUES
  ('11111111-1111-4111-8111-111111111101', '+254712000101', 'Kamau Njoroge', 'LANDLORD'),
  ('11111111-1111-4111-8111-111111111102', '+254712000102', 'Wanjiku Mwangi', 'AGENT'),
  ('11111111-1111-4111-8111-111111111103', '+254712000103', 'Otieno Ochieng', 'CARETAKER')
ON CONFLICT (phone_number) DO NOTHING;

INSERT INTO units (id, property_name, unit_number, monthly_rent_kes, water_rate_per_unit, garbage_fee_kes, is_occupied)
VALUES
  ('22222222-2222-4222-8222-222222222201', 'Thika Grove Apartments', 'A1', 16000, 150, 400, TRUE),
  ('22222222-2222-4222-8222-222222222202', 'Thika Grove Apartments', 'A2', 16000, 150, 400, TRUE),
  ('22222222-2222-4222-8222-222222222203', 'Thika Grove Apartments', 'B1', 22000, 150, 500, FALSE)
ON CONFLICT (property_name, unit_number) DO NOTHING;

INSERT INTO tenants (id, unit_id, full_name, mpesa_phone, alternate_phones, lease_start, is_active)
VALUES
  ('33333333-3333-4333-8333-333333333301', '22222222-2222-4222-8222-222222222201', 'Grace Akinyi', '+254722000201', ARRAY['+254733000201']::TEXT[], DATE '2026-01-01', TRUE),
  ('33333333-3333-4333-8333-333333333302', '22222222-2222-4222-8222-222222222202', 'David Kariuki', '+254722000202', ARRAY[]::TEXT[], DATE '2026-03-01', TRUE)
ON CONFLICT DO NOTHING;
