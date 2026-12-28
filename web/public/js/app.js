// Symvora web version. Same screens, wording and guide as the Android app.
import { LEVELS, assess, combine, detect, isCrisis, redFlags, signsFor } from "./engine.js"
import { button, figure, h, icon, load, save, svg, thermometer, uid, when } from "./ui.js"

const FILL = { self_care: 0.25, routine: 0.5, urgent: 0.75, emergency: 1 }
const FEELINGS = [["better", "Better"], ["same", "The same"], ["worse", "Worse"]]
const app = document.getElementById("app")
let guide, flags

const newDraft = () => ({ symptoms: [], note: "", signs: [], duration: null, severity: null, ...load("person", { age: "adult", extras: [] }) })
const state = {
  agreed: load("agreed", false),
  settings: { theme: "system", text: "medium", ai: true, ...load("settings", {}) },
  draft: null, history: [], ai: false, query: "", sheet: null, busy: null,
}

/* ---------- history, including entries saved by the first version ---------- */
function readHistory() {
  const list = load("history", [])
  return (Array.isArray(list) ? list : []).flatMap((e) => {
    if (!e?.id || !LEVELS.includes(e.answer?.urgency)) return []
    const answer = { because: [], causes: [], steps: [], watch: [], sources: [], ...e.answer }
    return [{ done: [], updates: [], ...e, text: e.text ?? String(e.symptoms ?? ""), title: e.title || e.text || String(e.symptoms ?? ""), note: e.note ?? "", answer }]
  })
}
const store = (list) => { state.history = list; save("history", list) }
const patch = (id, change) => store(state.history.map((e) => (e.id === id ? { ...e, ...change } : e)))

