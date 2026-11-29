# Vibra v6.7.6 → 7.1 native: parity inventory

Status: implementation in source, not runtime verified. No Flutter runtime and no Metrolist source. Original ZIP is unchanged.

| Old feature | 7.1 implementation / remaining work |
|---|---|
| Spotify PKCE auto-login | Encrypted session, refresh, browser authorization; reconnect required for new scopes |
| Google login | New local profile via Credential Manager; no backend session |
| Home / search / library / player | Compose rewrite, basic Spotify and local listings; old curated feed, daily mixes, personalized continue and detail pages not equivalent |
| Spotify Connect | Existing basic device picker, remote playback, seek and skip |
| Local music | Existing native media service, notification, widget, URI import, gapless/crossfade |
| EQ / bass boost | Added basic panel and presets for supported local audio sessions |
| Podcast | Search shows, list first 20 episodes, play through Spotify; saved shows and resume position UI missing |
| Smart DJ / playlist builder | Search-based mix, play list of URIs, save private Spotify playlist; no advanced mood inference |
| Queue | Read Spotify queue, add current track, local order display; no reorder/remove/clear or local queue editing |
| Lyrics | LRCLIB fetch, plain/synced, auto-scroll, highlight and seek; accuracy depends on metadata and Spotify polling interval |
| Listening stats | Recently played, top artists, observed listening time; limited local history (500 entries), only app-active observation, no full stats/calendar/achievements |
| Sleep timer | 5/10/15/30/45/60 minutes, stop after detected track change; app process must remain alive, remote pause may fail with network/busy state; not exact end-of-song/background alarm |
| Offline hub | Local audio files; metadata cache snapshots and offline history UI not equivalent |
| Music Code, taste profile, video, updater, full resume memory, daily mix, audio quality, album and artist detail | Not migrated |
| Liquid Glass, iOS-inspired transitions | Translucent gradients/borders, spring/fade/slide, not Apple refraction |
| Dynamic Island | In-app cutout alignment, offsets, width/height, expand, playback controls; no system overlay |

## Verification
- Kotlin PSI parser checks syntax only, not Gradle/Android types. No Android SDK or Gradle distribution available; download DNS blocked. Build and lint are unverified. Use included CI workflow or Android Studio.
- Test Google and Spotify Client ID, consent, reconnect, callback errors, expired token, Premium/allowlist, API limits and active playback device.
- Test search, queue, podcasts, private playlist creation (a failed add may leave an empty playlist), local permission persistence, EQ on supported hardware, widget, background audio and headset controls.
- Test lyrics cancellation on track changes, seek, sleep timer with slow network, app background, stats on app resume, and local/remote switching.
- Test cutout on center and side camera, landscape, keyboard, small display, font scaling, motion off.
- Original signing key required for upgrading without uninstalling. No automatic Flutter preference migration.
