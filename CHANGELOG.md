# Changelog

[English](CHANGELOG.md) | [简体中文](CHANGELOG_ZH.md)

## 0.1.2-Alpha — Minecraft 26.4 (Fabric / NeoForge)

### Changes

- Sun-Moon Harmony is now an independent event: every 15-day world-clock cycle has exactly one deterministic random 24,000-tick window (one full game day), derived from the world seed and clock so it survives restarts. It can begin by day or night and grants the visible buff to Overworld Survival/Adventure players for the remaining event time.
- Added day/night Sun-Moon Harmony sky visuals: a silver companion moon at the Sun's lower right by day, and a silver moon at the real lunar direction with a golden Sun symbol and corona at its upper left by night. Both discs, their separation, and the day/night offsets scale with the client `sun_size_scale` / `moon_size_scale` settings and remain world-locked.
- Added a custom Sun-Moon Harmony buff particle using two pixel-art sprites cropped from the effect icon, registered for Fabric and NeoForge clients; the effect now emits these particles.
- Added `sun_moon_harmony` as a triggerable event (`/heliolune trigger sun_moon_harmony [force]`), with `status`, `skip`, canonical alias, help, and English/Chinese localization support (117 keys per language, identical key sets).
- The manual `/heliolune harmony` command now defaults to 1200 seconds (one full game day); old configs with the previous 60-second default migrate automatically, and the allowed range is 1–1200 seconds.
- Expanded the test suite to 70 unit tests.

## 0.1.1-Alpha — Minecraft 26.4 (Fabric / NeoForge)

### Changes

- Added `/heliolune harmony [targets]` to grant the Sun-Moon Harmony buff for the configured duration (defaults to yourself; run from the console to target all online players).
- Client and server configs now update automatically on startup: missing options are added with comments, old default sun/moon scales migrate from 20/40 to 40/80, and custom values are preserved.
- Added a load-independent config screen (`HelioluneConfigScreen`) with all 8 client options; editing and pressing Done writes `config/heliolune-client.properties` and applies changes immediately.
- Added optional ModMenu integration on Fabric (`ModMenuApi` entrypoint, tested with ModMenu 22.0.0-rc.1 / Minecraft 26.4); ModMenu remains optional.
- Marked `shader_mode=NATIVE` as experimental in the config screen, tooltips, config file comments, and documentation.
- Added complete English and Simplified Chinese translations for the config screen (116 keys per language, identical key sets).
- Fixed the Sun-Moon Harmony companion moon so its lower-right offset is locked to the world instead of rotating with the player's view.
- Tightened loader metadata ranges to the Minecraft 26.4 line: NeoForge `[26.4.0,26.5.0)`, Minecraft `[26.4,26.5)`, Architectury `[23.2.3,24.0.0)`; Fabric `minecraft ~26.4` and Architectury `>=23.2.3 <24.0.0`.
- Updated client config saving/normalization helpers.

## 0.1.0-Alpha — Minecraft 26.4 (Fabric / NeoForge)

First public alpha for community testing.

### Highlights

- Realistic sun and moon motion, continuous lunar phases, libration, and moon textures.
- Global total solar eclipse: tilted, dynamically moving moon disc, procedural corona and chromosphere, sky darkening, and slowly fading stars.
- Global total lunar eclipse (blood moon) anchored to midnight with a red moon disc.
- Moon events: supermoon, micromoon, blue moon, black moon, harvest moon, and hunter's moon, with light vanilla-based gameplay effects.
- Sun-Moon Harmony buff and matching sky visual.
- Admin commands (`/heliolune`), server/client configuration, data-pack text overrides for ordinary moon events, and eclipse chat warp.
- `/heliolune harmony [targets]` grants the Sun-Moon Harmony buff for the configured duration.

### Fixes

- Prevented repeated solar eclipse animations from client clock corrections and time jumps.
- Fixed total lunar eclipses appearing as the sun during daytime by anchoring them to the nearest midnight.
- Removed expensive per-tick astronomy searches that caused server tick drops and slow chunk loading around eclipses.
- Improved eclipse and blood moon rendering, localization files, and star fade-in.
- Client and server configs now update automatically on startup: missing options are added with comments, old default sun/moon scales migrate from 20/40 to 40/80, and custom values are preserved.

### Compatibility

- Minecraft 26.4, Java 25.
- Fabric Loader ≥ 0.20.1 with Fabric API and Architectury API 23.2.3.
- NeoForge 26.4.0.32-beta (or compatible 26.4 build) with Architectury API 23.2.3.
- Alpha release: back up worlds before testing. Iris shader packs use vanilla sky fallback under `shader_mode=AUTO`.