/* ---------- moving between screens: every screen has an address, so Back works ---------- */
const route = () => { const [name, ...rest] = location.hash.replace(/^#\/?/, "").split("/"); return { name: name || "home", id: rest.join("/") } }
let depth = history.state?.depth ?? 0
let direction = ""
function go(path, { replace = false } = {}) {
  direction = replace ? "" : "forward"
  if (!replace) depth++
  history[replace ? "replaceState" : "pushState"]({ depth }, "", `#/${path}`)
  show()
}
function back(fallback = "") { if (depth > 0) history.back(); else go(fallback, { replace: true }) }
addEventListener("popstate", () => {
  const next = history.state?.depth ?? 0
  if (state.sheet) state.sheet = null
  direction = next < depth ? "backward" : "forward"
  depth = next
  show()
})

const TABS = [["home", "check", "Check"], ["guides", "book", "Guides"], ["history", "history", "History"], ["settings", "settings", "Settings"]]
const FLOW = ["who", "signs", "details"]

function show() {
  let { name, id } = route()
  if (!state.agreed) name = "welcome"
  else if (FLOW.includes(name) && !hasSomething()) return go("", { replace: true })
  else if (name === "waiting" && !state.busy) return go("", { replace: true })
  else if (!SCREENS[name]) return go("", { replace: true })
  if (name !== "waiting" && state.busy) { state.busy.abort(); state.busy = null }
  const screen = SCREENS[name](id)
  if (!screen) return go("", { replace: true })
  app.replaceChildren(h("div", { class: `screen ${direction} s-${name}` }, screen))
  direction = ""
  document.title = name === "home" ? "Symvora" : `${app.querySelector("h1")?.textContent ?? "Symvora"} | Symvora`
  app.querySelector("h1")?.focus({ preventScroll: true })
}

/** Redraws the same screen in place, keeping scroll position and focus. */
function refresh() {
  const old = app.querySelector(".scroll")
  const top = old?.scrollTop ?? 0
  const focus = document.activeElement?.dataset?.k
  const { name, id } = route()
  app.querySelector(".screen").replaceChildren(...[SCREENS[state.agreed ? name : "welcome"](id)].flat().filter(Boolean))
  const now = app.querySelector(".scroll")
  if (now) now.scrollTop = top
  if (focus) app.querySelector(`[data-k="${CSS.escape(focus)}"]`)?.focus({ preventScroll: true })
}

/* ---------- shared pieces ---------- */
const title = (text) => h("h1", { tabindex: "-1" }, text)
const names = (ids) => ids.map((id) => guide.symptoms.find((s) => s.id === id)?.name).filter(Boolean)
const sentence = (list) => list.map((t, i) => (i ? t.toLowerCase() : t)).join(", ")
const describe = (d) => [sentence(names(d.symptoms)), d.note].filter(Boolean).join(". ")
const hasSomething = () => state.draft.symptoms.length > 0 || state.draft.note.length > 2
const nameOf = (list, id) => list.find((x) => x.id === id)?.name
const toggle = (list, id) => (list.includes(id) ? list.filter((x) => x !== id) : [...list, id])
function edit(change) {
  Object.assign(state.draft, change)
  try { sessionStorage.setItem("draft", JSON.stringify(state.draft)) } catch {}
}

const tabs = (current) => h("nav", { class: "tabs", "aria-label": "Main" }, TABS.map(([name, ic, label]) =>
  button({ "aria-current": current === name ? "page" : null, onclick: () => go(name === "home" ? "" : name) }, icon(ic), label)))
const band = (...children) => h("div", { class: "band" }, children)
const main = (...children) => h("main", { class: "scroll" }, h("div", { class: "page" }, children))
const topBar = (step, fallback = "") => h("header", { class: "bar" },
  button({ class: "round", "aria-label": "Back", onclick: () => back(fallback) }, icon("back")),
  step ? h("div", { class: "progress", role: "img", "aria-label": `Step ${step} of 3` }, [1, 2, 3].map((n) => h("i", { class: n <= step ? "on" : null }))) : h("span", { class: "grow" }),
  step ? button({ class: "text", onclick: () => { edit(newDraft()); go("", { replace: true }) } }, "Cancel") : null)

function options(name, list, chosen, onchoose, { many = false } = {}) {
  return h("div", { class: "options", role: many ? "group" : "radiogroup" }, list.map(({ id, name: label, hint }) => {
    const on = many ? chosen.includes(id) : chosen === id
    return h("label", { class: `option${on ? " on" : ""}` },
      h("input", { type: many ? "checkbox" : "radio", name, checked: on, "data-k": `${name}-${id}`, onchange: () => { onchoose(id); refresh() } }),
      h("span", { class: "mark" }, icon("tick")), h("span", {}, label, hint && h("small", {}, hint)))
  }))
}

function emergencyNote(text) {
  const found = redFlags(flags, text)
  return found.length ? h("div", { class: "alert", role: "alert" }, h("strong", {}, `This can be an emergency: ${found.join(", ")}. `),
    "If it's happening now, call your local emergency number or go to the nearest hospital.") : null
}

function sheet(label, close, ...children) {
  const el = h("div", { class: "sheet-wrap" },
    h("div", { class: "shade", onclick: close }),
    h("div", { class: "sheet", role: "dialog", "aria-modal": "true", "aria-label": label, onkeydown: (e) => {
      if (e.key === "Escape") return close()
      if (e.key !== "Tab") return
      const items = [...el.querySelectorAll("button:not([disabled]),input,a")]
      const edge = e.shiftKey ? items[0] : items.at(-1)
      if (document.activeElement === edge) { e.preventDefault(); (e.shiftKey ? items.at(-1) : items[0]).focus() }
    } }, children))
  return el
}

/* ---------- welcome ---------- */
function welcome() {
  return [
    h("main", { class: "scroll hello" },
      h("div", { class: "page" },
        h("div", { class: "wordmark" }, h("img", { src: "/icon.svg", alt: "" }), "Symvora"),
        title("Feeling unwell? Start here."),
        h("p", { class: "lede" }, "Tap where it hurts and answer a few questions. You'll see how soon to get care, what it could be and what to do now."))),
    h("div", { class: "band tall" },
      h("ul", { class: "facts" },
        h("li", {}, icon("shield"), "Advice is based on NHS and WHO guidance. It isn't a diagnosis and doesn't replace a doctor."),
        h("li", {}, icon("phone"), "In an emergency, call your local emergency number."),
        h("li", {}, icon("lock"), h("span", {}, "Your history stays on this device. ", h("a", { href: "/privacy.html" }, "Privacy policy")))),
      button({ class: "big", onclick: () => { state.agreed = true; save("agreed", true); go("", { replace: true }) } }, "I understand, start")),
  ]
}

/* ---------- home: the person on the wall ---------- */
function home() {
  const d = state.draft
  const inArea = (id) => guide.symptoms.filter((s) => s.areas.includes(id))
  const count = (id) => inArea(id).filter((s) => d.symptoms.includes(s.id)).length
  const open = (id) => { state.sheet = { area: id }; refresh(); app.querySelector(".sheet button, .sheet input")?.focus() }
  const label = (id) => button({ class: `area${count(id) ? " on" : ""}`, "data-k": `area-${id}`, onclick: () => open(id) }, guide.areas.find((a) => a.id === id).short, count(id) > 0 && h("b", {}, count(id)))
  const last = state.history[0]
  const ask = last && !hasSomething() && Date.now() - last.at > 3 * 36e5 && Date.now() - last.at < 14 * 864e5 && !last.updates.some((u) => Date.now() - u.at < 20 * 36e5)
  return [
    h("main", { class: "scroll wall" },
      h("div", { class: "page" },
        title("Where does it hurt?"),
        button({ class: "find", "data-k": "find", onclick: () => { state.sheet = { search: true }; state.query = ""; refresh(); app.querySelector(".sheet input")?.focus() } }, icon("search"), "Or type it in your own words"),
        ask && h("section", { class: "ask" }, h("p", {}, h("strong", {}, "How is it now? "), last.title), feelings(last))),
      h("div", { class: "scene" },
        h("div", { class: "side" }, ["head", "chest", "limbs", "whole"].map(label)),
        figure(guide.areas, (id) => id !== "whole" && id !== "skin" && count(id) > 0, open),
        h("div", { class: "side right" }, ["throat", "belly", "skin"].map(label)))),
    hasSomething() && h("section", { class: "tray", "aria-label": "Chosen symptoms" },
      h("div", { class: "picked" },
        d.symptoms.map((id) => button({ class: "chip", "aria-label": `Remove ${names([id])}`, onclick: () => { edit({ symptoms: toggle(d.symptoms, id) }); refresh() } }, names([id]), icon("close"))),
        d.note && button({ class: "chip", "aria-label": "Remove your note", onclick: () => { edit({ note: "" }); refresh() } }, h("span", { class: "cut" }, `"${d.note}"`), icon("close"))),
      emergencyNote(d.note),
      button({ class: "big solid", "data-k": "go", onclick: () => go("who") }, "Continue")),
    tabs("home"),
    state.sheet?.area && areaSheet(state.sheet.area, inArea(state.sheet.area)),
    state.sheet?.search && searchSheet(),
  ]
}
const closeSheet = () => { state.sheet = null; refresh(); app.querySelector('[data-k="go"], [data-k="find"]')?.focus() }
const symptomRow = (s) => {
  const on = state.draft.symptoms.includes(s.id)
  return button({ class: `row${on ? " on" : ""}`, "aria-pressed": String(on), "data-k": `s-${s.id}`, onclick: () => { edit({ symptoms: toggle(state.draft.symptoms, s.id) }); refresh() } }, h("span", { class: "mark" }, icon("tick")), s.name)
}
function areaSheet(id, list) {
  return sheet(nameOf(guide.areas, id), closeSheet,
    h("h2", {}, nameOf(guide.areas, id)), h("div", { class: "rows" }, list.map(symptomRow)),
    button({ class: "big solid", "data-k": "done", onclick: closeSheet }, "Done"))
}
function searchSheet() {
  const results = h("div", { class: "rows results" })
  const update = () => {
    const q = state.query.trim()
    const found = q.length < 2 ? [] : detect(guide, q)
    const list = q.length < 2 ? guide.symptoms.filter((s) => ["fever", "cough", "headache", "sore_throat", "stomach_pain", "tired"].includes(s.id))
      : guide.symptoms.filter((s) => found.includes(s.id) || s.name.toLowerCase().includes(q.toLowerCase()))
    results.replaceChildren(...[emergencyNote(q), h("p", { class: "hint" }, q.length < 2 ? "Common symptoms" : list.length ? "Tap what matches" : "No match in the guide. You can still add your words."), ...list.map(symptomRow)].filter(Boolean))
    add.hidden = q.length < 3
  }
  const add = button({ class: "big solid", onclick: () => {
    const q = state.query.trim()
    if (isCrisis(flags, q)) { state.sheet = null; return go("crisis") }
    edit({ note: [state.draft.note, q].filter(Boolean).join(". ").slice(0, 600), symptoms: [...new Set([...state.draft.symptoms, ...detect(guide, q)])] })
    closeSheet()
  } }, "Add what I wrote")
  const input = h("input", { type: "text", value: state.query, maxlength: "300", placeholder: "For example: my throat hurts", "aria-label": "Describe your symptoms", autocomplete: "off", enterkeyhint: "done", "data-k": "q",
    oninput: (e) => { state.query = e.target.value; update() }, onkeydown: (e) => { if (e.key === "Enter" && !add.hidden) { e.preventDefault(); add.click() } } })
  update()
  return sheet("Describe your symptoms", closeSheet, h("div", { class: "field" }, icon("search"), input, button({ class: "round", "aria-label": "Close", onclick: closeSheet }, icon("close"))), results, add)
}

/* ---------- the three questions ---------- */
function who() {
  const d = state.draft
  const grown = d.age === "teen" || d.age === "adult"
  return [topBar(1), main(title("Who is this for?"),
    options("age", guide.ages, d.age, (age) => edit({ age, extras: d.extras.filter((x) => x !== "pregnant" || age === "teen" || age === "adult") })),
    h("h2", {}, "Does any of this apply?"), h("p", { class: "lede" }, "Skip it if not."),
    options("extras", guide.extras.filter((x) => x.id !== "pregnant" || grown), d.extras, (id) => edit({ extras: toggle(d.extras, id) }), { many: true })),
  band(button({ class: "big", onclick: () => { save("person", { age: d.age, extras: d.extras }); edit({ signs: [] }); go("signs") } }, "Continue"))]
}

function signs() {
  const d = state.draft
  const list = signsFor(guide, d.symptoms).map((id) => ({ id, name: guide.signs[id].text }))
  const serious = d.signs.some((id) => guide.signs[id].level === "emergency")
  return [topBar(2), main(title("Is any of this happening now?"), h("p", { class: "lede" }, "These signs can't wait. Tap all that fit."),
    options("signs", list, d.signs, (id) => edit({ signs: toggle(d.signs, id) }), { many: true })),
  band(button({ class: "big", "data-k": "next", onclick: () => (serious ? finish() : go("details")) }, serious ? "See what to do now" : d.signs.length ? "Continue" : "None of these"))]
}

function details() {
  const d = state.draft
  const alertSlot = h("div", { "aria-live": "polite" }, emergencyNote(d.note))
  return [topBar(3), main(title("A little more detail"),
    h("h2", {}, "How long has it lasted?"), options("duration", guide.durations, d.duration, (duration) => edit({ duration })),
    h("h2", {}, "How bad is it?"), options("severity", guide.severities, d.severity, (severity) => edit({ severity })),
    h("h2", {}, "Anything else?"),
    h("textarea", { rows: "3", maxlength: "600", value: d.note, "data-k": "note", "aria-label": "Anything else", placeholder: "Medicines, allergies, or what makes it better or worse",
      oninput: (e) => { edit({ note: e.target.value }); alertSlot.replaceChildren(...[emergencyNote(d.note)].filter(Boolean)) } }), alertSlot),
  band(button({ class: "big", disabled: !d.duration || !d.severity, onclick: finish }, "See my answer"))]
}

/* ---------- working out the answer ---------- */
async function finish() {
  const d = { ...state.draft, note: state.draft.note.trim() }
  if (isCrisis(flags, d.note)) return go("crisis")
  const known = [...new Set([...d.symptoms, ...detect(guide, d.note)])]
  const input = { age: d.age, extras: d.extras, symptoms: known, signs: d.signs, duration: d.duration, severity: d.severity, flagged: redFlags(flags, d.note) }
  let answer = assess(guide, input)
  if (state.ai && state.settings.ai && answer.urgency !== "emergency") {
    const abort = new AbortController()
    state.busy = abort
    go("waiting", { replace: true })
    const extra = await askAI(d, input, abort)
    if (state.busy !== abort) return // Cancelled, or left the screen.
    state.busy = null
    if (extra?.crisis) return go("crisis", { replace: true })
    if (extra) answer = combine(answer, extra)
  }
  const entry = { id: uid(), at: Date.now(), text: describe(d), title: sentence(names(d.symptoms)) || d.note, note: d.note, input, answer, done: [], updates: [] }
  store([entry, ...state.history].slice(0, 100))
  edit(newDraft())
  go(`answer/${entry.id}`, { replace: true })
}

async function askAI(d, input, abort) {
  const timer = setTimeout(() => abort.abort(), 55_000)
  try {
    const signs = input.signs.map((id) => guide.signs[id].text)
    const symptoms = [describe(d), signs.length ? `Warning signs: ${signs.join("; ")}` : ""].filter(Boolean).join(". ").slice(0, 1000)
    const res = await fetch("/api/check", { method: "POST", signal: abort.signal, headers: { "content-type": "application/json" },
      body: JSON.stringify({ symptoms, age: d.age, extras: d.extras, duration: d.duration, severity: d.severity }) })
    if (!res.ok) return null
    const data = await res.json()
    return data.crisis || LEVELS.includes(data.urgency) ? data : null
  } catch { return null } finally { clearTimeout(timer) } // Any failure falls back to the guide.
}

function waiting() {
  return [main(h("div", { class: "wait" }, thermometer(1)), title("Checking with the AI"), h("p", { class: "lede", role: "status" }, "This can take up to a minute. If it doesn't answer, you'll get the guide's advice.")),
    band(button({ class: "big", onclick: () => go("", { replace: true }) }, "Cancel"))]
}

/* ---------- answer ---------- */
function answer(id) {
  const entry = state.history.find((e) => e.id === id)
  if (!entry) return null
  const a = entry.answer
  const level = guide.levels[a.urgency]
  const facts = [nameOf(guide.ages, entry.input?.age), nameOf(guide.durations, entry.input?.duration), nameOf(guide.severities, entry.input?.severity)].filter(Boolean)
  return [
    h("main", { class: "scroll", style: { "--level": `var(--l-${a.urgency})` } },
      h("header", { class: "result" }, h("div", { class: "page" },
        h("div", { class: "result-bar" }, button({ class: "round", "aria-label": "Back", onclick: () => back() }, icon("back")), h("span", {}, level.label)),
        title(a.headline),
        thermometer(FILL[a.urgency], LEVELS.map((l) => guide.levels[l].short), LEVELS.indexOf(a.urgency)),
        a.because.length > 0 && h("ul", { class: "because" }, a.because.map((b) => h("li", {}, b))))),
      h("div", { class: "page" },
        a.steps.length > 0 && h("section", {}, h("h2", {}, "What to do now"), h("div", { class: "options plan" }, a.steps.map((step, i) => {
          const on = entry.done.includes(i)
          return h("label", { class: `option${on ? " on" : ""}` }, h("input", { type: "checkbox", checked: on, "data-k": `step-${i}`, onchange: () => { patch(id, { done: toggle(entry.done, i) }); refresh() } }), h("span", { class: "mark" }, icon("tick")), h("span", {}, step))
        }))),
        a.watch.length > 0 && h("section", { class: "watch" }, h("h2", {}, a.urgency === "urgent" ? "Get emergency help if you notice" : "Get care within a day if you notice"), h("ul", {}, a.watch.map((w) => h("li", {}, w)))),
        a.causes.length > 0 && h("section", {}, h("h2", {}, "What it could be"), a.causes.map((c) => h("details", { class: "cause" }, h("summary", {}, c.name, icon("next")), h("p", {}, c.why)))),
        h("section", { class: "track" }, h("h2", {}, "How is it now?"), feelings(entry),
          entry.updates.length > 0 && h("ul", { class: "log" }, entry.updates.map((u) => h("li", { class: u.feeling }, icon(u.feeling), h("b", {}, FEELINGS.find(([f]) => f === u.feeling)?.[1]), h("span", {}, when(u.at)))))),
        h("section", { class: "said" }, h("h2", {}, "What you told us"), h("p", {}, entry.title), entry.note && entry.note !== entry.title && h("p", {}, `"${entry.note}"`), facts.length > 0 && h("p", { class: "lede" }, facts.join(", ")),
          button({ class: "line", onclick: () => summarySheet(entry) }, icon("share"), "Show this to a health worker"),
          button({ class: "line", onclick: () => reportSheet(entry) }, icon("alert"), "Report a problem with this answer")),
        h("p", { class: "note" }, a.ai ? "Written with an AI, checked against Symvora's built-in guide. " : "From Symvora's built-in guide. ", "This is general information, not a diagnosis, and it can be wrong. Talk to a doctor or health worker.",
          a.sources.length > 0 && [" Based on ", a.sources.map((s, i) => [i > 0 && ", ", h("a", { href: s.url, target: "_blank", rel: "noopener" }, s.name)]), "."]))),
    band(button({ class: "big", onclick: () => go("", { replace: true }) }, "Done")),
  ]
}

function feelings(entry) {
  const latest = entry.updates[0]?.feeling
  return h("div", { class: "feelings" }, FEELINGS.map(([id, label]) => button({ class: `feel ${id}`, "data-k": `${id}-${entry.id}`, onclick: () => {
    patch(entry.id, { updates: [{ at: Date.now(), feeling: id }, ...entry.updates].slice(0, 30) })
    refresh()
    if (id === "worse") worseSheet(entry)
  } }, icon(id), label)), latest === "better" && route().name === "answer" && h("p", { class: "lede" }, "Good to hear. Keep going until you're fully well."))
}

/** A sheet on top of any screen, for things that aren't part of the address. */
function popup(label, ...children) {
  const before = document.activeElement
  const close = () => { el.remove(); before?.focus?.() }
  const el = sheet(label, close, children.map((c) => (typeof c === "function" ? c(close) : c)))
  app.querySelector(".screen").append(el)
  el.querySelector("button, input")?.focus()
  return el
}
const worseSheet = (entry) => popup("Feeling worse",
  h("h2", {}, "Sorry it's getting worse"), h("p", {}, "Getting worse is a reason to see a doctor or health worker, today if you can. Check again to see if anything has become urgent."),
  (close) => button({ class: "big solid", onclick: () => { close(); edit({ ...newDraft(), symptoms: entry.input?.symptoms ?? [], age: entry.input?.age ?? "adult", extras: entry.input?.extras ?? [] }); go(entry.input?.symptoms?.length ? "signs" : "") } }, "Check again"),
  (close) => button({ class: "big ghost", onclick: close }, "Not now"))

function summarySheet(entry) {
  const { input: i, answer: a } = entry
  const rows = [["When", when(entry.at)], ["Symptoms", entry.title], ["Their words", entry.note === entry.title ? "" : entry.note], ["Person", [nameOf(guide.ages, i?.age), ...(i?.extras ?? []).map((x) => nameOf(guide.extras, x))].filter(Boolean).join(", ")],
    ["How long", nameOf(guide.durations, i?.duration)], ["How bad", nameOf(guide.severities, i?.severity)], ["Warning signs", i ? i.signs.map((s) => guide.signs[s].text).join("; ") || "None chosen" : ""],
    ["Since then", entry.updates.map((u) => `${FEELINGS.find(([f]) => f === u.feeling)[1]} (${when(u.at)})`).join(", ")], ["Symvora's level", guide.levels[a.urgency].label]].filter(([, v]) => v)
  const text = `Symvora summary\n${rows.map(([k, v]) => `${k}: ${v}`).join("\n")}\nSelf-reported. Not a diagnosis.`
  popup("Summary for a health worker", h("h2", {}, "For your health worker"), h("dl", { class: "summary" }, rows.map(([k, v]) => [h("dt", {}, k), h("dd", {}, v)])),
    () => { const b = button({ class: "big solid", onclick: async () => {
      try { if (navigator.share) await navigator.share({ title: "Symvora summary", text }); else { await navigator.clipboard.writeText(text); b.textContent = "Copied" } } catch (e) { if (e.name !== "AbortError") b.textContent = "Couldn't share. Show this screen instead." }
    } }, navigator.share ? "Share" : "Copy"); return b },
    (close) => button({ class: "big ghost", onclick: close }, "Close"))
}

function reportSheet(entry) {
  let reason = null
  const status = h("p", { class: "lede", role: "status" }, "The answer is sent to the Symvora team without your symptoms.")
  const el = popup("Report a problem", h("h2", {}, "What's wrong with this answer?"),
    h("div", { class: "options" }, [["wrong", "It seems wrong"], ["unsafe", "It could be unsafe"], ["offensive", "It's offensive"], ["other", "Something else"]].map(([value, label]) =>
      h("label", { class: "option" }, h("input", { type: "radio", name: "reason", onchange: (e) => { reason = value; el.querySelectorAll(".option").forEach((o) => o.classList.toggle("on", o.contains(e.target))) } }), h("span", { class: "mark" }, icon("tick")), h("span", {}, label)))),
    status,
    (close) => { const b = button({ class: "big solid", onclick: async () => {
      if (b.dataset.sent) return close()
      if (!reason) { status.textContent = "Choose a reason first."; return }
      b.disabled = true
      try {
        const res = await fetch("/api/report", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ reason, answer: JSON.stringify(entry.answer) }) })
        if (!res.ok) throw new Error()
        status.textContent = "Report sent. Thanks, this helps make Symvora safer."
        b.dataset.sent = "1"; b.textContent = "Close"; el.querySelector(".options").remove()
      } catch { status.textContent = "The report did not go through. Check your connection and try again." }
      b.disabled = false
    } }, "Send report"); return b },
    (close) => button({ class: "big ghost", onclick: close }, "Cancel"))
}

