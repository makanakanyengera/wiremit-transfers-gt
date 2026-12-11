-- Wiremit Transfers Service - schema
-- Task 1: customers, recipients, transfers

CREATE TABLE customers (
    id         SERIAL PRIMARY KEY,
    full_name  VARCHAR(120) NOT NULL,
    email      VARCHAR(160) NOT NULL UNIQUE,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE recipients (
    id          SERIAL PRIMARY KEY,
    customer_id INTEGER      NOT NULL REFERENCES customers(id) ON DELETE CASCADE,
    full_name   VARCHAR(120) NOT NULL,
    account_ref VARCHAR(60)  NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_recipients_customer ON recipients(customer_id);

CREATE TABLE transfers (
    id           SERIAL PRIMARY KEY,
    customer_id  INTEGER       NOT NULL REFERENCES customers(id) ON DELETE CASCADE,
    recipient_id INTEGER       NOT NULL REFERENCES recipients(id) ON DELETE CASCADE,
    amount       NUMERIC(12,2) NOT NULL CHECK (amount >= 0),
    fee          NUMERIC(12,2) NOT NULL CHECK (fee >= 0),
    total        NUMERIC(12,2) NOT NULL CHECK (total >= 0),
    status       VARCHAR(10)   NOT NULL DEFAULT 'PENDING'
                 CHECK (status IN ('PENDING','PAID','FAILED','CANCELLED')),
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_transfers_customer ON transfers(customer_id);
CREATE INDEX idx_transfers_status   ON transfers(status, created_at);
