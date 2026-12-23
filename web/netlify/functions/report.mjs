import { getStore } from "@netlify/blobs"

const REASONS = ["wrong", "unsafe", "offensive", "other"]

// Reports land in this site's "reports" blob store (Netlify dashboard, Blobs).
export default async (req) => {
  let body
  try {
    body = await req.json()
  } catch {
    return Response.json({ error: "That request could not be read." }, { status: 400 })
  }
  const answer = typeof body?.answer === "string" ? body.answer.slice(0, 4000) : ""
  if (!REASONS.includes(body?.reason) || !answer) {
    return Response.json({ error: "Choose a reason first." }, { status: 400 })
  }
  try {
    const at = new Date().toISOString()
    await getStore("reports").setJSON(`${at}-${crypto.randomUUID().slice(0, 8)}`, { at, reason: body.reason, answer })
    return Response.json({ ok: true })
  } catch (e) {
    console.error("report failed:", e?.name, e?.message)
    return Response.json({ error: "The report did not go through. Try again in a minute." }, { status: 502 })
  }
}

export const config = {
  path: "/api/report",
  method: "POST",
  rateLimit: { windowLimit: 5, windowSize: 60, aggregateBy: ["ip", "domain"] },
}
