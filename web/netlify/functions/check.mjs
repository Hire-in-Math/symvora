import OpenAI from "openai"
import { getStore } from "@netlify/blobs"
import { BadRequest, SYSTEM_PROMPT, readAnswer, readRequest, userMessage } from "../../lib/check.mjs"
import flags from "../../public/data/red-flags.json" with { type: "json" }

// A public endpoint that costs money per call, so it stops for the day at this many checks.
const DAILY_LIMIT = 150
const crisis = new RegExp(flags.crisis, "i")

const fail = (status, error) => Response.json({ error }, { status, headers: { "cache-control": "no-store" } })

/** The key only ever lives on the server: your own DeepSeek key if set, otherwise Netlify's AI Gateway. */
function connect() {
  const key = Netlify.env.get("DEEPSEEK_API_KEY")
  const options = { timeout: 45_000, maxRetries: 1 }
  if (key) {
    return { client: new OpenAI({ ...options, apiKey: key, baseURL: "https://api.deepseek.com" }), model: "deepseek-v4-flash" }
  }
  if (Netlify.env.get("OPENAI_BASE_URL")) {
    return { client: new OpenAI(options), model: "deepseek/deepseek-v4-flash-0731" }
  }
  return null
}

async function underDailyLimit() {
  const store = getStore({ name: "usage", consistency: "strong" })
  const day = new Date().toISOString().slice(0, 10)
  const used = Number(await store.get(day)) || 0
  if (used >= DAILY_LIMIT) return false
  await store.set(day, String(used + 1))
  return true
}

export default async (req) => {
  let input
  try {
    input = readRequest(await req.json())
  } catch (e) {
    return fail(400, e instanceof BadRequest ? e.message : "That request could not be read.")
  }
  // The apps show crisis support themselves and never send these. This is the backstop.
  if (crisis.test(input.symptoms.replaceAll("\u2019", "'"))) return Response.json({ crisis: true })

  const ai = connect()
  if (!ai) return fail(503, "Symptom checks are not switched on yet.")

  try {
    if (!(await underDailyLimit())) return fail(429, "Symvora has reached its limit for today. Try again tomorrow.")
    const reply = await ai.client.chat.completions.create({
      model: ai.model,
      messages: [
        { role: "system", content: SYSTEM_PROMPT },
        { role: "user", content: userMessage(input) },
      ],
      response_format: { type: "json_object" },
      temperature: 0.2,
      max_tokens: 4000,
    })
    return Response.json(readAnswer(reply.choices[0]?.message?.content ?? ""), { headers: { "cache-control": "no-store" } })
  } catch (e) {
    // Never log the symptoms.
    console.error("check failed:", e?.status ?? "", e?.name, e?.message)
    return fail(502, "The check did not go through. Try again in a minute.")
  }
}

export const config = {
  path: "/api/check",
  method: "POST",
  rateLimit: { windowLimit: 8, windowSize: 60, aggregateBy: ["ip", "domain"] },
}
