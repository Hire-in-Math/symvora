import test from "node:test"
import assert from "node:assert/strict"
import { readFileSync, writeFileSync } from "node:fs"
import { assess, combine, detect, isCrisis, redFlags, signsFor } from "../public/js/engine.js"

const read = (p) => JSON.parse(readFileSync(new URL(p, import.meta.url)))
const guide = read("../public/data/guide.json")
const flags = read("../public/data/red-flags.json")
const a = (symptoms, more = {}) => assess(guide, { age: "adult", symptoms, duration: "d1", severity: "mild", ...more })

const LEVEL_CASES = [
  ["cold", "self_care", ["runny_nose", "sore_throat"]],
  ["adult fever for a day", "self_care", ["fever"]],
  ["newborn fever", "emergency", ["fever"], { age: "newborn" }],
  ["newborn with a cold", "urgent", ["runny_nose"], { age: "newborn" }],
  ["baby with diarrhea", "urgent", ["diarrhea"], { age: "baby" }],
  ["fever for a week", "urgent", ["fever"], { duration: "d7" }],
  ["fever where malaria is found", "urgent", ["fever"], { signs: ["mosquito"] }],
  ["fever with a stiff neck", "emergency", ["fever"], { signs: ["stiff_neck"] }],
  ["cough for a month", "routine", ["cough"], { duration: "long" }],
  ["cough for two weeks", "self_care", ["cough"], { duration: "w3" }],
  ["coughing blood", "urgent", ["cough"], { signs: ["cough_blood"] }],
  ["possible appendicitis", "emergency", ["stomach_pain"], { signs: ["lower_right"] }],
  ["stomach pain in pregnancy", "urgent", ["stomach_pain"], { extras: ["pregnant"] }],
  ["vomiting for 3 days", "urgent", ["vomiting"], { duration: "d4" }],
  ["diarrhea for 6 days", "self_care", ["diarrhea"], { duration: "d7" }],
  ["diarrhea for 10 days", "urgent", ["diarrhea"], { duration: "w3" }],
  ["diabetes and vomiting", "urgent", ["vomiting"], { extras: ["longterm"] }],
  ["mild headache", "self_care", ["headache"]],
  ["severe headache", "urgent", ["headache"], { severity: "severe" }],
  ["headache with vomiting", "urgent", ["headache", "vomiting"]],
  ["possible stroke", "emergency", ["dizziness"], { signs: ["stroke"] }],
  ["back pain with numb legs", "emergency", ["back_pain"], { signs: ["legs"] }],
  ["urine infection, adult", "routine", ["painful_pee"]],
  ["urine infection, older adult", "urgent", ["painful_pee"], { age: "older" }],
  ["kidney infection", "urgent", ["painful_pee", "fever"]],
  ["fever and rash in a child", "urgent", ["fever", "rash"], { age: "child" }],
  ["chest pain", "emergency", ["chest_pain"]],
  ["trouble breathing", "emergency", ["breathless", "cough"]],
  ["earache for 3 days", "urgent", ["earache"], { age: "child", duration: "d4" }],
  ["heartburn", "self_care", ["heartburn"], { duration: "w3" }],
  ["tired for a month, older", "routine", ["tired"], { age: "older", duration: "long" }],
  ["red flag in the note", "emergency", ["cough"], { flagged: ["chest pain"] }],
  ["sore eye and rash", "self_care", ["red_eye", "rash"]],
  ["four symptoms", "self_care", ["cough", "runny_nose", "body_aches", "tired"], { duration: "d4", severity: "moderate" }],
  ["child with vomiting and diarrhea", "self_care", ["vomiting", "diarrhea"], { age: "child" }],
]

test("gives the right urgency", () => {
  for (const [name, level, symptoms, more] of LEVEL_CASES) assert.equal(a(symptoms, more).urgency, level, name)
})

test("every symptom gives usable advice for every age", () => {
  for (const s of guide.symptoms) for (const { id: age } of guide.ages) for (const { id: duration } of guide.durations) {
    const r = a([s.id], { age, duration })
    assert.ok(r.headline && r.steps.length >= 1 && r.causes.length >= 1, `${s.id} ${age} ${duration}`)
    if (r.urgency !== "emergency") assert.ok(r.watch.length >= 1, `${s.id} ${age} watch`)
    if (r.urgency !== "self_care") assert.ok(r.because.length >= 1, `${s.id} ${age} because`)
  }
})

