export default async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ error: "Gunakan POST." });
  }

  const expectedPin = process.env.RACE_PIN || "";
  const providedPin = req.headers["x-race-pin"] || "";
  if (!expectedPin || providedPin !== expectedPin) {
    return res.status(401).json({ error: "PIN panitia salah atau kosong." });
  }

  const webhookUrl = process.env.DISCORD_WEBHOOK_URL || "";
  if (!webhookUrl) {
    return res.status(500).json({ error: "DISCORD_WEBHOOK_URL belum diatur." });
  }

  try {
    const body = typeof req.body === "string" ? req.body : JSON.stringify(req.body || {});
    const dcRes = await fetch(webhookUrl, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body,
    });
    if (!dcRes.ok) {
      return res.status(dcRes.status).json({ error: `Discord HTTP ${dcRes.status}` });
    }
    return res.status(200).json({ ok: true });
  } catch {
    return res.status(502).json({ error: "Gagal terhubung ke Discord." });
  }
}