/* ---------- guides ---------- */
const guided = () => guide.symptoms.filter((s) => !s.alarm)
function guides() {
  return [main(title("Guides"), h("p", { class: "lede" }, "What helps at home, and when to get care. They work without internet."),
    guide.areas.map((area) => {
      const list = guided().filter((s) => s.areas[0] === area.id)
      return list.length > 0 && h("section", {}, h("h2", {}, area.name), h("div", { class: "rows" }, list.map((s) => button({ class: "row link", onclick: () => go(`guide/${s.id}`) }, s.name, icon("next")))))
    })), tabs("guides")]
}
function guidePage(id) {
  const s = guided().find((x) => x.id === id)
  if (!s) return null
  const age = "adult"
  const tips = s.care.map((c) => guide.care[c]).filter((c) => !c.signs && (!c.ages || c.ages.includes(age)) && !c.notAges?.includes(age)).map((c) => c.text)
  const urgentSigns = s.signs.filter((x) => guide.signs[x].level === "urgent").map((x) => guide.signs[x].text)
  const now = [...guide.everyone, ...s.signs.filter((x) => guide.signs[x].level === "emergency")].map((x) => guide.signs[x].text)
  const block = (level, heading, list) => h("section", { class: "when", style: { "--level": `var(--l-${level})` } }, h("h2", {}, heading), h("ul", {}, list.map((t) => h("li", {}, t))))
  return [topBar(null, "guides"), main(title(s.name), h("p", { class: "lede" }, s.usual),
    block("self_care", "At home", tips), block("routine", "Book a visit if", s.visit), block("urgent", "Get care within a day if", [...new Set([...s.urgent, ...urgentSigns])]), block("emergency", "Get emergency help now if", now),
    h("p", { class: "note" }, "This page is for adults. For a child, someone pregnant or someone with a long-term illness, use Check.", s.source && [" Based on ", h("a", { href: s.source.url, target: "_blank", rel: "noopener" }, s.source.name), "."])),
  band(button({ class: "big", onclick: () => { edit({ ...newDraft(), symptoms: [id] }); go("who") } }, `Check my ${s.name.toLowerCase()}`))]
}

