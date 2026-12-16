# Modrinth upload information

This file contains copy-ready metadata and upload notes for the Heliolune alpha release.
Modrinth uses English metadata; text below is ready to paste into the project and version forms.

## Project

| Field | Value |
|---|---|
| Name | Heliolune |
| Slug | heliolune |
| Summary | A realistic sun, moon, lunar phase, solar and lunar eclipse, and celestial-event mod for Minecraft 26.4 (Fabric and NeoForge). |
| Categories | `game-mechanics` |
| Environment | Client: required; Server: required |
| License | Apache-2.0 |
| Source | https://github.com/19136644525lxy/Heliolune |
| Issues | https://github.com/19136644525lxy/Heliolune/issues |
| Icon | `docs/icon.png` (512×512 PNG; also bundled as `assets/heliolune/icon.png`) |

### Project description

```markdown
Heliolune is a realistic celestial mod for **Minecraft 26.4** (Fabric and NeoForge).

It brings realistic sun and moon motion, continuous lunar phases, libration, solar eclipses with a dynamic corona, total lunar eclipses (blood moons), and gameplay events driven by the sky — without adding new items, blocks, entities, advancements, or custom GUIs.

## Features

- Realistic sun and moon motion, lunar phases, libration, and moon textures
- Global total solar eclipse with a dynamically moving real moon disc, corona, chromosphere, sky darkening, and slowly fading stars
- Global midnight-anchored total lunar eclipse (blood moon) with a red moon
- Moon events: supermoon, micromoon, blue moon, black moon, harvest moon, hunter's moon
- Sun-Moon Harmony buff and matching sky visual
- Admin commands, server/client config, and data-pack overrides for ordinary moon-event text

## Requirements

- Minecraft 26.4 (Java Edition) and Java 25
- Fabric: Fabric Loader ≥ 0.20.1, Fabric API, Architectury API 23.2.3
- NeoForge: NeoForge 26.4.0.32-beta (or compatible 26.4 build), Architectury API 23.2.3
- Required on both client and server (single-player includes both)

## Installation

Download the jar matching your loader and place it in your `mods/` folder together with the required APIs:

- Fabric: `Heliolune-MC26.4-Fabric-0.1.0-Alpha.jar`
- NeoForge: `Heliolune-MC26.4-NeoForge-0.1.0-Alpha.jar`

## Notes

- This is an **alpha** build for community testing. Back up your worlds first.
- With an Iris shader pack active, `shader_mode=AUTO` falls back to vanilla sky rendering. Disable the shader pack or try `shader_mode=NATIVE` (experimental) to see Heliolune's sky.
- Partial and annular solar eclipses do not currently render an occultation effect.
- Solar eclipses send no title/action-bar notifications and are not forecast in advance.

Report bugs with your loader version, `latest.log`, and screenshots: https://github.com/19136644525lxy/Heliolune/issues
```

## Versions (two files)

Upload each release jar separately. Do **not** upload the `-dev` or `-sources` jars.

| Field | Fabric version | NeoForge version |
|---|---|---|
| Version name | Heliolune 0.1.0-Alpha for Minecraft 26.4 (Fabric) | Heliolune 0.1.0-Alpha for Minecraft 26.4 (NeoForge) |
| Version number | `0.1.0-Alpha` | `0.1.0-Alpha` |
| Release channel | Alpha (`alpha`) | Alpha (`alpha`) |
| Minecraft versions | `26.4` | `26.4` |
| Loaders | `Fabric` | `NeoForge` |
| File | `Heliolune-MC26.4-Fabric-0.1.0-Alpha.jar` | `Heliolune-MC26.4-NeoForge-0.1.0-Alpha.jar` |
| Required dependencies | Fabric API; Architectury API 23.2.3 | Architectury API 23.2.3 |

Artifacts are produced by `./gradlew build` in:

- `fabric/build/libs/Heliolune-MC26.4-Fabric-0.1.0-Alpha.jar`
- `neoforge/build/libs/Heliolune-MC26.4-NeoForge-0.1.0-Alpha.jar`

## Version changelog

```markdown
First public alpha for community testing (Minecraft 26.4, Fabric and NeoForge).

Highlights:
- Realistic sun and moon motion, lunar phases, libration, and moon textures
- Global total solar eclipse with a moving real moon disc, dynamic corona, and slowly fading stars
- Global total lunar eclipse (blood moon) anchored to midnight
- Moon events with light vanilla-based gameplay effects
- Sun-Moon Harmony buff with matching sky visual
- Admin commands, config, and data-pack overrides for ordinary moon events

Fixes:
- No repeated eclipse animation from clock corrections or time jumps
- Blood moons no longer show the sun (anchored to midnight)
- Removed costly per-tick astronomy searches that caused lag around eclipses
- Improved eclipse/blood moon rendering, localization, and star fade-in

Alpha: back up worlds before testing. Iris shader packs use vanilla sky fallback under shader_mode=AUTO. Requires Java 25.
```
