# Notes for Muse AI

Everything done on Nightshade Client so far, and how to keep going.

## What's in this repo

| Folder | What it is |
|---|---|
| `1.21.8`, `1.21.11`, `26.1`, `26.2`, `26.3` | Full Fabric source of **Nightshade Client 1.44.0**, one Gradle project per Minecraft version (`mod_version` in each `gradle.properties`) |
| `cosmetics-server` | The Cloudflare Worker behind cosmetics, points, the shop and sign-in (`nightshade-cosmetics.nightshadeclient.workers.dev`) |
| `releases/1.39.0` … `releases/1.44.0` | The built release zips (5 jars each, one per Minecraft version) and their changelogs |
| `tools/release` | Scripts that publish a version to Modrinth, CurseForge and Discord, plus the CurseForge description |

## Source vs. builds

- Source is here up to **1.44.0**, one commit per version (git history goes back to 1.20.1).
- The original source of 1.39.0 to 1.44.0 was lost, so those commits were rebuilt from the release jars. The code is the same as the released mod and every folder compiles, but comments are gone and some local variable names are generic (`var5`, `w2`, `iF`). Tidy them as you touch the code.
- 1.38.0 was never kept anywhere and can't be recovered.
- Building: Java 21 works for `1.21.8` and `1.21.11`; the `26.x` folders need **Java 25**.
- `cosmetics-server/` is an **older copy** of the live server. The live one (deployed on Cloudflare) also has redeem codes (`/v1/me/redeem`), invites, the website link code and more. Its newer source was never committed: get it from the Cloudflare dashboard (Workers > `nightshade-cosmetics`) and commit it here before changing the server.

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

## Owner key

- Owner commands in game and the server's `/v1/admin` both check the SHA-256 of `owner.key`. Only the hash is stored (in the client and as the Worker secret `OWNER_HASH`), so the key can't be read back from Cloudflare or recreated.
- The owner keeps the file at `.minecraft/config/nightshade/owner.key` (or the same path inside a launcher instance's folder).
- If it's lost: make a new random key, put its SHA-256 in the Worker secret `OWNER_HASH` (this restores `/v1/admin`), and change the hash in `OwnerKey.java` in all five folders for the in-game commands in the next release.

## Rules from the owner

- Never publish or commit a new version unless the owner asks for it.
- Show Discord posts to the owner as drafts first, and post only once they say so.
- Files are named `Nightshade-Client<version>-<minecraft>.jar` and `Nightshade-<version>.zip`.
- Nightshade content (changelogs, descriptions, posts, the mod itself) never mentions other clients or their people (Lunar, Justice, Itz_cory, OneClient, Polyfrost) or AI.
- Keep changelogs short, plain and friendly, like the ones in `releases/`.

## Related

- **Nightshade Launcher** (Windows launcher with Nightshade cosmetics and points built in): `cory-isz/Nightshade-Launcher`, currently 1.8.5. It publishes a GitHub release automatically whenever its version changes.
- **EmberForge** (Paper server plugins): `cory-isz/emberforge`.
