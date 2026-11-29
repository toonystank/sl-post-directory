import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    id: "/",
    lang: "en",
    dir: "ltr",
    name: "Lanka Post — Postal Utility",
    short_name: "Lanka Post",
    description:
      "All-in-one Sri Lanka postal utility: track parcels, calculate 2026 postage rates, read postal news & alerts, and find 4,158+ post offices.",
    start_url: "/",
    scope: "/",
    display: "standalone",
    display_override: ["standalone", "minimal-ui"],
    orientation: "portrait",
    prefer_related_applications: false,
    background_color: "#FBF7EF",
    theme_color: "#FBF7EF",
    categories: ["utilities", "news", "navigation"],
    shortcuts: [
      {
        name: "Track Parcel",
        short_name: "Track",
        url: "/track",
        icons: [{ src: "/icon-192x192.png", sizes: "192x192", type: "image/png" }],
      },
      {
        name: "Postage Rates",
        short_name: "Rates",
        url: "/calculator",
        icons: [{ src: "/icon-192x192.png", sizes: "192x192", type: "image/png" }],
      },
      {
        name: "Postal News",
        short_name: "News",
        url: "/blog",
        icons: [{ src: "/icon-192x192.png", sizes: "192x192", type: "image/png" }],
      },
      {
        name: "Post Office Directory",
        short_name: "Directory",
        url: "/browse",
        icons: [{ src: "/icon-192x192.png", sizes: "192x192", type: "image/png" }],
      },
    ],
    icons: [
      {
        src: "/icon-192x192.png",
        sizes: "192x192",
        type: "image/png",
        purpose: "any",
      },
      {
        src: "/icon-512x512.png",
        sizes: "512x512",
        type: "image/png",
        purpose: "any",
      },
      {
        src: "/icon-maskable-512x512.png",
        sizes: "512x512",
        type: "image/png",
        purpose: "maskable",
      },
    ],
  };
}
