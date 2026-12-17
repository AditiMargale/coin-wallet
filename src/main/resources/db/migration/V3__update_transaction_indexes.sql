DROP INDEX IF EXISTS idx_wallet_idempotency;

CREATE INDEX IF NOT EXISTS idx_wallet_transactions_wallet_created
ON wallet_transactions(wallet_id, created_at DESC, id DESC);