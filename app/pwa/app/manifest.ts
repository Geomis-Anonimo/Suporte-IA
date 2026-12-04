import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "Geomis",
    short_name: "Geomis",
    description: "Assistente pessoal",
    start_url: "/conversa",
    scope: "/",
    display: "standalone",
    background_color: "#12161f",
    theme_color: "#1f2a44",
    lang: "pt-BR",
    icons: [
      { src: "/icone-192.png", sizes: "192x192", type: "image/png" },
      { src: "/icone-512.png", sizes: "512x512", type: "image/png" },
      { src: "/icone-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  };
}
