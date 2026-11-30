# PocketPay

A wallet and P2P payments backend for teenagers, with parent-controlled spending limits.
Built with **Java 17, Spring Boot 3, Spring Security (JWT), Spring Data JPA, MySQL/H2**.

The focus is on the hard parts of a payments system: money must never be created, lost or spent twice.

## Features

- **Double-entry ledger**: every money movement writes one DEBIT and one CREDIT entry of the same amount, so the whole ledger always sums to zero. Wallet balances are a cache that a reconciliation job checks against the ledger.
- **Idempotent transfers**: every transfer needs an `Idempotency-Key` header. Retrying the same request returns the original result instead of charging again. Reusing a key for a different payment returns `409`. A DB unique constraint covers the case where two copies arrive in parallel.
- **No double-spend under concurrency**: wallets are locked with `SELECT ... FOR UPDATE` (pessimistic locking). Locks are always taken in wallet-id order, which prevents deadlocks between opposite transfers (A→B and B→A).
- **Parent controls**: a parent can set a daily limit, a per-payment limit and blocked categories (e.g. GAMING) for each teen, or freeze spending. These checks run after the wallet lock is taken, so parallel requests cannot bypass the daily limit.
- **Wallet top-up via payment-gateway webhook**: the wallet is credited only from a webhook whose **HMAC-SHA256 signature** is verified (constant-time compare). Duplicate webhooks are ignored, amount mismatches are rejected, and a FAILED order can never flip to PAID. A mock gateway is included for local testing.
- **Rate limiting**: a per-user token bucket on transfers (`429 Too Many Requests`).
- **JWT auth** with role-based access (`PARENT` / `TEEN`) and ownership checks, so a parent can only see their own teens.
- Money is stored as `long` paise, never `double`.

## Run

Requirements: Java 17+ and Maven.

```bash
mvn spring-boot:run
```

The app starts on `http://localhost:8080` with an in-memory H2 database, so no setup is needed. The H2 console is at `/h2-console` (JDBC URL `jdbc:h2:mem:pocketpay`, user `sa`).

To use MySQL instead:

```bash
mysql -u root -p -e "CREATE DATABASE pocketpay"
DB_USER=root DB_PASSWORD=yourpass mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

## Tests

```bash
mvn test
```

There are 24 tests, including:
- **Concurrency**: 20 threads spend ₹10 each from a ₹100 wallet at the same moment. Exactly 10 succeed and the balance never goes negative.
- 10 parallel requests with the same idempotency key result in exactly one charge.
- Opposite transfers running in parallel finish without a deadlock.
- Webhook signature forgery and tampering, duplicate delivery, and amount mismatch.
- Daily, per-payment, category and freeze limits.
- Auth and access rules.

## API

| Method | Endpoint | Who | Description |
|---|---|---|---|
| POST | `/api/auth/register` | public | Register a PARENT, or a TEEN with `parentPhone` |
| POST | `/api/auth/login` | public | Get a JWT |
| GET | `/api/wallet` | any | Balance |
| GET | `/api/wallet/statement?page=0&size=20` | any | Passbook-style statement |
| POST | `/api/transfers` | any | P2P transfer (`Idempotency-Key` header required) |
| POST | `/api/topups` | any | Create a top-up order |
| GET | `/api/topups/{orderId}` | owner | Order status |
| POST | `/api/mock-gateway/orders/{orderId}/pay?outcome=SUCCESS` | owner | Simulate a gateway payment |
| POST | `/api/webhooks/payment` | gateway | Signed webhook (`X-PocketPay-Signature`) |
| GET | `/api/parent/teens` | PARENT | Teens with balance, today's spend and controls |
| PUT | `/api/parent/teens/{teenId}/controls` | PARENT | Set limits, blocked categories, freeze |
| GET | `/api/parent/teens/{teenId}/statement` | PARENT | Teen's statement |
| GET | `/api/admin/reconciliation` | any (demo) | Ledger vs balance check |

### Example

```bash
B=localhost:8080/api
# Register a parent and a teen
curl -s -XPOST $B/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Asha","phone":"9811111111","password":"secret123","role":"PARENT"}'
curl -s -XPOST $B/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Riya","phone":"9822222222","password":"secret123","role":"TEEN","parentPhone":"9811111111"}'

TOKEN=<accessToken from the parent's response>

# Top up Rs 1000 through the mock gateway
curl -s -XPOST $B/topups -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"amount":1000}'
curl -s -XPOST $B/mock-gateway/orders/<orderId>/pay -H "Authorization: Bearer $TOKEN"

# Send Rs 300 to the teen (run it twice: the second call returns the same transaction with "replayed": true)
curl -s -XPOST $B/transfers -H "Authorization: Bearer $TOKEN" -H 'Idempotency-Key: pay-001' \
  -H 'Content-Type: application/json' -d '{"toPhone":"9822222222","amount":300,"category":"FRIENDS"}'
```

## Design notes

```
Controller → Service → Repository (JPA)
                │
                ├── TransferService : idempotency → lock wallets (ordered) → controls → balance → ledger
                ├── TopupService    : verify HMAC → lock order → lock wallets → ledger → mark PAID
                └── LedgerService   : the only code that changes a balance; always writes DEBIT + CREDIT
```

**Tables:** `users`, `wallets`, `transactions` (unique on `initiator_user_id + idempotency_key`), `ledger_entries` (append-only), `spend_controls`, `topup_orders`.

**Known limitations:**
- The rate limiter is in-memory, so it works for a single instance. Running several instances would need Redis.
- Schema is created by Hibernate (`ddl-auto=update`). A production setup would use Flyway migrations.
- The reconciliation endpoint is open to any logged-in user for the demo. In production it would be admin-only or a scheduled job.
