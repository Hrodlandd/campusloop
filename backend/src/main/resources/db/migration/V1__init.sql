CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    bio VARCHAR(500),
    profile_image_filename VARCHAR(64),
    role VARCHAR(16) NOT NULL DEFAULT 'USER',
    banned BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE listings (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(5000) NOT NULL,
    category VARCHAR(32) NOT NULL,
    condition VARCHAR(32) NOT NULL,
    transaction_type VARCHAR(16) NOT NULL,
    price NUMERIC(10, 2),
    image_url VARCHAR(2048),
    status VARCHAR(16) NOT NULL DEFAULT 'AVAILABLE',
    owner_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE exchange_requests (
    id BIGSERIAL PRIMARY KEY,
    listing_id BIGINT NOT NULL REFERENCES listings(id),
    requester_id BIGINT NOT NULL REFERENCES users(id),
    message VARCHAR(2000),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    owner_confirmed_closure BOOLEAN NOT NULL DEFAULT FALSE,
    requester_confirmed_closure BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT exchange_requests_status_check
        CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'COMPLETED'))
);

CREATE TABLE chat_messages (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES exchange_requests(id),
    sender_id BIGINT NOT NULL REFERENCES users(id),
    content VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE followed_listings (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    listing_id BIGINT NOT NULL REFERENCES listings(id),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT followed_listings_user_listing_key UNIQUE (user_id, listing_id)
);

CREATE TABLE listing_moderation_history (
    id BIGSERIAL PRIMARY KEY,
    listing_id BIGINT,
    admin_id BIGINT NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    action VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_listings_owner_id ON listings(owner_id);
CREATE INDEX idx_listings_created_at_visible ON listings(created_at) WHERE deleted_at IS NULL;
CREATE INDEX idx_exchange_requests_listing_status ON exchange_requests(listing_id, status);
CREATE INDEX idx_exchange_requests_requester_created ON exchange_requests(requester_id, created_at);
CREATE INDEX idx_chat_messages_request_created ON chat_messages(request_id, created_at);
CREATE INDEX idx_followed_listings_listing_id ON followed_listings(listing_id);
