# Changelog

## 0.1.2-Alpha — Minecraft 26.4 (Fabric / NeoForge)

### Changes

- Added a load-independent config screen (`HelioluneConfigScreen`) with all 8 client options; editing and pressing Done writes `config/heliolune-client.properties` and applies changes immediately.
- Added optional ModMenu integration on Fabric (`ModMenuApi` entrypoint, tested with ModMenu 22.0.0-rc.1 / Minecraft 26.4); ModMenu remains optional.
- Marked `shader_mode=NATIVE` as experimental in the config screen, tooltips, config file comments, and documentation.
- Added complete English and Simplified Chinese translations for the config screen (116 keys per language, identical key sets).
- Fixed the Sun-Moon Harmony companion moon so its lower-right offset is locked to the world instead of rotating with the player's view.
- Tightened loader metadata ranges to the Minecraft 26.4 line: NeoForge `[26.4.0,26.5.0)`, Minecraft `[26.4,26.5)`, Architectury `[23.2.3,24.0.0)`; Fabric `minecraft ~26.4` and Architectury `>=23.2.3 <24.0.0`.
- Updated client config saving/normalization helpers and added 3 tests (66 unit tests passing).

## 0.1.1-Alpha — Minecraft 26.4 (Fabric / NeoForge)

### Changes

- Added `/heliolune harmony [targets]` to grant the Sun-Moon Harmony buff for the configured duration (defaults to yourself; run from the console to target all online players).
- Client and server configs now update automatically on startup: missing options are added with comments, old default sun/moon scales migrate from 20/40 to 40/80, and custom values are preserved.
- 63 unit tests passing.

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
