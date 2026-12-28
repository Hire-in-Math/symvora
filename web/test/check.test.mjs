import test from "node:test"
import assert from "node:assert/strict"
import { BadRequest, readAnswer, readRequest, userMessage } from "../lib/check.mjs"

test("rejects empty and oversized descriptions", () => {
  assert.throws(() => readRequest({ symptoms: "  " }), BadRequest)
  assert.throws(() => readRequest(null), BadRequest)
  assert.throws(() => readRequest({ symptoms: "a".repeat(1001) }), BadRequest)
})

test("ignores unknown options", () => {
  const r = readRequest({ symptoms: "cough", age: "constructor", severity: "mild" })
  assert.equal(r.age, null)
  assert.equal(userMessage(r), "How bad: mild\nDescription: cough")
})

test("cleans a model answer", () => {
  const a = readAnswer('```json\n{"urgency":"routine","headline":" See  a doctor ","causes":[{"name":"Cold","why":"x"},{}],"steps":["Rest",3],"watch":null}\n```')
  assert.deepEqual(a, { urgency: "routine", headline: "See a doctor", causes: [{ name: "Cold", why: "x" }], steps: ["Rest"], watch: [] })
})

test("refuses answers without a valid urgency", () => {
  assert.throws(() => readAnswer('{"urgency":"fine","headline":"x"}'))
  assert.throws(() => readAnswer("Sorry, no."))
})

test("passes the new choices on to the AI", () => {
  const r = readRequest({ symptoms: "cough", age: "newborn", duration: "w3", extras: ["longterm", "nope"] })
  assert.equal(userMessage(r), "Patient: a baby under 3 months\nAlso: a long-term illness\nHow long: 1 to 3 weeks\nDescription: cough")
})
