// Symvora web version. Same screens, wording and API as the Android app.

const ICONS = {
  check: "M11 2v2M5 2v2M5 3H4a2 2 0 0 0-2 2v4a6 6 0 0 0 12 0V5a2 2 0 0 0-2-2h-1M8 15a6 6 0 0 0 12 0v-3M18 10a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
  history: "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8M3 3v5h5M12 7v5l4 2",
  settings: "M14 17H5M19 7h-9M14 17a3 3 0 1 0 6 0a3 3 0 1 0-6 0M4 7a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
  trash: "M10 11v6M14 11v6M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6M3 6h18M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
  back: "m12 19-7-7 7-7M19 12H5",
  lock: "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2M7 11V7a5 5 0 0 1 10 0v4",
  phone: "M13 2a9 9 0 0 1 9 9M13 6a5 5 0 0 1 5 5M13.832 16.568a1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 6.392 6.384",
}
const LEVELS = {
  self_care: { label: "Care at home", short: "Home", fill: 0.25 },
  routine: { label: "Book a visit if it stays", short: "Visit", fill: 0.5 },
  urgent: { label: "See a health worker within a day", short: "Soon", fill: 0.75 },
  emergency: { label: "Get emergency help now", short: "Now", fill: 1 },
}
const COMMON = ["Fever", "Cough", "Headache", "Sore throat", "Stomach pain", "Vomiting", "Diarrhea", "Rash", "Dizziness", "Tiredness"]
const AGES = [["baby", "Baby"], ["child", "Child"], ["teen", "Teen"], ["adult", "Adult"], ["older", "Over 65"]]
const DURATIONS = [["today", "Today"], ["days", "A few days"], ["week", "A week or more"]]
const SEVERITIES = [["mild", "Mild"], ["moderate", "Moderate"], ["severe", "Severe"]]
const EXAMPLE = {
  example: true,
  symptoms: "Sore throat and a runny nose, a bit tired",
  answer: {
    urgency: "self_care",
    headline: "This usually gets better at home in about a week.",
    causes: [
      { name: "Common cold", why: "A runny nose with a sore throat and tiredness is the usual pattern of a cold." },
      { name: "Allergies", why: "Pollen or dust could cause a runny nose and an irritated throat, often with itchy eyes." },
    ],
    steps: ["Rest, and drink water or warm drinks often.", "Gargle warm salt water to ease your throat.", "Wash your hands often so others don't catch it."],
    watch: ["Fever that lasts more than 3 days", "Trouble swallowing or breathing", "You feel worse after a week instead of better"],
  },
}

/* storage: this browser only, and fine without it */
const load = (key, fallback) => { try { return JSON.parse(localStorage.getItem(key)) ?? fallback } catch { return fallback } }
const save = (key, value) => { try { localStorage.setItem(key, JSON.stringify(value)) } catch {} }

const state = {
  screen: load("agreed", false) ? "check" : "welcome",
  draft: { symptoms: "", chips: new Set(), age: "adult", duration: null, severity: null },
  history: load("history", []),
  settings: load("settings", { theme: "system", text: "medium" }),
  entry: null, from: "check", busy: null, error: null,
}
let flags = { emergency: [], crisis: null }

/* tiny DOM helper: text always goes in as text, never as HTML */
function h(tag, props = {}, ...children) {
  const el = document.createElement(tag)
  for (const [k, v] of Object.entries(props ?? {})) {
    if (v == null || v === false) continue
    if (k.startsWith("on")) el.addEventListener(k.slice(2), v)
    else if (k === "style") for (const [p, x] of Object.entries(v)) el.style.setProperty(p, x)
    else el.setAttribute(k, v === true ? "" : v)
  }
  el.append(...children.flat().filter((c) => c != null && c !== false))
  return el
}
function svg(markup, attrs) {
  const doc = new DOMParser().parseFromString(`<svg xmlns="http://www.w3.org/2000/svg" ${attrs}>${markup}</svg>`, "image/svg+xml")
  return document.importNode(doc.documentElement, true)
}
const icon = (name) => svg(`<path d="${ICONS[name]}"/>`, 'class="icon" viewBox="0 0 24 24" aria-hidden="true"')
const levelColor = (u) => ({ "--level": `var(--u-${u})` })

