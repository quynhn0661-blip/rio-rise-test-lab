const http = require("node:http");

const PORT = Number(process.env.PORT || 3000);
const balances = new Map();
const processed = new Map();

function send(res, status, body) {
  res.writeHead(status, { "content-type": "application/json; charset=utf-8" });
  res.end(JSON.stringify(body));
}

const server = http.createServer(async (req, res) => {
  if (req.method === "GET" && req.url === "/health") {
    return send(res, 200, { ok: true, service: "rio-rise-test-server" });
  }

  if (req.method === "GET" && req.url.startsWith("/api/wallet/")) {
    const userId = decodeURIComponent(req.url.slice("/api/wallet/".length));
    return send(res, 200, { userId, balance: balances.get(userId) || 0 });
  }

  if (req.method === "POST" && req.url === "/api/test/credit") {
    let raw = "";
    for await (const chunk of req) raw += chunk;
    let body;
    try { body = JSON.parse(raw || "{}"); }
    catch { return send(res, 400, { error: "Invalid JSON" }); }

    const { userId, amount, idempotencyKey } = body;
    if (!userId || !Number.isSafeInteger(amount) || amount <= 0 || !idempotencyKey) {
      return send(res, 400, {
        error: "userId, positive integer amount, and idempotencyKey are required"
      });
    }

    const prior = processed.get(idempotencyKey);
    if (prior) return send(res, 200, { ...prior, duplicate: true });

    const balance = (balances.get(userId) || 0) + amount;
    balances.set(userId, balance);
    const result = { userId, credited: amount, balance, duplicate: false };
    processed.set(idempotencyKey, result);
    return send(res, 200, result);
  }

  return send(res, 404, { error: "Not found" });
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`Rio Rise test server listening on port ${PORT}`);
});
