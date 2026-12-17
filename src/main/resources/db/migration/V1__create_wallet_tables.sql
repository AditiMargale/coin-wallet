CREATE TABLE wallets (
    id BIGSERIAL PRIMARY KEY,
    player_id VARCHAR(100) NOT NULL UNIQUE,
    balance BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_wallet_balance CHECK (balance >= 0)
);

CREATE TABLE wallet_transactions (
    id BIGSERIAL PRIMARY KEY,
    wallet_id BIGINT NOT NULL,
    transaction_type VARCHAR(20) NOT NULL,
    amount BIGINT NOT NULL,
    balance_after BIGINT NOT NULL,
    reason VARCHAR(255),
    idempotency_key VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_wallet
        FOREIGN KEY (wallet_id) REFERENCES wallets(id),

    CONSTRAINT chk_transaction_amount CHECK (amount > 0)
);

CREATE UNIQUE INDEX idx_wallet_idempotency
ON wallet_transactions(wallet_id, idempotency_key);

CREATE INDEX idx_wallet_transactions_created
ON wallet_transactions(wallet_id, created_at DESC);