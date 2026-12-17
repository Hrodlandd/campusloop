ALTER TABLE exchange_requests
    ADD COLUMN IF NOT EXISTS owner_confirmed_closure BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE exchange_requests
    ADD COLUMN IF NOT EXISTS requester_confirmed_closure BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS banned BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE listings
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

DO $$
DECLARE
    constraint_name TEXT;
BEGIN
    FOR constraint_name IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = to_regclass('exchange_requests')
          AND contype = 'c'
          AND pg_get_constraintdef(oid) ILIKE '%status%'
    LOOP
        EXECUTE format('ALTER TABLE exchange_requests DROP CONSTRAINT %I', constraint_name);
    END LOOP;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = to_regclass('exchange_requests')
          AND conname = 'exchange_requests_status_check'
    ) THEN
        ALTER TABLE exchange_requests
            ADD CONSTRAINT exchange_requests_status_check
            CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'COMPLETED'));
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_listings_owner_id ON listings(owner_id);
CREATE INDEX IF NOT EXISTS idx_listings_created_at_visible ON listings(created_at) WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_exchange_requests_listing_status ON exchange_requests(listing_id, status);
CREATE INDEX IF NOT EXISTS idx_exchange_requests_requester_created ON exchange_requests(requester_id, created_at);
CREATE INDEX IF NOT EXISTS idx_chat_messages_request_created ON chat_messages(request_id, created_at);
CREATE INDEX IF NOT EXISTS idx_followed_listings_listing_id ON followed_listings(listing_id);
