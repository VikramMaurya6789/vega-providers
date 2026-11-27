# Vega Adult Providers

Custom provider source for the Vega app with 10 adult (18+) providers in one repo:

| Provider | Feed / Search | Streams |
|---|---|---|
| RedTube | Official RedTube API (no key) | MP4 + HLS, 240p–1080p |
| xHamster | Site initials JSON | HLS (H264 + AV1), up to 1080p/2160p where available |
| PornHub | Site listing HTML | HLS, 240p–1080p |
| Eporner | Official Eporner API v2 | Direct MP4 (H264 + AV1), 240p–1080p |
| XVideos | Site listing HTML | HLS master (up to 1080p) + MP4 |
| YouPorn | Site listing HTML | MP4 + HLS, 240p–1080p |
| Tube8 | Site listing HTML | MP4 + HLS, 240p–1080p |
| Brazzers Previews | Site listing HTML | Preview clips only (720p/320p) — full scenes are members-only |
| Naughty America Trailers | Site tour HTML | Trailer HLS up to 1080p — full scenes are members-only |
| PornTrex 4K | KVS listing HTML + flashvars | FULL premium-studio scenes, MP4 480p–2160p (real 4K where the source has it) |

Stream URLs on all four sites are signed and expire in ~1–2 hours, so every
provider resolves them fresh inside `getStream` at play time.

## Add to Vega

1. Push this repo to your own GitHub account (public repo).
2. In Vega: **Settings → Provider Manager → + (add source)**
3. Enter your GitHub username (same flow as adding `Zenda-Cross`) and confirm.
4. Install the providers you want and tap **Test** on each.

## Develop / test

```bash
npm install
npm run build          # builds dist/<provider>/*.js from providers/<provider>/*.ts
npm run test -- redtube
npm run test -- xhamster
npm run test -- pornhub
npm run test -- eporner
```

18+ only. These providers only link to streams hosted by the source sites;
no content is hosted in this repo.
