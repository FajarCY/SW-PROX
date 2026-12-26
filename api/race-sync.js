export default async function handler(req, res) {
  const expectedPin = process.env.RACE_PIN || "";
  const providedPin = req.headers["x-race-pin"] || "";
  if (!expectedPin || providedPin !== expectedPin) {
    return res.status(401).json({ error: "PIN panitia salah atau kosong." });
  }

  const baseUrl = (process.env.FIREBASE_DB_URL || "").replace(/\/+$/, "");
  if (!baseUrl) {
    return res.status(500).json({ error: "FIREBASE_DB_URL belum diatur." });
  }

  const rawRoom = String(req.query.room || "PROX-RACE-01");
  const safeRoom = rawRoom.replace(/[^A-Za-z0-9_-]/g, "") || "PROX-RACE-01";
  const targetUrl = `${baseUrl}/boatstopwatch/rooms/${safeRoom}.json`;

  try {
    if (req.method === "GET") {
      const fbRes = await fetch(targetUrl, { method: "GET" });
      const text = await fbRes.text();
      res.status(fbRes.status).setHeader("Content-Type", "application/json");
      return res.send(text || "null");
    }

    if (req.method === "PUT") {
      const body = typeof req.body === "string" ? req.body : JSON.stringify(req.body || {});
      const fbRes = await fetch(targetUrl, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body,
      });
      const text = await fbRes.text();
      res.status(fbRes.status).setHeader("Content-Type", "application/json");
      return res.send(text || "{}");
    }

    return res.status(405).json({ error: "Method tidak diizinkan." });
  } catch {
    return res.status(502).json({ error: "Gagal terhubung ke Firebase." });
  }
}