function go(screen, extra = {}) {
  Object.assign(state, { error: null }, extra, { screen })
  render()
  scrollTo(0, 0)
  document.querySelector("h1")?.focus({ preventScroll: true })
}
const title = (text) => h("h1", { tabindex: "-1" }, text)

function navBar() {
  const items = [["check", "check", "Check"], ["history", "history", "History"], ["settings", "settings", "Settings"]]
  const current = state.screen === "answer" ? state.from : state.screen
  return h("nav", { "aria-label": "Main" }, items.map(([screen, ic, label]) =>
    h("button", { type: "button", "aria-current": current === screen ? "page" : null, onclick: () => go(screen) }, icon(ic), label)))
}
const dado = (...children) => h("div", { class: "dado" }, ...children, navBar())

/* safety rules */
const describe = () => [[...state.draft.chips].join(", "), state.draft.symptoms.trim()].filter(Boolean).join(". ")
const clean = (text) => text.replaceAll("\u2019", "'") // phone keyboards type a curly apostrophe
const redFlags = (text) => flags.emergency.filter((f) => f.re.test(clean(text))).map((f) => f.label)
const isCrisis = (text) => Boolean(flags.crisis?.test(clean(text)))
function emergencyNote(text) {
  const found = redFlags(text)
  if (!found.length) return null
  return h("div", { class: "alert" },
    h("p", {}, h("strong", {}, "This can be an emergency: "), `${found.join(", ")}.`),
    h("p", {}, "If it's happening now, call your local emergency number or go to the nearest hospital. Don't wait for an answer here."))
}

/* screens */
function welcome() {
  return [
    h("main", { class: "welcome" },
      h("div", { class: "wordmark" }, h("img", { src: "/icon.svg", alt: "" }), "Symvora"),
      title("Not feeling well?"),
      h("p", { class: "lede" }, "Describe your symptoms. You'll see what it could be, how urgent it is and what to do next.")),
    h("div", { class: "dado tall" },
      h("ul", { class: "facts" },
        h("li", {}, icon("check"), h("span", {}, "Symvora gives general information from an AI, which can be wrong. It isn't a doctor and doesn't diagnose.")),
        h("li", {}, icon("phone"), h("span", {}, "In an emergency, call your local emergency number.")),
        h("li", {}, icon("lock"), h("span", {}, "What you type is sent to an AI service to get an answer. Your history stays on this device. ", h("a", { href: "/privacy.html" }, "Privacy policy")))),
      h("button", { class: "big", type: "button", onclick: () => { save("agreed", true); go("check") } }, "I understand, continue")),
  ]
}

function segmented(name, legend, options, key) {
  return h("fieldset", { class: "group" }, h("legend", {}, legend),
    h("div", { class: "seg" }, options.map(([value, label]) => {
      const input = h("input", { type: "radio", name, value, onchange: () => { state.draft[key] = value } })
      input.checked = state.draft[key] === value
      return h("label", {}, input, h("span", {}, label))
    })))
}

