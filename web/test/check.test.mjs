import test from "node:test"
import assert from "node:assert/strict"
import { readFileSync } from "node:fs"
import { BadRequest, readAnswer, readRequest, userMessage } from "../lib/check.mjs"

const flags = JSON.parse(readFileSync(new URL("../public/data/red-flags.json", import.meta.url)))
const hits = (s) => flags.emergency.filter((f) => new RegExp(f.pattern, "i").test(s)).map((f) => f.label)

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

test("spots emergencies", () => {
  for (const s of ["I have chest pain", "my dad can't breathe", "shortness of breath since morning", "she fainted twice", "coughing up blood", "my tongue is swollen", "snake bite on foot", "slurred speech", "fever and a stiff neck", "pregnant and bleeding"])
    assert.ok(hits(s).length, s)
})

test("stays quiet for everyday symptoms", () => {
  for (const s of ["runny nose and a mild cough", "headache since yesterday", "stomach pain after eating", "sore throat, tired", "itchy rash on my arm", "my shoes don't fit and my feet hurt"])
    assert.deepEqual(hits(s), [], s)
})

test("spots a crisis", () => {
  const c = new RegExp(flags.crisis, "i")
  assert.ok(c.test("I want to die"))
  assert.ok(!c.test("I cut myself cooking"))
})
