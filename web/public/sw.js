// Keeps Symvora working without internet. The network is tried first, so updates show up straight away.
const CACHE = "symvora-3"
const FILES = ["/", "/app.css", "/js/app.js", "/js/ui.js", "/js/icons.js", "/js/engine.js", "/data/guide.json", "/data/red-flags.json", "/privacy.html", "/icon.svg", "/icon-192.png", "/manifest.webmanifest",
  "/fonts/latin-400.woff2", "/fonts/latin-600.woff2", "/fonts/latin-800.woff2"]
self.addEventListener("install", (e) => e.waitUntil(caches.open(CACHE).then((c) => c.addAll(FILES)).then(() => self.skipWaiting())))
self.addEventListener("activate", (e) => e.waitUntil(caches.keys().then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k)))).then(() => self.clients.claim())))
self.addEventListener("fetch", (e) => {
  const url = new URL(e.request.url)
  if (e.request.method !== "GET" || url.origin !== location.origin || url.pathname.startsWith("/api/")) return
  e.respondWith((async () => {
    const cache = await caches.open(CACHE)
    try {
      const res = await fetch(e.request, { signal: AbortSignal.timeout(4000) })
      if (res.ok) cache.put(e.request, res.clone())
      return res
    } catch {
      return (await cache.match(e.request, { ignoreSearch: true })) ?? (e.request.mode === "navigate" ? cache.match("/") : Response.error())
    }
  })())
})
