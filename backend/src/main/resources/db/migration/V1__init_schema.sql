CREATE TABLE wallets (
    id UUID PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    asset_type VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL,
    balance BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_wallets_user_asset UNIQUE (user_id, asset_type)
);

CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    type VARCHAR(32) NOT NULL,
    description VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE ledger_entries (
    id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL REFERENCES transactions(id),
    wallet_id UUID NOT NULL REFERENCES wallets(id),
    type VARCHAR(16) NOT NULL,
    amount BIGINT NOT NULL,
    counterpart_wallet_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ledger_entries_wallet_created ON ledger_entries (wallet_id, created_at DESC);
CREATE INDEX idx_ledger_entries_transaction ON ledger_entries (transaction_id);

CREATE TABLE idempotency_keys (
    idempotency_key VARCHAR(128) PRIMARY KEY,
    request_hash VARCHAR(64) NOT NULL,
    response_body TEXT,
    status_code INT,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Seed SYSTEM_RESERVE account
INSERT INTO wallets (id, user_id, asset_type, status, balance, created_at, updated_at)
VALUES ('00000000-0000-0000-0000-000000000000', 'SYSTEM', 'BRL', 'ACTIVE', 0, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;