test("keeps unsafe tips away from children", () => {
  for (const s of guide.symptoms) for (const age of ["newborn", "baby"]) {
    const text = a([s.id], { age, duration: "d1" }).steps.join(" ")
    assert.ok(!/honey|acetaminophen|salty|coffee|plenty of fluids|sips|juice/i.test(text), `${s.id} ${age}: ${text}`)
  }
  assert.ok(!a(["fever"], { signs: ["mosquito"] }).steps.join(" ").match(/^(?!.*Don't take ibuprofen).*ibuprofen/))
})

test("a warning sign never lowers the urgency", () => {
  const order = ["self_care", "routine", "urgent", "emergency"]
  for (const s of guide.symptoms) for (const sign of signsFor(guide, [s.id])) {
    const with_ = a([s.id], { signs: [sign] }).urgency
    assert.ok(order.indexOf(with_) >= order.indexOf(a([s.id]).urgency))
    assert.ok(order.indexOf(with_) >= order.indexOf(guide.signs[sign].level), sign)
  }
})

test("understands symptoms in plain words", () => {
  const d = (t) => detect(guide, t)
  assert.deepEqual(d("My throat hurts and I'm coughing"), ["sore_throat", "cough"])
  assert.deepEqual(d("threw up twice, tummy hurts"), ["stomach_pain", "vomiting"])
  assert.deepEqual(d("it burns when I pee"), ["painful_pee"])
  assert.deepEqual(d("no fever but a headache"), ["headache"])
  assert.deepEqual(d("I don\u2019t have a cough"), [])
  assert.deepEqual(d("pizza"), [])
})

test("red flags ignore what the person rules out", () => {
  assert.deepEqual(redFlags(flags, "cough, no chest pain"), [])
  assert.deepEqual(redFlags(flags, "without any chest pain"), [])
  assert.deepEqual(redFlags(flags, "no fever, chest pain since noon"), ["chest pain"])
  assert.deepEqual(redFlags(flags, "he can\u2019t breathe"), ["trouble breathing"])
  assert.deepEqual(redFlags(flags, "she is not breathing"), ["trouble breathing"])
  assert.ok(isCrisis(flags, "I don\u2019t want to live"))
})

test("spots emergencies in plain words", () => {
  for (const s of ["I have chest pain", "my dad can't breathe", "shortness of breath since morning", "she fainted twice", "coughing up blood", "my tongue is swollen", "snake bite on foot", "slurred speech", "fever and a stiff neck", "pregnant and bleeding"])
    assert.ok(redFlags(flags, s).length, s)
  for (const s of ["runny nose and a mild cough", "headache since yesterday", "stomach pain after eating", "itchy rash on my arm", "my shoes don't fit and my feet hurt", "I can't move my bowels", "I cut myself cooking"])
    assert.ok(!redFlags(flags, s).length && !isCrisis(flags, s), s)
})

test("the AI can raise the urgency but not lower it", () => {
  const ai = (urgency) => ({ urgency, headline: "AI", causes: [], steps: ["x"], watch: [] })
  assert.equal(combine(a(["fever"]), ai("urgent")).urgency, "urgent")
  const kept = combine(a(["fever"], { duration: "d7" }), ai("self_care"))
  assert.equal(kept.urgency, "urgent")
  assert.notEqual(kept.headline, "AI")
  assert.notDeepEqual(kept.steps, ["x"])
  assert.equal(combine(a(["chest_pain"]), ai("self_care")).headline, "Get emergency help now.")
})

// The Android app runs these same cases. Regenerate with: UPDATE=1 npm test
test("matches the saved cases", () => {
  const file = new URL("./cases.json", import.meta.url)
  const cases = LEVEL_CASES.map(([name, , symptoms, more]) => {
    const input = { age: "adult", symptoms, extras: [], signs: [], flagged: [], duration: "d1", severity: "mild", ...more }
    return { name, input, output: assess(guide, input) }
  })
  if (process.env.UPDATE) writeFileSync(file, JSON.stringify(cases, null, 1) + "\n")
  assert.deepEqual(cases, JSON.parse(readFileSync(file)))
})
