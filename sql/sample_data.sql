-- Wiremit Transfers Service - sample data
-- 3 customers, 4 recipients, 11 transfers with a mix of statuses and dates

INSERT INTO customers (full_name, email) VALUES
 ('Tariro Moyo',   'tariro.moyo@example.com'),
 ('Blessing Ncube','blessing.ncube@example.com'),
 ('Farai Chikore', 'farai.chikore@example.com');

INSERT INTO recipients (customer_id, full_name, account_ref) VALUES
 (1, 'Rudo Moyo',        'ACC-1001'),
 (1, 'Simba Dube',       'ACC-1002'),
 (2, 'Chipo Ncube',      'ACC-2001'),
 (3, 'Nyasha Chikore',   'ACC-3001');

-- Mixed statuses; some PENDING rows are deliberately older than 1 hour
-- so query (a) has something to return.
INSERT INTO transfers (customer_id, recipient_id, amount, fee, total, status, created_at) VALUES
 (1, 1,   10.00,  2.00,  12.00, 'PENDING',   CURRENT_TIMESTAMP - INTERVAL '5 hours'),
 (1, 2,  100.00,  3.00, 103.00, 'PENDING',   CURRENT_TIMESTAMP - INTERVAL '2 hours'),
 (1, 1,  500.00, 15.00, 515.00, 'PAID',      CURRENT_TIMESTAMP - INTERVAL '40 days'),
 (2, 3,   50.00,  2.00,  52.00, 'PAID',      CURRENT_TIMESTAMP - INTERVAL '12 days'),
 (2, 3,  240.00,  7.20, 247.20, 'FAILED',    CURRENT_TIMESTAMP - INTERVAL '9 days'),
 (2, 3,   75.00,  2.25,  77.25, 'PENDING',   CURRENT_TIMESTAMP - INTERVAL '20 minutes'),
 (3, 4, 1000.00, 30.00,1030.00, 'PAID',      CURRENT_TIMESTAMP - INTERVAL '5 days'),
 (3, 4,   33.33,  2.00,  35.33, 'CANCELLED', CURRENT_TIMESTAMP - INTERVAL '3 days'),
 (1, 2,  999.99, 30.00, 1029.99,'PENDING',   CURRENT_TIMESTAMP - INTERVAL '90 minutes'),
 (3, 4,  120.00,  3.60, 123.60, 'PENDING',   CURRENT_TIMESTAMP - INTERVAL '30 minutes'),
 (2, 3,  300.00,  9.00, 309.00, 'CANCELLED', CURRENT_TIMESTAMP - INTERVAL '60 days');
