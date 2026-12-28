# Vega Providers — CloudStream 3 Extensions

CloudStream 3 NSFW (`TvType.NSFW`) extension repository ported from the Vega `vega-providers` repo (`main` branch).

## Included Extensions (10 Plugins)

| Plugin Module | Provider | Feed / Search | Streams |
|---|---|---|---|
| `RedTubeProvider` | RedTube | Official RedTube API | MP4 + HLS |
| `XHamsterProvider` | xHamster | Site `initials-script` JSON | HLS (H264 + AV1), up to 2160p |
| `PornHubProvider` | PornHub | Site listing HTML | HLS, 240p–1080p |
| `EpornerProvider` | Eporner | Official Eporner API v2 | Direct MP4 (H264 + AV1) |
| `XVideosProvider` | XVideos | Site listing HTML | HLS + MP4 (High/Low) |
| `YouPornProvider` | YouPorn | Site listing HTML | MP4 + HLS |
| `Tube8Provider` | Tube8 | Site listing HTML | MP4 + HLS |
| `BrazzersProvider` | Brazzers Previews | Site listing HTML | Preview clips only (720p/320p) |
| `NaughtyAmericaProvider` | Naughty America Trailers | Site tour HTML | Trailer HLS / VR Teaser MP4 |
| `PornTrexProvider` | PornTrex 4K | KVS listing HTML + flashvars | MP4 up to 2160p (4K) |

## Add Repository to CloudStream 3

1. Push this `cloudstream` branch to GitHub (`Settings -> Actions -> General -> Workflow permissions: Read and write`).
2. Wait for the **Build CloudStream Plugins** GitHub Action to populate the `builds` branch (`*.cs3` + `plugins.json`).
3. In CloudStream 3: **Settings → Extensions → Add repository**, enter the raw `repo.json` URL:
   ```
   https://raw.githubusercontent.com/VikramMaurya6789/vega-providers/cloudstream/repo.json
   ```
   *(Make sure NSFW providers are enabled in CloudStream Settings → General / Content filters.)*

## Local Build

```bash
# Windows (with JAVA_HOME=JDK 17 and ANDROID_HOME set)
.\gradlew.bat make makePluginsJson

# Build or deploy a single plugin
.\gradlew.bat RedTubeProvider:make
.\gradlew.bat RedTubeProvider:deployWithAdb
```

18+ only. These extensions only link to streams hosted by the public source sites; no media is hosted in this repository.
