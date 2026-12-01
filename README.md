# Ernify 0.2.0

Dark cinema discovery app with a lime accent. Android project built with Kotlin, Jetpack Compose and Media3.

## Included in this update
- New lime/black layout with poster cards and image fallbacks.
- Rotating Ernify mark splash screen.
- Settings screen: interface language (Russian/English), description language, and playback-quality preference.
- Local settings and favorites persist on the device and do not require signing in.
- Categories: Home, Movies, Series, Anime, Cartoons, Documentaries, Music and Favorites.
- Free public metadata catalogs: Cinemeta, TVmaze, AniList and Deezer public catalog.
- Deezer tracks provide short previews when a preview URL is available.
- Descriptions on visible cards and details can be translated between Russian and English on demand using a free translation endpoint; original text remains if translation fails or the endpoint is rate-limited.
- Find-where-to-watch opens JustWatch search for the title.
- GitHub Actions workflow builds a debug APK and uploads it as an artifact.

## Important limitations
- Metadata APIs do not host full movies or series. Full in-app playback requires a licensed streaming provider or stream URL integration. The title search button currently opens JustWatch to find legal availability.
- Music playback uses short preview URLs returned by Deezer, not full tracks.
- Google sign-in and cloud account sync are not configured yet. Settings and favorites work locally without login.
- Playback quality is stored as a preference; it becomes effective when an adaptive video provider is integrated.

## Build
Push to `main` or run the `Build Ernify APK` workflow manually in GitHub Actions. Download `Ernify-APK` from the workflow artifacts.