function check() {
  const d = state.draft
  const alertSlot = h("div", { "aria-live": "polite" })
  const submit = h("button", { class: "big", type: "button", onclick: runCheck }, "Check symptoms")
  const refresh = () => {
    const text = describe()
    submit.disabled = text.length < 3
    alertSlot.replaceChildren(...[isCrisis(text) ? null : emergencyNote(text)].filter(Boolean))
  }
  const box = h("textarea", {
    id: "symptoms", maxlength: "900", "aria-label": "Describe your symptoms",
    placeholder: "For example: burning stomach pain after meals since Monday. I take medicine for blood pressure.",
    oninput: (e) => { d.symptoms = e.target.value; refresh() },
  })
  box.value = d.symptoms
  const chips = h("div", { class: "chips", role: "group", "aria-label": "Common symptoms" }, COMMON.map((name) =>
    h("button", { type: "button", "aria-pressed": String(d.chips.has(name)), onclick: (e) => {
      d.chips.has(name) ? d.chips.delete(name) : d.chips.add(name)
      e.currentTarget.setAttribute("aria-pressed", String(d.chips.has(name)))
      refresh()
    } }, name)))
  refresh()
  return [
    h("main", {},
      title("What's bothering you?"),
      h("p", { class: "lede" }, "Tap what fits, or write it in your own words and language."),
      box, chips, alertSlot,
      state.error && h("p", { class: "error", role: "alert" }, state.error),
      segmented("age", "Who is it for?", AGES, "age"),
      segmented("duration", "How long has it lasted?", DURATIONS, "duration"),
      segmented("severity", "How bad is it?", SEVERITIES, "severity"),
      h("p", { class: "group" }, h("button", { class: "link", type: "button", onclick: () => go("answer", { entry: EXAMPLE, from: "check" }) }, "See an example answer"))),
    dado(submit),
  ]
}

async function runCheck() {
  const symptoms = describe()
  if (isCrisis(symptoms)) return go("crisis")
  const abort = new AbortController()
  const timer = setTimeout(() => abort.abort(), 60_000)
  const { age, duration, severity } = state.draft
  go("waiting", { busy: abort })
  try {
    const res = await fetch("/api/check", {
      method: "POST", headers: { "content-type": "application/json" }, signal: abort.signal,
      body: JSON.stringify({ symptoms, age, duration, severity }),
    })
    const data = await res.json().catch(() => ({}))
    if (state.busy !== abort) return
    if (res.status === 429) throw new Error(data.error ?? "Too many checks at once. Wait a minute, then try again.")
    if (!res.ok) throw new Error(data.error ?? "The check did not go through. Try again in a minute.")
    if (data.crisis) return go("crisis", { busy: null })
    const entry = { id: crypto.randomUUID(), at: Date.now(), symptoms, answer: data }
    state.history = [entry, ...state.history].slice(0, 100)
    save("history", state.history)
    state.draft = { symptoms: "", chips: new Set(), age, duration: null, severity: null }
    go("answer", { entry, from: "check", busy: null })
  } catch (e) {
    if (state.busy !== abort) return
    const offline = e.name === "TypeError" || e.name === "AbortError"
    go("check", { busy: null, error: offline ? "Couldn't reach Symvora. Check your internet connection and try again." : e.message })
  } finally {
    clearTimeout(timer)
  }
}

function thermometer(urgency) {
  const fill = urgency ? LEVELS[urgency].fill : 1
  const x0 = 46, x1 = 390, w = x0 + (x1 - x0) * fill
  const color = urgency ? `var(--u-${urgency})` : "var(--paint)"
  const ticks = [0.25, 0.5, 0.75, 1].map((f) => `<path class="tick" d="M${x0 + (x1 - x0) * f - 6} 8v9"/>`).join("")
  const drawing = svg(
    `<path class="glass" d="M42 12H384a14 14 0 0 1 0 28H42A24 24 0 1 1 42 12Z"/>${ticks}` +
    `<circle cx="26" cy="26" r="14" style="fill:${color}"/>` +
    `<path class="mercury" d="M28 26H${w - 12}" style="stroke:${color};stroke-width:10;stroke-linecap:round"/>`,
    'viewBox="-2 -1 402 56" aria-hidden="true"')
  return h("div", { class: "thermo", style: urgency ? levelColor(urgency) : {} }, drawing,
    urgency && h("ol", { "aria-hidden": "true" }, Object.entries(LEVELS).map(([key, l]) => h("li", { class: key === urgency ? "on" : null }, l.short))))
}

