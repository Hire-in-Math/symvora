// Local preview: npm run preview, then open http://localhost:8888
// The built-in guide answers, as it does live. Start with AI=1 to try the AI path with a canned reply.
import { createServer } from "node:http"
import { readFile } from "node:fs/promises"
import { extname, join, normalize } from "node:path"
import { fileURLToPath } from "node:url"
import { BadRequest, readRequest } from "../lib/check.mjs"

const root = fileURLToPath(new URL("../public", import.meta.url))
const types = { ".html": "text/html", ".css": "text/css", ".js": "text/javascript", ".json": "application/json", ".svg": "image/svg+xml", ".png": "image/png", ".woff2": "font/woff2", ".webmanifest": "application/manifest+json" }
const canned = {
  urgency: "urgent",
  headline: "See a health worker within a day, sooner if the pain gets worse.",
  causes: [
    { name: "Stomach infection", why: "Fever with stomach pain and vomiting could be an infection in the gut." },
    { name: "Appendicitis", why: "Pain that moves to the lower right side with a fever could be an inflamed appendix." },
  ],
  steps: ["Take small sips of clean water or oral rehydration solution.", "Rest, and don't eat until the vomiting settles.", "Arrange to see a doctor or clinic today or tomorrow."],
  watch: ["Pain that becomes severe or moves to the lower right side", "Blood in vomit or stool", "No urine for 8 hours"],
}
const port = process.env.PORT ?? 8888
createServer(async (req, res) => {
  const send = (status, body) => res.writeHead(status, { "content-type": "application/json" }).end(JSON.stringify(body))
  const url = new URL(req.url, "http://localhost")
  if (req.method === "POST") {
    let raw = ""
    for await (const part of req) raw += part
    if (url.pathname === "/api/report") return send(200, { ok: true })
    try { readRequest(JSON.parse(raw)) } catch (e) { return send(400, { error: e instanceof BadRequest ? e.message : "Bad request" }) }
    return setTimeout(() => send(200, canned), 900)
  }
  if (url.pathname === "/api/check") return send(200, { ai: process.env.AI === "1" })
  try {
    const file = join(root, normalize(url.pathname === "/" ? "/index.html" : url.pathname))
    if (!file.startsWith(root)) throw new Error("outside root")
    const data = await readFile(file)
    res.writeHead(200, { "content-type": types[extname(file)] ?? "application/octet-stream" }).end(data)
  } catch { res.writeHead(404).end("Not found") }
}).listen(port, () => console.log(`http://localhost:${port}`))
