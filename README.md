# Ernify — Android MVP (free catalog search)

Native Android app written in Kotlin + Jetpack Compose. Black/lime Ernify identity based on the supplied logo.

## Free catalog sources (no TMDB key required)

- **Cinemeta** — movie and series metadata/search: `https://v3-cinemeta.strem.io`
- **TVmaze** — TV show search and catalog: `https://api.tvmaze.com` (free public API; respect its usage policy)
- **AniList** — anime search and popular anime via GraphQL: `https://graphql.anilist.co`

The app queries these catalogs in parallel-ish sequential calls and merges results, removing duplicates by provider ID. A provider may be temporarily unavailable; other sources still return results. APIs are public and may have rate limits, availability changes, or terms/attribution requirements. This is metadata search only, not a source of full video streams.

## Build in Termux

Requires Java 17 and an Android SDK with platform 36/build tools installed. If your SDK path differs, update `sdk.dir` in `local.properties`.

```bash
pkg update
pkg install openjdk-17 curl unzip
cd ~/Ernify
curl -L https://services.gradle.org/distributions/gradle-8.13-bin.zip -o gradle-8.13.zip
unzip -q gradle-8.13.zip
./gradle-8.13/bin/gradle assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

Copy to Downloads:

```bash
cp app/build/outputs/apk/debug/app-debug.apk ~/storage/downloads/Ernify.apk
```

## Playback

The app currently displays catalog information, posters, descriptions and ratings. It does not include movies/episodes. The Media3 player can play a stream URL only when supplied by a legal provider or backend that has permission to distribute that content. Do not use unauthorized streams.

## Current MVP limits

- Favorites are in-memory and reset when the process restarts.
- Search is based on the three free public metadata APIs listed above; results and language coverage vary by provider.
- No Google/Telegram account login, synced watch history, subtitle/audio selection, or streaming provider yet.
- Keep provider attribution and terms in mind before public release.


## App icon
The app mark and Android launcher icon use the user-provided lime Ernify E avatar.
