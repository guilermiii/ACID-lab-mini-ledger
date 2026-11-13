-- Ensure SYSTEM_RESERVE account is always seeded
INSERT INTO wallets (id, user_id, asset_type, status, balance, created_at, updated_at)
VALUES ('00000000-0000-0000-0000-000000000000', 'SYSTEM', 'BRL', 'ACTIVE', 0, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;
