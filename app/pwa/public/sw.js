// Service worker do Geomis: guarda SO o "casco" estatico (icones). Nunca guarda respostas da api, paginas com
// dados, conversas ou cookies. Sem cache de dados: offline, as telas simplesmente nao carregam.
const CACHE = "geomis-casco-v1";
const CASCO = ["/icone-192.png", "/icone-512.png", "/icon.svg"];

self.addEventListener("install", (evento) => {
  evento.waitUntil(caches.open(CACHE).then((c) => c.addAll(CASCO)));
  self.skipWaiting();
});

self.addEventListener("activate", (evento) => {
  evento.waitUntil(
    caches.keys().then((chaves) => Promise.all(chaves.filter((k) => k !== CACHE).map((k) => caches.delete(k)))),
  );
  self.clients.claim();
});

self.addEventListener("fetch", (evento) => {
  const url = new URL(evento.request.url);
  if (evento.request.method === "GET" && url.origin === self.location.origin && CASCO.includes(url.pathname)) {
    evento.respondWith(caches.match(evento.request).then((r) => r || fetch(evento.request)));
  }
});
