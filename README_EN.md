# Heliolune

<img src="common/src/main/resources/assets/heliolune/icon.png" alt="Heliolune mod icon" width="160">

English | [简体中文](README.md)

![Minecraft 26.4](https://img.shields.io/badge/Minecraft-26.4-62B47A)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBBF8B)
![NeoForge](https://img.shields.io/badge/Loader-NeoForge-E68A2E)
![Java 25](https://img.shields.io/badge/Java-25-ED8B00)
![Version](https://img.shields.io/badge/Version-0.1.2--Alpha-red)
![License](https://img.shields.io/badge/License-Apache--2.0-blue)

Heliolune is a realistic celestial mod for **Minecraft 26.4**: sun and moon motion, lunar phases, solar and lunar eclipses (including a total solar eclipse corona and blood moons), and gameplay events driven by the sky. Available for **Fabric** and **NeoForge**.

> **Alpha community test build**: back up your worlds first. When reporting issues, please include your loader version, `latest.log`, and screenshots on [GitHub Issues](https://github.com/19136644525lxy/Heliolune/issues).

**Current status**: `0.1.2-Alpha`, a community test build for Minecraft 26.4 on Fabric and NeoForge; 70 unit tests pass. In-game verification on Fabric covers the total solar eclipse, blood moon, Sun-Moon Harmony (day/night visuals, size scaling, and buff particles), and the ModMenu config screen.

## Features

- **Realistic sky**: sun and moon motion, continuous lunar phases, libration, moon texture, and event tinting.
- **Total solar eclipse**: a global noon window (same for every player), with the real moon disc crossing the sun along a tilted path, a dynamic corona, chromosphere, sky darkening, and smoothly fading stars.
- **Total lunar eclipse (blood moon)**: a global midnight window with a red moon visible to everyone at once.
- **Moon events**: supermoon, micromoon, blue moon, black moon, harvest moon, and hunter's moon, with light vanilla-based gameplay effects (low gravity, luck, faster crops/breeding, extra mob experience, and more).
- **Sun-Moon Harmony**: an independent periodic event: one random occurrence per 15-day world-clock cycle, lasting one full game day (24000 ticks) and able to start by day or night. While active, Overworld Survival/Adventure players receive a buff with custom sun/moon pixel particles; by day a silver moon appears at the Sun's lower right, and by night the silver moon anchors to the real lunar position with a golden Sun symbol and corona at its upper left. The pair scales with the client sun/moon size scales and stays locked to world directions.
- **Minimal footprint**: no new items, blocks, entities, advancements, or gameplay GUIs; all gameplay uses vanilla mechanics, with only a mod configuration screen added.
- **Admin commands and configuration**: trigger/skip events, hot reload, astronomy self-checks, and debug output; on Fabric, ModMenu opens a config screen that saves and applies changes immediately; data packs can override ordinary moon-event text.

## Requirements

| | |
|---|---|
| Minecraft | **26.4** (Java Edition) |
| Java | **25** |
| Fabric | Fabric Loader ≥ 0.20.1, Fabric API (tested with 0.169.4+26.4), Architectury API 23.2.3+ (23.x); optional ModMenu ≥ 22.0.0 for the config screen |
| NeoForge | NeoForge 26.4.x (tested with 26.4.0.32-beta), Architectury API 23.2.3+ (23.x) |
| Side | **Required on both client and server** (single-player includes both); sky rendering and events target the Overworld by default |

## Installation

1. Set up Minecraft 26.4 with Java 25 and your chosen loader.
2. Place the matching mod jar and required dependencies (Architectury API; Fabric also needs Fabric API) in `mods/`:
   - Fabric: `Heliolune-MC26.4-Fabric-0.1.2-Alpha.jar`
   - NeoForge: `Heliolune-MC26.4-NeoForge-0.1.2-Alpha.jar`
3. Launch the game. Client and server configuration files are generated on first run.

> **Iris shader note**: with a shader pack active, the default `shader_mode=AUTO` falls back to vanilla sky rendering. To test Heliolune's sun, moon, and eclipses, disable the shader pack first or try `shader_mode=NATIVE` (experimental).

## Commands

`/heliolune` requires permission level 2 (admin/debug):

| Command | Purpose |
|---|---|
| `/heliolune status` | Current date, moon phase, solar activity, and active events (no future eclipse listing) |
| `/heliolune trigger <event> [force]` | Trigger an event, e.g. `total_solar_eclipse`, `blood_moon`, `sun_moon_harmony`, `supermoon` |
| `/heliolune force solar_eclipse\|lunar_eclipse` | Force a total solar / total lunar eclipse |
| `/heliolune skip` | Skip the current event |
| `/heliolune harmony [targets]` | Grant the Sun-Moon Harmony buff (default duration: one full game day, 1200 seconds; defaults to yourself, all online players from the console) |
| `/heliolune reload` | Reload configuration and data packs |
| `/heliolune verify` | Run astronomy self-checks (debug only) |
| `/heliolune debug sky\|eclipse\|band` | Debug output for sky/eclipse/path |

During a total solar eclipse or blood moon, Overworld players receive a one-time clickable chat message for a safe warp (`/heliolune_eclipse_tp`). It can be disabled with `eclipse_warp_enabled` in the server config.

## Configuration & compatibility notes

- Client config: `config/heliolune-client.properties`; server config: `heliolune-server.properties` (generated by the server).
- Server `enabled` is the master switch for automatic events, including the Sun-Moon Harmony cycle; `duration_seconds` only controls the manual `/heliolune harmony` grant (default 1200 seconds = one full game day, range 1–1200), while the automatic Harmony event always lasts one game day. Client `sun_size_scale` / `moon_size_scale` affect the size and relative placement of the normal discs, eclipses, and Sun-Moon Harmony visuals.
- **ModMenu (Fabric)**: open Heliolune's config screen from the mod list to change sky toggles, sun/moon sizes, quality, and shader mode. Clicking Done writes the config and applies it immediately, with no restart. `NATIVE` shader mode is **experimental** and is marked as such in the screen, config comments, and docs.
- **Loader compatibility**: this release targets Minecraft 26.4. Fabric declares `minecraft ~26.4` and Fabric Loader ≥ 0.20.1; NeoForge declares `minecraft [26.4,26.5)` and `neoforge [26.4.0,26.5.0)`; Architectury is limited to 23.x. Patch updates within the 26.4 line should generally work; a new Minecraft or loader line is not guaranteed and requires a rebuild and test.
- Solar eclipses do **not** send title/action-bar notifications and have no forecasting; moon events (including blood moons) default to title notifications.
- Partial and annular solar eclipses do not currently render an occultation effect. Data packs support overriding ordinary moon-event names/announcements/text; weight and effect overrides are not implemented yet.
- Sun/moon and moon-event visuals apply to the Overworld by default, and the custom sky replaces vanilla only without an active shader pack or with `shader_mode=NATIVE`.

## Building

Requires **JDK 25**. The Gradle wrapper is included:

```bash
./gradlew build
```

Release jars are written to `fabric/build/libs/` and `neoforge/build/libs/` with the MC version, loader, and mod version in the filename. For local development, use `./gradlew :fabric:runClient` or `./gradlew :neoforge:runClient`.

## Docs & license

- Release notes: [CHANGELOG.md](CHANGELOG.md) | [简体中文](CHANGELOG_ZH.md)
- Credits and asset licenses: [CREDITS.md](CREDITS.md)
- Source and issue tracker: [GitHub](https://github.com/19136644525lxy/Heliolune)

Licensed under the **Apache License 2.0** (see [LICENSE](LICENSE)). The moon texture is from Solar System Scope (CC BY 4.0, modified); see [CREDITS.md](CREDITS.md).