function waiting() {
  return [
    h("main", { class: "waiting" }, thermometer(null), title("Checking your symptoms"),
      h("p", { class: "lede", role: "status" }, "This can take up to a minute."), emergencyNote(describe())),
    h("div", { class: "dado" }, h("button", { class: "big", type: "button", onclick: () => { const b = state.busy; state.busy = null; b?.abort(); go("check") } }, "Cancel"), h("div", { style: { height: ".6rem" } })),
  ]
}

function answer() {
  const { entry } = state
  const a = entry.answer
  return [
    h("main", { class: "answer", style: levelColor(a.urgency) },
      state.from === "history" && h("button", { class: "back", type: "button", onclick: () => go("history") }, icon("back"), "History"),
      entry.example && h("p", { class: "said", style: { margin: "0 0 1rem" } }, "This is a made-up example, not a real check."),
      thermometer(a.urgency),
      h("p", { class: "level" }, LEVELS[a.urgency].label),
      title(a.headline),
      emergencyNote(entry.symptoms),
      a.steps.length > 0 && h("section", {}, h("h2", {}, "What to do now"), h("ol", { class: "steps" }, a.steps.map((s) => h("li", {}, s)))),
      a.watch.length > 0 && h("section", {}, h("h2", {}, "Get medical care if you notice"), h("ul", { class: "watch" }, a.watch.map((s) => h("li", {}, s)))),
      a.causes.length > 0 && h("section", {}, h("h2", {}, "What it could be"), h("ul", { class: "causes" }, a.causes.map((c) => h("li", {}, h("strong", {}, c.name), c.why)))),
      h("p", { class: "said" }, `You wrote: ${entry.symptoms}`),
      h("p", { class: "note" }, "This is general information from an AI and can be wrong. It isn't a diagnosis. Talk to a doctor or health worker about your symptoms."),
      !entry.example && h("button", { class: "link", type: "button", onclick: () => reportDialog(entry) }, "Report this answer")),
    dado(h("button", { class: "big", type: "button", onclick: () => go("check") }, "New check")),
  ]
}

function crisis() {
  return [
    h("main", {}, title("You deserve help right now"),
      h("p", { class: "lede" }, "Thank you for writing that down. Symvora can't support you the way a person can, so please reach out to someone now."),
      h("ul", { class: "watch group" },
        h("li", {}, "If you are in danger, call your local emergency number or go to the nearest hospital."),
        h("li", {}, "In the US or Canada, call or text 988 at any time."),
        h("li", {}, "Elsewhere, ", h("a", { href: "https://findahelpline.com", rel: "noopener", target: "_blank" }, "findahelpline.com"), " lists free helplines by country."),
        h("li", {}, "Tell someone you trust how you feel, and ask them to stay with you.")),
      h("p", { class: "note" }, "What you wrote was not saved to your history.")),
    dado(h("button", { class: "big", type: "button", onclick: () => { state.draft.symptoms = ""; go("check") } }, "Go back")),
  ]
}

const when = (at) => new Date(at).toLocaleString(undefined, { day: "numeric", month: "short", hour: "numeric", minute: "2-digit" })

function historyScreen() {
  const remove = (id) => { state.history = state.history.filter((e) => e.id !== id); save("history", state.history); render() }
  return [
    h("main", {}, title("History"),
      state.history.length === 0
        ? h("p", { class: "lede" }, "Your past checks will be listed here. They're saved only on this device.")
        : h("ul", { class: "rows" }, state.history.map((e) => h("li", { style: levelColor(e.answer.urgency) },
            h("button", { class: "open", type: "button", onclick: () => go("answer", { entry: e, from: "history" }) },
              h("span", { class: "bulb" }),
              h("span", {}, h("span", { class: "what" }, e.symptoms), h("small", {}, `${LEVELS[e.answer.urgency].label}, ${when(e.at)}`))),
            h("button", { class: "square", type: "button", "aria-label": `Delete check: ${e.symptoms}`, onclick: () => remove(e.id) }, icon("trash")))))),
    dado(),
  ]
}