/* ---------- history ---------- */
function historyScreen() {
  return [main(title("History"), state.history.length === 0
    ? h("p", { class: "lede" }, "Your checks will be listed here, so you can track how you feel and show a health worker. They're saved only on this device.")
    : h("div", { class: "rows" }, state.history.map((e) => h("div", { class: "past", style: { "--level": `var(--l-${e.answer.urgency})` } },
        button({ class: "row", onclick: () => go(`answer/${e.id}`) }, h("i", { class: "dot" }), h("span", {}, h("b", {}, e.title), h("small", {}, when(e.at)), h("small", {}, guide.levels[e.answer.urgency].label, e.updates[0] && `, now ${FEELINGS.find(([f]) => f === e.updates[0].feeling)[1].toLowerCase()}`))),
        button({ class: "round", "aria-label": `Delete: ${e.title}`, onclick: () => remove(e) }, icon("trash")))))), tabs("history")]
}
function remove(entry) {
  const before = state.history
  store(before.filter((e) => e.id !== entry.id))
  refresh()
  toast("Check deleted", "Undo", () => { store(before); if (route().name === "history") refresh() })
}
function toast(text, action, run) {
  app.querySelector(".toast")?.remove()
  const el = h("div", { class: "toast", role: "status" }, text, button({ onclick: () => { el.remove(); run() } }, action))
  app.append(el)
  setTimeout(() => el.remove(), 6000)
}

