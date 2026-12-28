// Symvora's built-in guide. It turns answers into an urgency level and advice, with no AI and no internet.
// app/.../data/Engine.kt is the same logic in Kotlin. test/cases.json keeps the two in step.

export const LEVELS = ["self_care", "routine", "urgent", "emergency"]
const higher = (a, b) => (LEVELS.indexOf(b) > LEVELS.indexOf(a) ? b : a)
const has = (list, id) => !list || list.includes(id)
const overlap = (list, chosen) => list.filter((id) => chosen.includes(id)).length

// Phone keyboards often type a curly apostrophe; the patterns use a straight one.
const clean = (text) => text.replaceAll("\u2019", "'")
const NEGATED = /(^|[^a-z])(no|not|without|never|don'?t have|do not have|doesn'?t have|haven'?t had|isn'?t|not having)( any| a| an| really)?( signs? of)?\s*$/i

/** True if the pattern appears and isn't directly ruled out, as in "no chest pain". */
export function mentions(pattern, text) {
  const t = clean(text)
  for (const m of t.matchAll(new RegExp(pattern, "gi"))) if (!NEGATED.test(t.slice(0, m.index))) return true
  return false
}

export const detect = (guide, text) => guide.symptoms.filter((s) => mentions(s.match, text)).map((s) => s.id)
export const redFlags = (flags, text) => flags.emergency.filter((f) => mentions(f.pattern, text)).map((f) => f.label)
export const isCrisis = (flags, text) => new RegExp(flags.crisis, "i").test(clean(text))

const pick = (guide, ids) => guide.symptoms.filter((s) => ids.includes(s.id))

/** The warning signs worth asking about, most serious first. */
export function signsFor(guide, symptomIds) {
  const ids = [...new Set([...guide.everyone, ...pick(guide, symptomIds).flatMap((s) => s.signs)])]
    // Already chosen as symptoms, so don't ask again.
    .filter((id) => !(id === "breath" && symptomIds.includes("breathless")) && !(id === "chest" && symptomIds.includes("chest_pain")))
  return [...ids.filter((id) => guide.signs[id].level === "emergency"), ...ids.filter((id) => guide.signs[id].level !== "emergency")]
}

/** Takes one item from each list in turn, without repeats. */
function interleave(lists, max) {
  const out = []
  for (let i = 0; lists.some((l) => i < l.length); i++)
    for (const l of lists) if (i < l.length && !out.includes(l[i]) && out.length < max) out.push(l[i])
  return out
}

export function assess(guide, input) {
  const { age, symptoms, extras = [], signs = [], duration = null, severity = null, flagged = [] } = input
  const chosen = pick(guide, symptoms)

  let urgency = "self_care"
  const reasons = []
  const raise = (level, because) => { urgency = higher(urgency, level); reasons.push({ level, because }) }
  for (const label of flagged) raise("emergency", `You mentioned ${label}.`)
  for (const id of signs) raise(guide.signs[id].level, `${guide.signs[id].text}.`)
  for (const { level, because, when: w } of guide.rules) {
    if (w.all && overlap(w.all, symptoms) < w.all.length) continue
    if (w.any && !overlap(w.any, symptoms)) continue
    if (w.extras && !overlap(w.extras, extras)) continue
    if (!has(w.ages, age) || !has(w.durations, duration) || !has(w.severity, severity)) continue
    raise(level, because)
  }

  const causes = guide.causes
    .filter((c) => !(c.all && overlap(c.all, symptoms) < c.all.length)
      && !(c.any && overlap(c.any, symptoms) < c.min)
      && !(c.not && overlap(c.not, symptoms))
      && !(c.signs && !overlap(c.signs, signs))
      && has(c.durations, duration))
    .map((c, i) => ({ c, i, score: c.weight + overlap([...(c.all ?? []), ...(c.any ?? [])], symptoms) }))
    .sort((a, b) => b.score - a.score || a.i - b.i)
    .slice(0, 3)
    .map(({ c }) => ({ name: c.name, why: c.why }))

  const fits = (c) => has(c.ages, age) && !c.notAges?.includes(age) && (!c.signs || overlap(c.signs, signs) > 0)
  const tips = chosen.map((s) => s.care.filter((id) => fits(guide.care[id])))
  const first = [...new Set(tips.flat())].filter((id) => guide.care[id].first)
  const rest = interleave(tips, 99).filter((id) => !first.includes(id))
  const level = guide.levels[urgency]
  const steps = urgency === "emergency"
    ? level.steps
    : [...level.steps, ...[...first, ...rest].map((id) => guide.care[id].text)].slice(0, 6)

  const serious = signsFor(guide, symptoms).filter((id) => guide.signs[id].level === "emergency" && !signs.includes(id)).map((id) => guide.signs[id].text)
  const watch = urgency === "emergency" ? [] : urgency === "urgent" ? serious.slice(0, 4) : interleave(chosen.map((s) => s.urgent ?? []), 4)

  return {
    urgency,
    headline: level.headline,
    because: [...new Set(reasons.filter((r) => r.level === urgency).map((r) => r.because))].slice(0, 3),
    causes,
    steps,
    watch,
    sources: [...new Map(chosen.filter((s) => s.source).map((s) => [s.source.url, s.source])).values()].slice(0, 4),
  }
}

/** Adds an AI answer on top of the guide's. The AI can raise the urgency but never lower it. */
export function combine(guideAnswer, ai) {
  if (guideAnswer.urgency === "emergency") return guideAnswer
  const raised = LEVELS.indexOf(ai.urgency) > LEVELS.indexOf(guideAnswer.urgency)
  const same = ai.urgency === guideAnswer.urgency
  return {
    ...guideAnswer,
    urgency: raised ? ai.urgency : guideAnswer.urgency,
    headline: raised || same ? ai.headline : guideAnswer.headline,
    because: raised ? [] : guideAnswer.because,
    causes: ai.causes.length ? ai.causes : guideAnswer.causes,
    steps: raised || same ? (ai.steps.length ? ai.steps : guideAnswer.steps) : guideAnswer.steps,
    watch: ai.watch.length ? ai.watch : guideAnswer.watch,
    ai: true,
  }
}
