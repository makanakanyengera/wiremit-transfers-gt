# Wiremit Transfers Service

Graduate Trainee take-home practical — Java 17, Spring Boot 3, PostgreSQL.

A service where customers send money in USD to saved recipients. Wiremit charges 3% of the
amount with a minimum of USD 2.00, and amounts must be between USD 10 and USD 1,000.

## What is in here

```
src/main/java/com/wiremit/transfers/
    TransfersApplication.java   Spring Boot entry point
    FeeCalculator.java          Task 2: the fixed fee calculation
    Transfer.java               Transfer record
    TransferRepository.java     SQL access layer
    TransferController.java     Task 3: the REST API
src/test/java/com/wiremit/transfers/
    FeeCalculatorTest.java      Task 2 tests (the five brief cases plus edge cases)
    TransferApiTest.java        Task 3 API tests, run against in-memory H2
sql/
    schema.sql                  Task 1: three tables, keys and constraints
    sample_data.sql             3 customers, 4 recipients, 11 transfers
    queries.sql                 Task 1: the three required queries
Dockerfile                      Task 4
docker-compose.yml              Task 4
.github/workflows/ci.yml        Task 4: CI on every push
.env.example                    Task 4: environment variables, no real secrets
```

## How to run it locally with VS Code

1. Install the **Extension Pack for Java** (Microsoft) and **Docker** in VS Code.
2. Open the project folder: `File > Open Folder`, then choose the `wiremit` folder.
3. Wait for the Java extensions to finish importing Maven — the status bar shows progress.

**Run the tests** (no database needed):

```bash
mvn test
```

**Run the whole service with Docker** (database included, one command):

```bash
docker compose up --build
```

Then the API is at `http://localhost:8080`.

**Run the service from VS Code** (needs a database running — use `docker compose up db` first):

- Copy `.env.example` to `.env` and fill in the values.
- In VS Code, open `TransfersApplication.java` and click **Run** above `main`.
- Or from the terminal: `mvn spring-boot:run`

## How to check it works

```bash
# health
curl http://localhost:8080/health

# create a transfer (fee 3.00, total 103.00)
curl -X POST http://localhost:8080/transfers \
  -H "Content-Type: application/json" \
  -d '{"customerId":1,"recipientId":1,"amount":100.00}'

# invalid amount -> 400
curl -X POST http://localhost:8080/transfers \
  -H "Content-Type: application/json" \
  -d '{"customerId":1,"recipientId":1,"amount":5.00}'

# get one
curl http://localhost:8080/transfers/1

# cancel it
curl -X PATCH http://localhost:8080/transfers/1/cancel

# list a customer's transfers, optionally filtered
curl "http://localhost:8080/customers/1/transfers?status=PENDING"
```

## The three queries

Run them against the database:

```bash
docker compose exec db psql -U wiremit -d wiremit -f /dev/stdin < sql/queries.sql
```

- **(a)** PENDING transfers older than one hour, with customer and recipient names.
- **(b)** Total amount and total fees per customer for this month, highest first.
- **(c)** Customers who have never sent a transfer.

## Task 2: the fee bug

The original function had four defects:

```python
def calculate_fee(amount):
    fee = amount * 0.3      # wrong: 3% is 0.03, this charges 30%
    if fee < 2:
        fee == 2            # wrong: a comparison, not an assignment, so the minimum never applies
    return round(fee)       # wrong: rounds to whole dollars, losing the cents
                            # missing: no validation of the amount
```

The fixed version is in `FeeCalculator.java`. The five required cases pass:

| Amount | Expected fee | Result |
|---|---|---|
| 10.00 | 2.00 | pass |
| 50.00 | 2.00 | pass |
| 66.67 | 2.00 | pass |
| 100.00 | 3.00 | pass |
| 1000.00 | 30.00 | pass |

The edge is 66.67: 3% is 2.0001, so the percentage beats the minimum by a hair. At 66.66 it is
1.9998, so the minimum applies. Both are tested.

## Where I focused, and why

I put most of my effort into **the backend and the database** (Tasks 1, 2 and 3), because that is
where my strength is and where the brief says a clean, well-validated API with thorough tests earns
the marks. Specifically:

- **Validation is layered.** Bean Validation catches the amount range at the edge, and the
  controller checks that the customer exists and that the recipient belongs to that customer before
  touching the database, so no orphan transfers can be created.
- **Money is not `double` arithmetic.** `FeeCalculator` rounds with `BigDecimal` and `HALF_UP` at
  scale 2, which is the correct convention for currency. Floating-point money is how cents go
  missing.
- **Cancellation is protected by the query, not by a check-then-act race.** `cancelIfPending` updates
  only where `status = 'PENDING'` and reports the rows changed; nothing is cancelled twice, and the
  API returns 409 when nothing changed.

Tasks 4 is complete (Dockerfile, docker-compose, environment variables, CI workflow). Task 5 is the
presentation, which happens on the call.

## Bugs I found while testing, and fixed

1. **The H2 test schema.** PostgreSQL's `SERIAL` is not valid in H2, so the test schema uses
   `BIGINT AUTO_INCREMENT` and runs with `MODE=PostgreSQL`. The tests need no database server.
2. **`getTransfer` returning the wrong status.** The first version returned 200 with `null` for a
   missing transfer instead of 404, because `Optional.map` with a null body produced an empty
   response. Fixed by mapping explicitly to a 404 entity.

## What I would do next with more time

- **Concurrency on the balance, not just the status.** Right now a transfer is created without
  checking that the customer can actually cover the total, because the brief has no balance concept.
  With more time I would add a `customers.balance` column and do the debit and the transfer insert
  in one transaction with `SELECT ... FOR UPDATE`, so a customer cannot spend the same money twice.
- **Idempotency keys on `POST /transfers`.** A retried request today creates a second transfer. An
  `Idempotency-Key` header stored against the transfer would make retries safe.
- **Migrations instead of `schema.sql`.** Flyway or Liquibase, so schema changes are versioned and
  reversible rather than applied from a file.
- **A proper test database in CI.** Tests run on H2 for speed; I would add a job that runs the full
  suite against a real PostgreSQL container, because H2 does not reproduce every PostgreSQL
  behaviour.
- **Structured logging and metrics.** Request logging with a correlation id, and counters for
  transfers created, cancelled and rejected by reason.
- **Task 5 polish.** A short README section with screenshots of the four demonstration steps.

## Assumptions I made

- **Currency is USD throughout**, and money is stored as `NUMERIC(12,2)`.
- **Amounts are validated inclusively**: 10.00 and 1000.00 are both valid.
- **A recipient belongs to exactly one customer** (the brief says so), so `recipients.customer_id` is
  a foreign key and the API rejects a mismatched pair.
- **`PENDING` is the only status a new transfer can have**, and `CANCELLED` is only reachable from
  `PENDING`.
- **"This month" in query (b) means the current calendar month** by `created_at`, using
  `DATE_TRUNC('month', CURRENT_TIMESTAMP)`.
- **Query (b) includes customers with no transfers this month**, showing 0, because the third query
  asks separately about customers who never sent one and the two are more useful together. If you
  would rather it excluded them, change `LEFT JOIN` to `JOIN`.
- **`GET /customers/{id}/transfers` returns an empty list for an unknown customer** rather than 404,
  since no customer lookup is specified for that endpoint.
- **The cancel endpoint is `PATCH`**, as the brief states, and it is idempotent in the sense that a
  second call returns 409 rather than changing anything.