/* ---------- settings ---------- */
let installPrompt = null
addEventListener("beforeinstallprompt", (e) => { e.preventDefault(); installPrompt = e; if (route().name === "settings" && state.agreed) refresh() })
const standalone = () => matchMedia("(display-mode: standalone)").matches || navigator.standalone
function settings() {
  const pick = (key, legend, list) => h("fieldset", {}, h("legend", {}, legend), h("div", { class: "seg" }, list.map(([value, label]) =>
    h("label", {}, h("input", { type: "radio", name: key, checked: state.settings[key] === value, onchange: () => change({ [key]: value }) }), h("span", {}, label)))))
  const change = (c) => { Object.assign(state.settings, c); save("settings", state.settings); applySettings() }
  const iphone = /iPhone|iPad/.test(navigator.userAgent)
  return [main(title("Settings"),
    pick("text", "Text size", [["medium", "Normal"], ["large", "Large"], ["xlarge", "Extra large"]]),
    pick("theme", "Appearance", [["system", "Same as phone"], ["light", "Light"], ["dark", "Dark"]]),
    h("label", { class: "switch" }, h("span", {}, h("b", {}, "Use AI for more detail"), h("small", {}, state.ai ? "Sends what you type to an AI service. The built-in guide always sets the lowest safe level." : "Not available right now. The built-in guide answers on this device, and nothing you type is sent.")),
      h("input", { type: "checkbox", role: "switch", checked: state.ai && state.settings.ai, disabled: !state.ai, onchange: (e) => change({ ai: e.target.checked }) }), h("i", {})),
    !standalone() && (installPrompt ? button({ class: "line", onclick: async () => { const p = installPrompt; installPrompt = null; await p.prompt(); refresh() } }, icon("install"), "Install Symvora on this device")
      : iphone && h("p", { class: "line" }, icon("install"), h("span", {}, "To install: tap Share in Safari, then Add to Home Screen."))),
    h("a", { class: "line", href: "/privacy.html" }, icon("lock"), "Privacy policy"),
    button({ class: "line danger", onclick: () => popup("Delete all history", h("h2", {}, "Delete all history?"), h("p", {}, "Every saved check on this device will be removed. This can't be undone."),
      (close) => button({ class: "big danger", onclick: () => { store([]); close(); go("history") } }, "Delete all"), (close) => button({ class: "big ghost", onclick: close }, "Keep")) }, icon("trash"), "Delete all history"),
    h("p", { class: "note" }, "Symvora is not a medical device and does not diagnose, treat, cure or prevent any medical condition. Always consult a healthcare professional.")), tabs("settings")]
}
function applySettings() {
  const { theme, text } = state.settings
  const dark = theme === "dark" || (theme === "system" && matchMedia("(prefers-color-scheme: dark)").matches)
  document.documentElement.dataset.theme = dark ? "dark" : "light"
  document.documentElement.style.setProperty("--scale", { medium: 1, large: 1.15, xlarge: 1.3 }[text] ?? 1)
}

