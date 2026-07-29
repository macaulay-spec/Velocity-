# VELOCITY Production Runbook

## Integrated endpoint inventory

The Android client and gateway intentionally support every endpoint in the approved VELOCITY directive:

| Purpose | Endpoint | Client path |
|---|---|---|
| Resolver-compatible discovery | `/api/search` | `ApiService.search` |
| Home trending | `/api/trending` | `ApiService.trending` |
| Home hot movies/series | `/api/hot-movies-series` | `ApiService.hotMoviesAndSeries` |
| Cast, synopsis, and seasons | `/api/item-details` | `ApiService.itemDetails` |
| Playback resolution | `/api/media` | `ApiService.resolveMedia` |
| Secondary TMDB metadata | `/api/v1/moviebox/movies` | `ApiService.metadataMovies` |

The key was live-tested against these routes during discovery. There is no published OpenAPI document or endpoint-index route, so no responsible claim can be made about undocumented private endpoints. VELOCITY rejects routes outside this allowlist.

## Credential rotation

The credential previously pasted into chat must be revoked in the ZST provider account and replaced. This is an account-owner action; it cannot be safely automated from this repository.

1. Revoke the exposed key with the provider.
2. Generate a server-only replacement.
3. Store it in the gateway secret manager as `ZST_API_KEY`.
4. Use a separate restricted development key in local `secrets.properties`.
5. Run `backend/scripts/smoke.mjs` using environment variables.
6. Confirm the old key returns `401`.

Never put the replacement in GitHub, Gradle files, chat, crash reports, or Android resources.

## Gateway deployment

1. Deploy `backend/` behind an HTTPS load balancer or trusted edge.
2. Configure:
   - `ZST_API_KEY`
   - `CONTENT_RIGHTS_CONFIRMED=true` only after legal approval
   - `ALLOWED_TERRITORIES`
   - `VELOCITY_CLIENT_TOKEN` or, preferably, edge-verified short-lived identity
   - rate limits and response-size limits
3. Make the edge overwrite `X-Velocity-Territory`; do not trust the public client header.
4. Restrict egress to the ZST origin where the platform allows it.
5. Alert on `/ready`, 401/403 spikes, 429 spikes, timeout rate, and resolver latency.
6. Never capture query strings or response bodies in access logs.

## Android release

Set the release gateway and signing values only in the release environment:

```bash
export VELOCITY_API_BASE_URL='https://api.velocity.example/'
export VELOCITY_KEYSTORE_PATH='/secure/path/upload.jks'
export VELOCITY_KEYSTORE_PASSWORD='...'
export VELOCITY_KEY_ALIAS='upload'
export VELOCITY_KEY_PASSWORD='...'
export CONTENT_RIGHTS_CONFIRMED=true
./scripts/release-check.sh
```

Debug builds talk directly to ZST with a local development key. Release builds contain no upstream key and use only `VELOCITY_API_BASE_URL`.

## Content and privacy gates

Before setting `CONTENT_RIGHTS_CONFIRMED=true`, retain written evidence for:

- audiovisual distribution rights by territory;
- artwork, cast-photo, synopsis, and subtitle rights;
- download/offline rights;
- age rating and content classification;
- takedown and repeat-infringer processes;
- privacy policy and data-retention schedule;
- child-safety and account-age requirements where applicable.

The gateway defaults to denying production content proxying until this confirmation is explicit.

## Offline media

Encrypted catalog and user state are implemented with SQLCipher and Android Keystore. Actual media-file downloads remain disabled until offline distribution rights are confirmed. Do not replace this gate with plain files: a future implementation must use an encrypted, seekable Media3 cache, app-private storage, per-install Keystore-protected key material, integrity verification, expiry policy, and secure deletion.

## Device verification

Run on representative API 26, 30, 33, 35 devices and at least one 60 Hz and one 120 Hz device:

- cold/warm startup;
- cached and uncached Home;
- Paging refresh/append/offline behavior;
- process death and navigation restoration;
- movie and series resolution;
- subtitle language switching;
- quality switching and URL expiry;
- brightness, volume, scrub, double-tap, and pinch gestures;
- rotation, backgrounding, audio focus, and interruptions;
- TalkBack, large fonts, contrast, and reduced motion;
- low storage, database-key invalidation, and corrupted cache recovery.

Generate Baseline Profiles from measured critical journeys rather than hand-writing speculative profile rules.
