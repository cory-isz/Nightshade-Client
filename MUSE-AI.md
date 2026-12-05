# Notes for Muse AI

Everything done on Nightshade Client so far, and how to keep going.

## What's in this repo

| Folder | What it is |
|---|---|
| `1.21.8`, `1.21.11`, `26.1`, `26.2`, `26.3` | Full Fabric source of **Nightshade Client 1.37.0**, one Gradle project per Minecraft version (`mod_version` in each `gradle.properties`) |
| `cosmetics-server` | The Cloudflare Worker behind cosmetics, points, the shop and sign-in (`nightshade-cosmetics.nightshadeclient.workers.dev`) |
| `releases/1.39.0` … `releases/1.44.0` | The built release zips (5 jars each, one per Minecraft version) and their changelogs |
| `tools/release` | Scripts that publish a version to Modrinth, CurseForge and Discord, plus the CurseForge description |

## Source vs. builds

- Source is here up to **1.37.0** (git history goes back to 1.20.1).
- **1.38.0 to 1.44.0 have no source.** Only the built jars from 1.39 to 1.44 exist (in `releases/`). 1.38 has no build here at all.
- To work on those features, rebuild them on top of the 1.37 source using the changelogs in `releases/`, or decompile the jars and port the changes back.

## What's published

| Version | Modrinth | CurseForge | Discord |
|---|---|---|---|
| up to 1.37.0 | yes | yes | earlier |
| 1.38.0 | no | no | no |
| 1.39.0 (Friends, new ways to earn points) | yes | yes | yes |
| 1.40.0 (Quick Play anywhere) | yes | yes | yes |
| 1.41.0 (shareable FPS results) | **not yet** | **not yet** | **not yet** |
| 1.42.0 (smart presets) | **not yet** | **not yet** | **not yet** |
| 1.43.0 (HUD themes) | **not yet** | **not yet** | **not yet** |
| 1.44.0 (share your profile, Custom Text HUD) | **not yet** | **not yet** | **not yet** |

The CurseForge project description was updated alongside 1.39 (`tools/release/CURSEFORGE-DESCRIPTION.txt`).

## How a release goes out

1. Unzip `releases/<version>/Nightshade-<version>.zip` to get the 5 jars.
2. Write the changelog in the house style: a `## Nightshade Client <version>` line, then
   "Supports Minecraft **1.21.8, 1.21.11, 26.1, 26.2 and 26.3** (Fabric). Needs **Fabric API**. Pick the file that ends in your Minecraft version.", then the sections from `CHANGELOG-<version>.md`.
3. `python3 tools/release/modrinth.py <version> <jars> <changelog.md>`: Modrinth project `AHi7cwdN` (slug `nightshadeclient`), Fabric API (`P7dR8mSH`) required, the 1.21.11 jar is the primary file.
4. `python3 tools/release/curseforge.py <version> <jars> <changelog.md>`: CurseForge project `1834023`, one upload per Minecraft version. CurseForge must always match Modrinth.
5. Discord: an announcement in #announcements (`1570182354469912736`) and the full changelog in #changelog (`1570182357137498204`), as embeds in colour `9133302`, pinging nobody. `tools/release/discord.py` posts them.

Tokens go in the request headers when you run the scripts. Never put a token, `owner.key`, `content-signing.key` or `verify.key` in this repo.

## Rules from the owner

- Never publish or commit a new version unless the owner asks for it.
- Show Discord posts to the owner as drafts first, and post only once they say so.
- Files are named `Nightshade-Client<version>-<minecraft>.jar` and `Nightshade-<version>.zip`.
- Nightshade content (changelogs, descriptions, posts, the mod itself) never mentions other clients or their people (Lunar, Justice, Itz_cory, OneClient, Polyfrost) or AI.
- Keep changelogs short, plain and friendly, like the ones in `releases/`.

## Related

- **Nightshade Launcher** (Windows launcher with Nightshade cosmetics and points built in): `cory-isz/Nightshade-Launcher`, currently 1.8.5. It publishes a GitHub release automatically whenever its version changes.
- **EmberForge** (Paper server plugins): `cory-isz/emberforge`.