/* ---------- crisis ---------- */
function crisis() {
  edit({ note: "" })
  return [main(title("You deserve help right now"), h("p", { class: "lede" }, "Thank you for writing that down. Symvora can't support you the way a person can, so please reach out to someone now."),
    h("ul", { class: "plain" },
      h("li", {}, "If you are in danger, call your local emergency number or go to the nearest hospital."),
      h("li", {}, "In the US or Canada, call or text 988 at any time."),
      h("li", {}, "Elsewhere, ", h("a", { href: "https://findahelpline.com", rel: "noopener", target: "_blank" }, "findahelpline.com"), " lists free helplines by country."),
      h("li", {}, "Tell someone you trust how you feel, and ask them to stay with you.")),
    h("p", { class: "note" }, "What you wrote was not saved or sent.")),
  band(button({ class: "big", onclick: () => go("", { replace: true }) }, "Go back"))]
}

const SCREENS = { welcome, home, who, signs, details, waiting, answer, guides, guide: guidePage, history: historyScreen, settings, crisis }

/* ---------- start ---------- */
async function start() {
  applySettings()
  matchMedia("(prefers-color-scheme: dark)").addEventListener("change", applySettings)
  try {
    [guide, flags] = await Promise.all(["/data/guide.json", "/data/red-flags.json"].map(async (u) => { const r = await fetch(u); if (!r.ok) throw new Error(u); return r.json() }))
  } catch {
    // Without the guide there are no safety checks, so don't pretend to work.
    app.replaceChildren(h("main", { class: "scroll" }, h("div", { class: "page" }, title("Symvora couldn't load"), h("p", { class: "lede" }, "Check your internet connection and try again."), button({ class: "big solid", onclick: () => location.reload() }, "Try again"))))
    return
  }
  state.history = readHistory()
  state.draft = newDraft()
  try { Object.assign(state.draft, JSON.parse(sessionStorage.getItem("draft")) ?? {}) } catch {}
  if (!history.state) history.replaceState({ depth: 0 }, "")
  show()
  fetch("/api/check").then((r) => (r.ok ? r.json() : null)).then((r) => { state.ai = r?.ai === true }).catch(() => {})
  navigator.serviceWorker?.register("/sw.js").catch(() => {})
}
start()
