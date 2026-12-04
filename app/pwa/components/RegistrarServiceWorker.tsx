"use client";

import { useEffect } from "react";

/** Registra o service worker (so o casco estatico; ver public/sw.js). Sem ele a PWA nao fica instalavel. */
export function RegistrarServiceWorker() {
  useEffect(() => {
    if ("serviceWorker" in navigator) {
      navigator.serviceWorker.register("/sw.js", { scope: "/", updateViaCache: "none" }).catch(() => undefined);
    }
  }, []);
  return null;
}
