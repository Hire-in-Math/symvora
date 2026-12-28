// Small helpers for building the page. Text always goes in as text, never as HTML.
import { ICONS } from "./icons.js"

export function h(tag, props = {}, ...children) {
  const el = document.createElement(tag)
  for (const [k, v] of Object.entries(props ?? {})) {
    if (v == null || v === false) continue
    if (k.startsWith("on")) el.addEventListener(k.slice(2), v)
    else if (k === "style") for (const [p, x] of Object.entries(v)) el.style.setProperty(p, x)
    else if (k === "value" || k === "checked") el[k] = v
    else el.setAttribute(k, v === true ? "" : v)
  }
  el.append(...children.flat(9).filter((c) => c != null && c !== false))
  return el
}

export function svg(markup, attrs) {
  const doc = new DOMParser().parseFromString(`<svg xmlns="http://www.w3.org/2000/svg" ${attrs}>${markup}</svg>`, "image/svg+xml")
  return document.importNode(doc.documentElement, true)
}

export const icon = (name) => svg(`<path d="${ICONS[name]}"/>`, 'class="icon" viewBox="0 0 24 24" aria-hidden="true"')
export const button = (props, ...children) => h("button", { type: "button", ...props }, ...children)

/* storage: this browser only, and fine without it */
export const load = (key, fallback) => { try { return JSON.parse(localStorage.getItem(key)) ?? fallback } catch { return fallback } }
export const save = (key, value) => { try { localStorage.setItem(key, JSON.stringify(value)) } catch {} }

export const uid = () => crypto.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`

export function when(at) {
  const days = Math.round((new Date().setHours(0, 0, 0, 0) - new Date(at).setHours(0, 0, 0, 0)) / 864e5)
  const time = new Date(at).toLocaleTimeString(undefined, { hour: "numeric", minute: "2-digit" })
  if (days === 0) return `Today, ${time}`
  if (days === 1) return `Yesterday, ${time}`
  return new Date(at).toLocaleDateString(undefined, { day: "numeric", month: "short", ...(days > 300 && { year: "numeric" }) }) + `, ${time}`
}

/** The person on the wall. Tapping a part opens its symptoms. Android draws the same shapes in BodyMap.kt. */
export function figure(areas, chosen, onpick) {
  const arms = '<path d="M66 112Q50 146 47 198"/><path d="M134 112Q150 146 153 198"/>'
  const legs = '<path d="M85 214V316"/><path d="M115 214V316"/>'
  const feet = '<path d="M84 330H72"/><path d="M116 330H128"/>'
  const torso = "M66 112Q67 96 84 94H116Q133 96 134 112L130 160V212H70V160Z"
  const on = (id) => (chosen(id) ? " on" : "")
  const mouth = areas.some((a) => chosen(a.id)) ? "M91 63q9-8 18 0" : "M92 60h16"
  const el = svg(`
    <defs><clipPath id="torso"><path d="${torso}"/></clipPath></defs>
    <g class="edge"><g stroke-width="28">${arms}</g><g stroke-width="35">${legs}</g><g stroke-width="25">${feet}</g><path d="M100 72V96" stroke-width="29"/><path d="${torso}" stroke-width="7"/><circle cx="100" cy="46" r="34.5"/></g>
    <g data-area="limbs" class="part skin${on("limbs")}"><g stroke-width="21">${arms}</g><g stroke-width="28">${legs}</g></g>
    <g data-area="limbs" class="part shoe" stroke-width="18">${feet}</g>
    <g data-area="throat" class="part skin${on("throat")}"><path d="M100 72V96" stroke-width="22"/></g>
    <g data-area="limbs" class="part shorts"><path d="M85 210V246M115 210V246" stroke-width="30" stroke-linecap="butt"/></g>
    <g clip-path="url(#torso)"><rect data-area="chest" class="part shirt${on("chest")}" x="56" y="88" width="88" height="66"/><rect data-area="belly" class="part shirt${on("belly")}" x="56" y="154" width="88" height="62"/></g>
    <path class="seam" d="M72 154h56"/>
    <g data-area="head"><circle class="part face${on("head")}" cx="100" cy="46" r="31"/><path class="hair" d="M68 46A32 32 0 0 1 132 46Q122 27 100 28T68 46Z"/><circle class="dot" cx="89" cy="47" r="3.5"/><circle class="dot" cx="111" cy="47" r="3.5"/><path class="mouth" d="${mouth}"/></g>`,
    'class="figure" viewBox="22 8 156 340" aria-hidden="true"')
  el.addEventListener("click", (e) => { const id = e.target.closest("[data-area]")?.dataset.area; if (id) onpick(id) })
  return el
}

/** How soon to get care. Drawn in white on the coloured header. */
export function thermometer(fill, labels, current) {
  const x0 = 46, x1 = 390
  const at = (f) => x0 + (x1 - x0) * f
  return h("div", { class: "thermo", "aria-hidden": "true" },
    svg(`<path class="glass" d="M42 12H384a14 14 0 0 1 0 28H42A24 24 0 1 1 42 12Z"/>` +
      [0.25, 0.5, 0.75, 1].map((f) => `<path class="tick" d="M${at(f) - 6} 6v10"/>`).join("") +
      `<circle class="bulb" cx="26" cy="26" r="14"/><path class="mercury" d="M28 26H${at(fill) - 12}"/>`, 'viewBox="-2 -1 402 56"'),
    labels && h("ol", {}, labels.map((l, i) => h("li", { class: i === current ? "on" : null }, l))))
}
