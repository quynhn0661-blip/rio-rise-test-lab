# Rio Rise Test Server

A minimal local-only prototype API for the Rio Rise Test Lab.

## Requirements
- Node.js 20 or newer

## Run
```bash
cd server
npm start
```

The server listens on port 3000 by default.

## Endpoints
- `GET /health` — health check
- `GET /api/wallet/:userId` — read an in-memory test balance
- `POST /api/test/credit` — add test credits

Example request:

```json
{
  "userId": "test-user-1",
  "amount": 100,
  "idempotencyKey": "payroll-test-001"
}
```

Repeated requests with the same idempotency key are not credited twice while this process is running.

## Important limitations
This is a development scaffold only. Data is held in memory and resets when the server restarts. It is not production-ready and does not connect to Rio Rise, Novabits, or any real game account or currency. Before multi-user or production testing, replace the in-memory maps with a transactional database and enforce unique idempotency keys at the database level.