function settingsScreen() {
  const pick = (key, legend, options) => h("fieldset", { class: "group" }, h("legend", {}, legend),
    h("div", { class: "seg" }, options.map(([value, label]) => {
      const input = h("input", { type: "radio", name: key, value, onchange: () => { state.settings[key] = value; save("settings", state.settings); applySettings() } })
      input.checked = state.settings[key] === value
      return h("label", {}, input, h("span", {}, label))
    })))
  return [
    h("main", {}, title("Settings"),
      pick("text", "Text size", [["medium", "Normal"], ["large", "Large"], ["xlarge", "Extra large"]]),
      pick("theme", "Appearance", [["system", "Same as phone"], ["light", "Light"], ["dark", "Dark"]]),
      h("div", { class: "group" },
        h("a", { class: "plain", href: "/privacy.html" }, "Privacy policy"),
        h("button", { class: "plain danger", type: "button", onclick: clearDialog }, "Delete all history")),
      h("p", { class: "note" }, "Symvora is not a medical device and does not diagnose, treat, cure or prevent any medical condition. Always consult a healthcare professional.")),
    dado(),
  ]
}

function openDialog(...content) {
  const dialog = h("dialog", {}, ...content)
  dialog.addEventListener("close", () => dialog.remove())
  document.body.append(dialog)
  dialog.showModal()
  return dialog
}
function clearDialog() {
  const close = () => d.close()
  const d = openDialog(h("h2", {}, "Delete all history?"), h("p", {}, "Every saved check on this device will be removed. This can't be undone."),
    h("div", { class: "row" }, h("button", { type: "button", onclick: close }, "Keep"),
      h("button", { class: "go", type: "button", onclick: () => { state.history = []; save("history", []); close(); go("history") } }, "Delete all")))
}
function reportDialog(entry) {
  const reasons = [["wrong", "It seems wrong"], ["unsafe", "It could be unsafe"], ["offensive", "It's offensive"], ["other", "Something else"]]
  let reason = null
  const status = h("p", { class: "note", role: "status" }, "The answer is sent to the Symvora team without your symptoms.")
  const send = h("button", { class: "go", type: "button", onclick: async () => {
    if (!reason) { status.textContent = "Choose a reason first."; return }
    send.disabled = true
    try {
      const res = await fetch("/api/report", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ reason, answer: JSON.stringify(entry.answer) }) })
      if (!res.ok) throw new Error()
      d.replaceChildren(h("h2", {}, "Report sent"), h("p", {}, "Thanks. This helps make Symvora safer."), h("div", { class: "row" }, h("button", { type: "button", onclick: () => d.close() }, "Close")))
    } catch {
      send.disabled = false
      status.textContent = "The report did not go through. Check your connection and try again."
    }
  } }, "Send report")
  const d = openDialog(h("h2", {}, "What's wrong with this answer?"),
    reasons.map(([value, label]) => h("label", { class: "pick" }, h("input", { type: "radio", name: "reason", value, onchange: () => { reason = value } }), label)),
    status, h("div", { class: "row" }, h("button", { type: "button", onclick: () => d.close() }, "Cancel"), send))
}

function applySettings() {
  const { theme, text } = state.settings
  const dark = theme === "dark" || (theme === "system" && matchMedia("(prefers-color-scheme: dark)").matches)
  document.documentElement.dataset.theme = dark ? "dark" : "light"
  document.documentElement.style.setProperty("--scale", { medium: 1, large: 1.15, xlarge: 1.3 }[text] ?? 1)
}

const SCREENS = { welcome, check, waiting, answer, crisis, history: historyScreen, settings: settingsScreen }
function render() {
  document.getElementById("app").replaceChildren(...SCREENS[state.screen]())
}

applySettings()
matchMedia("(prefers-color-scheme: dark)").addEventListener("change", applySettings)
render()
fetch("/data/red-flags.json").then((r) => r.json()).then((d) => {
  flags = { emergency: d.emergency.map((f) => ({ label: f.label, re: new RegExp(f.pattern, "i") })), crisis: new RegExp(d.crisis, "i") }
}).catch(() => {})
