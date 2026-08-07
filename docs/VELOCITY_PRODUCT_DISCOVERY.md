# VELOCITY — Product Discovery & Visual Direction

**Research date:** 2026-07-29
**Status:** Connected application MVP implemented; production gates remain
**Platform:** Android, Kotlin, Jetpack Compose, Material 3

> **v2 corrective update:** Live validation confirmed that `/api/search` accepts `query` and returns resolver-compatible `subjectId` and `detailPath` values. It is now the primary search path. Search relevance is noisy, so VELOCITY never auto-selects the first response item; automated resolution requires an expected subject ID or one unambiguous exact title match.

## Executive assessment

VELOCITY has a strong product identity: an extremely responsive, cinematic Android experience built around an **Obsidian Glass** design system. The visual direction is differentiated enough to stand on its own without cloning another streaming product.

The proposed ZST Labs integration is reachable and returns useful catalog, artwork, metadata, cast, season, and availability data. However, live contract checks found an important mismatch between the master plan and the API responses: the MovieBox discovery endpoint currently returns TMDB-style numeric IDs, while the resolver requires a `subjectId` and `detailPath`. This must be resolved before implementation begins.

A production release must use only content for which the service has distribution rights. “Zero licensing overhead” is not a safe product assumption. Store approval, payment relationships, CDN reliability, and the product’s legal viability all depend on documented content rights and upstream terms.

## Live API findings

Base URL tested: `https://api.zstlab.cyou`

### Service behavior

- The base route is online but responds with `Cannot GET /`.
- Common documentation routes (`/docs`, `/api-docs`, `/openapi.json`, and `/swagger.json`) are not published.
- Protected endpoints accept `x-api-key`; error responses also advertise an `apikey` query parameter.
- Production clients must use the header. Query-string credentials can leak through logs, analytics, browser history, caches, and monitoring systems.
- The key supplied in chat must be treated as exposed and rotated before development.

### Observed endpoint contracts

| Endpoint | Observed request | Observed response |
|---|---|---|
| `/api/search` | `query`, `page`, `perPage`; `keyword` also observed but is not used by the client. **Do not send numeric `subjectType` on the playback path.** | With `subjectType` omitted, `data.items[]` returns resolver-compatible `subjectId` and `detailPath`. Numeric `subjectType=1` was observed to switch the source to TMDB and omit `detailPath`; text values appeared ineffective. Results can include non-movie subject types and weak matches, so the repository filters locally and requires an explicit selection. |
| `/api/trending` | `page`, `perPage` | `data.subjectList[]`, plus pager data. Items contain `subjectId`, `subjectType`, `title`, `cover`, `stills`, `genre`, rating, subtitle-language text, `hasResource`, and `detailPath`. |
| `/api/hot-movies-series` | No required filter found | `data.movie[]` and `data.tv[]`, using the resolver-compatible item shape. |
| `/api/v1/moviebox/movies` | `query`, `page` confirmed | TMDB-style `data.movies[]` containing numeric `id`, title, year, rating, popularity, poster, backdrop, overview, and source. Does **not** return `subjectId` or `detailPath` in the observed response. |
| `/api/item-details` | `subjectId` required; `detailPath` accepted | Rich `data.subject`, `stars[]`, season/resource information, metadata, artwork, ratings, and trailer metadata. |
| `/api/media` | `subjectId` and `detailPath` required; `season` and `episode` represented in the response | `data.downloads.data.downloads[]` contains signed direct sources with resolution/size; `captions[]` contains language-labelled subtitle URLs. A duplicate payload can also appear under `data.subtitles`, so the client merges and de-duplicates both envelopes. Signed URLs are treated as ephemeral and are never persisted or logged. |

### Parameter validation

- `query=Interstellar` filtered `/api/v1/moviebox/movies` correctly.
- `/api/search?query=...` returned resolver-compatible MovieBox records when `subjectType` was omitted.
- `/api/search?subjectType=1` switched to TMDB-shaped records without `detailPath`; VELOCITY therefore filters content types locally.
- `search=Interstellar` appeared to be ignored by `/api/v1/moviebox/movies`; use `query`.
- `page` works on discovery and trending.
- `perPage` works on trending.
- A trial `genre=Action` did not produce an Action-only result set.
- A trial `sort=rating.desc` appeared to be ignored.

Genre and sorting parameters in the master plan should therefore be considered **unverified**, not implemented contracts.

## Corrected discovery-to-playback bridge

The resolver-compatible path is now confirmed:

`/api/search -> selected item subjectId + detailPath -> /api/media`

