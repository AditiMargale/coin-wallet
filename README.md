Virtual Coin Wallet REST API

A Java-based REST API for managing virtual coin wallets. The application supports wallet creation, balance management, credit and debit operations, coin transfers, transaction history, and idempotent requests.

1. Technology Stack

- Java 17+
- Spring Boot 3
- Spring Data JPA
- Hibernate
- PostgreSQL
- Maven
- Flyway Database Migration
- Docker and Docker Compose
- JUnit 5 and Mockito
- Testcontainers

2. Features

- Create wallets for players.
- Retrieve current wallet balance.
- Credit coins to a wallet.
- Debit coins from a wallet.
- Transfer coins between wallets.
- Retrieve paginated transaction history.
- Prevent negative wallet balances.
- Prevent duplicate operations using idempotency keys.
- Support concurrent wallet operations using database locking.
- Maintain an append-only transaction ledger.
- Perform atomic transfers between wallets.

3. Prerequisites

Install the following:

- JDK 17 or higher
- Maven
- Docker Desktop

4. Database Setup

Start PostgreSQL using Docker Compose:

docker compose up -d

Database configuration:

Property| Value
Database| internship_db
Username| postgres
Password| LocalDev@12345
Port| 5432

Flyway automatically executes database migrations when the application starts.

5. Run the Application

Execute:

mvn spring-boot:run

The application runs at:

"http://localhost:8080"

6. API Endpoints

6.1 Create Wallet

POST "/api/v1/wallets"

Request:

{
  "playerId": "player101"
}

Creates a wallet with an initial balance of zero. If the player already has a wallet, the existing wallet is returned.

6.2 Get Wallet Balance

GET "/api/v1/wallets/{playerId}"

Example:

"GET /api/v1/wallets/player101"

Returns the player's current wallet balance.

6.3 Credit Wallet

POST "/api/v1/wallets/{playerId}/credit"

Request:

{
  "amount": 500,
  "reason": "Initial deposit",
  "idempotencyKey": "credit-001"
}

Adds coins to the wallet.

6.4 Debit Wallet

POST "/api/v1/wallets/{playerId}/debit"

Request:

{
  "amount": 100,
  "reason": "Purchase",
  "idempotencyKey": "debit-001"
}

Deducts coins from the wallet. The operation fails if the wallet has insufficient funds.

6.5 Transfer Coins

POST "/api/v1/transfers"

Request:

{
  "fromPlayerId": "player101",
  "toPlayerId": "player202",
  "amount": 150,
  "idempotencyKey": "transfer-001"
}

Transfers coins between two wallets atomically. Both debit and credit ledger entries are created within the same database transaction.

6.6 Get Transaction History

GET "/api/v1/wallets/{playerId}/transactions"

Example:

"GET /api/v1/wallets/player101/transactions?page=0&size=20"

Returns paginated transaction history, newest first. Maximum page size is 100.

7. Error Handling

The API returns appropriate HTTP status codes.

Status| Description
400| Invalid request or validation error
404| Wallet not found
409| Insufficient funds or idempotency conflict

Example error response:

{
  "code": "INSUFFICIENT_FUNDS"
}

8. Design Decisions

8.1 Preventing Double Spending

Pessimistic write locking is used when accessing wallets for credit and debit operations. This ensures that concurrent operations on the same wallet are processed safely.

The database also enforces a constraint that prevents negative wallet balances.

8.2 Idempotency

An idempotency key is stored with a request hash and its original response.

- Repeating the same request with the same key returns the original response.
- Reusing the same key with a different request returns "IDEMPOTENCY_CONFLICT".

8.3 Atomic Transfers

Transfers use a single database transaction. If either side of the transfer fails, the entire operation is rolled back.

Wallets are locked in alphabetical player ID order to reduce the risk of deadlocks during opposite-direction transfers.

8.4 Transaction Ledger

Every successful credit, debit, and transfer side creates a ledger entry.

Ledger entries record the transaction type, amount, balance after the operation, reason, idempotency key, and timestamp.

9. Testing

The project includes:

- Unit tests using JUnit 5 and Mockito.
- PostgreSQL integration tests using Testcontainers.
- Wallet creation tests.
- Credit and debit tests.
- Transfer tests.
- Ledger consistency tests.
- Concurrency testing with 100 parallel debit requests.

Run all tests:

mvn clean test

The concurrency test verifies that 100 simultaneous debit requests of 10 coins against a balance of 500 produce:

- 50 successful debits.
- 50 insufficient-funds failures.
- Final wallet balance of zero.

10. Handling 5,000 Debits Per Second

The current implementation uses PostgreSQL transactions and pessimistic write locking to prevent double spending.

For a workload of approximately 5,000 debit requests per second, I would consider the following improvements:

1. Database Optimization: Use connection pooling and optimize database indexes.
2. Horizontal Scaling: Run multiple application instances behind a load balancer.
3. Hot Wallet Management: Identify frequently accessed wallets and reduce contention where possible.
4. Monitoring: Monitor database locks, transaction latency, connection pool usage, and failed requests.
5. Load Testing: Use performance testing tools to identify bottlenecks before production deployment.

Correctness and prevention of double spending would remain the highest priority. Any optimization must preserve transactional consistency.

11. Future Improvements

- Add authentication and authorization.
- Add monitoring and application metrics.
- Improve performance for high-volume wallet operations.
- Add additional integration and performance tests.
- Add API documentation using OpenAPI/Swagger.