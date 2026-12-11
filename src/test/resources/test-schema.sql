-- H2-compatible schema for the automated tests (no PostgreSQL-only syntax)

DROP TABLE IF EXISTS transfers;
DROP TABLE IF EXISTS recipients;
DROP TABLE IF EXISTS customers;

CREATE TABLE customers (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name  VARCHAR(120) NOT NULL,
    email      VARCHAR(160) NOT NULL UNIQUE,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE recipients (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT       NOT NULL REFERENCES customers(id),
    full_name   VARCHAR(120) NOT NULL,
    account_ref VARCHAR(60)  NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE transfers (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id  BIGINT        NOT NULL REFERENCES customers(id),
    recipient_id BIGINT        NOT NULL REFERENCES recipients(id),
    amount       NUMERIC(12,2) NOT NULL CHECK (amount >= 0),
    fee          NUMERIC(12,2) NOT NULL CHECK (fee >= 0),
    total        NUMERIC(12,2) NOT NULL CHECK (total >= 0),
    status       VARCHAR(10)   NOT NULL DEFAULT 'PENDING'
                 CHECK (status IN ('PENDING','PAID','FAILED','CANCELLED')),
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO customers (full_name, email) VALUES
 ('Tariro Moyo', 'tariro.moyo@example.com'),
 ('Blessing Ncube', 'blessing.ncube@example.com'),
 ('Farai Chikore', 'farai.chikore@example.com');

INSERT INTO recipients (customer_id, full_name, account_ref) VALUES
 (1, 'Rudo Moyo', 'ACC-1001'),
 (1, 'Simba Dube', 'ACC-1002'),
 (2, 'Chipo Ncube', 'ACC-2001'),
 (3, 'Nyasha Chikore', 'ACC-3001');