`/api/trending` and `/api/hot-movies-series` provide the same identifiers for Home content. The TMDB-backed `/api/v1/moviebox/movies` route remains metadata-only.

The bridge fixes the identifier mismatch, but not result relevance. A live title query returned short-form/music subjects and unrelated movies before the expected title. Production logic must therefore:

1. exclude unsupported `subjectType` values from movie/series playback;
2. require `hasResource = true`;
3. let the user choose the intended result in normal UI flows;
4. require an expected `subjectId` or one unambiguous normalized title/year match for automated flows; and
5. never send a TMDB numeric ID to `/api/media`.

## Recommended production boundary

An Android binary cannot securely retain a permanent master API key. BuildConfig, R8, native code, encrypted preferences, and root detection only raise extraction cost; they do not make a shipped secret private.

Recommended flow:

```text
Android app
    -> VELOCITY backend-for-frontend
        -> entitlement and rate-limit check
        -> ZST Labs API with server-held credential
        -> normalized, versioned VELOCITY response
```

The backend-for-frontend should provide:

- short-lived user/session tokens;
- key rotation without an app release;
- response normalization across inconsistent upstream models;
- request throttling and abuse controls;
- upstream health checks, timeouts, and circuit breaking;
- observability without logging credentials or playable URLs;
- a rights/availability policy per territory.

## Product navigation

The first visual system uses five primary destinations:

1. **Home** — hero, Continue Watching, Trending, regional and genre shelves.
2. **Discover** — search, filters, voice-search entry, and result grid.
3. **Downloads** — offline queue, storage status, quality, and expiry states.
4. **Library** — watchlist and history.
5. **Profile** — playback preferences, language, accessibility, and account controls.

The player remains a focused destination outside bottom navigation.

## Obsidian Glass design tokens

| Token | Value | Use |
|---|---:|---|
| Obsidian | `#080C12` | OLED background |
| Surface | `#111923` | Cards and sheets |
| Cyan 400 | `#22D3EE` | Primary action and focus |
| Ice White | `#F4FAFC` | Primary text |
| Muted | `#96A3B2` | Secondary text |
| Glass border | `rgba(255,255,255,0.12)` | Surface definition |
| Success | `#34D399` | Downloaded/available states |
| Error | `#FB7185` | Failures and destructive states |

### Motion and performance rules

- Prefer transform and alpha animation; avoid repeated blur recomposition during scroll.
- Reserve cyan glow for focus, playback, and progress—not every interactive control.
- Use backdrop gradients or pre-rendered overlays where real-time blur is expensive.
- Honor Android’s reduced-motion and animator-duration settings.
- Design for 60 Hz first and validate 90/120 Hz on capable devices.
- Treat sub-one-second startup and smooth frame delivery as measured performance budgets, not guaranteed marketing claims.

## Blueprint screen intent

- **Launch:** immediate brand recognition with a minimal startup state.
- **Home:** content-first hero and resumable playback within one tap.
- **Discover:** fast search and compact filters without visual clutter.
- **Details:** confidence-building metadata, cast, synopsis, and one dominant play action.
- **Episodes:** season navigation, clear progress, and offline controls.
- **My Velocity:** watchlist/download management and storage awareness.
- **Player:** minimal controls with discoverable gesture zones and accessible alternatives.

The visual artifact is stored at `design/velocity-app-blueprint.png`.

## Go/no-go items before Phase 1

- [ ] Rotate the exposed API key.
- [ ] Obtain an official endpoint contract or OpenAPI specification.
- [x] Resolve the discovery-to-resolver ID gap through `/api/search`.
- [ ] Confirm API rate limits, uptime expectations, cache rules, and commercial terms.
- [ ] Verify content distribution and artwork rights by territory.
- [x] Implement an allowlisted backend-for-frontend (`backend/`).
- [ ] Deploy the gateway and configure its HTTPS production origin and rotated secret.
- [ ] Confirm minimum Android SDK, target devices, phone/tablet/TV scope, and DRM requirements.
- [ ] Define measurable startup, scroll-jank, resolver-latency, and playback-start SLOs.

## Recommended next step

Run the complete Gradle suite and device build on a workstation with JDK 17 and Android SDK 35, then profile cold start, scroll frame time, database initialization, resolver latency, and playback start on representative low-, mid-, and high-tier Android hardware. Before public distribution, deploy the included gateway with a rotated server-only key, verify territorial media rights, generate measured Baseline Profiles, complete accessibility testing, and implement the licensed encrypted offline-media design described in the production runbook.
