# VELOCITY

A Kotlin-first Android streaming client built with Jetpack Compose and the **Obsidian Glass** design system.

> VELOCITY must only resolve and play media that the operator is authorized to distribute in the user’s territory.

## Current implementation

VELOCITY now includes a connected, offline-first application shell across four Clean Architecture modules:

```text
:app
  ├── :core:domain   Models, errors, and repository contracts
  ├── :core:data     Encrypted Room, Paging, cache policy, and orchestration
  └── :core:network  Retrofit DTOs, authentication, and API contracts
```

### Discovery and API routing

- Home catalog from `/api/trending` and `/api/hot-movies-series`
- Resolver-compatible search from `/api/search`
- Rich details, cast, and seasons from `/api/item-details`
- Playback resolution from `/api/media`
- Secondary metadata from `/api/v1/moviebox/movies?query=...`
- Runtime gateway status on the Profile screen
- Structured handling for offline, unauthorized, rate-limited, malformed, and upstream failures

`/api/search` deliberately omits `subjectType`: live testing showed that a numeric value switches the response to TMDB records without `detailPath`. Movie/series filtering therefore happens locally after resolver-compatible records are received.

### Offline-first data

- SQLCipher 4.17-backed Room database
- Random 256-bit database passphrase wrapped by Android Keystore AES-GCM
- Cached Home shelves, details, cast, seasons, watchlist, progress, and search results
- Room-backed Paging 3 `RemoteMediator` for stale-while-refresh search
- Search page markers that prevent repeated pages when upstream results are filtered locally
- No destructive migration fallback

### Obsidian Glass interface

- Cinematic Home hero and content shelves
- Continue Watching
- Discover search with Movie/Series filters
- Details, cast, seasons, and episode selection
- Watchlist, history, and download-state Library tabs
- Profile and live API gateway state
- Glass-style Material 3 navigation and OLED palette
- Coil poster loading and bounded image prefetching

### Media3 player

- Direct highest-resolution MP4 playback
- All returned SRT tracks attached to the Media3 item
- Quality and subtitle selectors
- Double-tap 10-second skip
- Horizontal scrub gesture
- Left-side brightness and right-side volume gestures
- Pinch-to-zoom
- Landscape immersive mode
- Automatic resume and periodic progress persistence
- Next-episode resolution prefetch at 80% completion
- Signed media URLs remain memory-only and redact themselves from logs

## Development setup

1. Install JDK 17 and Android SDK 35.
2. Rotate the API key that was previously shared in chat.
3. Copy the local secrets template:

   ```bash
   cp secrets.properties.example secrets.properties
   ```

4. Add the rotated development key:

   ```properties
   ZST_API_KEY=your_rotated_development_key
   ```

   `ZST_API_KEY` can instead be supplied as an environment variable or with
   `-PZST_API_KEY=...`. Never commit it.

5. Build and test:

   ```bash
   ./gradlew test
   ./gradlew :app:assembleDebug
   ```

The development key is injected into the debug `BuildConfig` and added only to requests for `api.zstlab.cyou`. It is redacted from OkHttp logs and never forwarded to CDN hosts. Release builds deliberately contain an empty upstream key; production must use a backend-for-frontend with short-lived client authorization.

## Correct playback path

```text
Home/Search result
  -> explicit user selection
  -> subjectId + detailPath
  -> /api/item-details
  -> /api/media
  -> HTTPS/expiry validation
  -> highest direct MP4 + SRT tracks
  -> Media3
```

The repository never autoplays an arbitrary first search result. Automated flows require an expected subject ID or one unambiguous normalized title/year match.

## Product artifacts

- [Product discovery and live API findings](docs/VELOCITY_PRODUCT_DISCOVERY.md)
- [Obsidian Glass app blueprint](design/velocity-app-blueprint.png)

## Production gates still requiring external decisions

- Replace the development upstream credential with a backend proxy.
- Confirm content, artwork, subtitle, and territory distribution rights.
- Add a licensed offline-media storage strategy before enabling real file downloads; the current Library models download state but does not write unencrypted media files.
- Run device profiling, Baseline Profile generation, accessibility review, and Play Integrity integration on supported hardware.
