# AstraTiers (TierTagger fork)

Client-side Fabric mod (Minecraft 1.21.11) that shows a player's **AstraTiers** tier in front of their
name — nametag, tab list and text displays — like `HT3 | Steve`.

Data comes from the public AstraTiers API (no key needed): `https://astratiers.xyz/api/v1`

| Used endpoint        | Purpose                                         |
|----------------------|-------------------------------------------------|
| `/players/PSEUDO`    | tier per gamemode, points, global position      |
| `/gamemodes`         | list of gamemodes (id + display name)           |

Requirements: Fabric Loader 0.17+, Fabric API, [ukulib](https://modrinth.com/mod/ukulib) (config screen).

## How it works
* The API identifies players by **username**, so the cache (`TierCache`) is keyed by lowercase username
  (the original TierTagger used UUIDs).
* Profiles are fetched **lazily, one request per player**, on a pool of 3 threads, cached 10 min
  (5 min for unranked/unknown players). Nothing is ever downloaded in bulk.
* Tiers are parsed from strings like `HT3` / `LT1` (`PlayerInfo.Ranking.parse`).
* Gamemodes are loaded from `/gamemodes` at startup (built-in `GameMode.DEFAULTS` as fallback); an unknown mode coming from the
  API is still displayed with its raw id.
* `/astratiers <player>` prints a player's tiers in chat; the config screen (ukulib / Mod Menu) has a
  gamemode selector, "highest tier" mode, icons, tier colors and a player search screen.

## Supported versions
One repository, one jar per Minecraft version: **1.20.6**, **1.21.11**, **26.1**, **26.2**, and **26.3**.

Older Fabric lines are being added in build-verified stages; 1.20.6 is the first target in that
backport effort. Minecraft 1.14.4 through 1.19.4 are not supported yet.

```
src/main/                    shared code + assets (API client, cache, models, config, mixins, icons, lang)
versions/<mc>/build.gradle.kts, gradle.properties   per-version dependencies (loader, Fabric API, ukulib)
versions/<mc>/src/main/      the only code that differs between versions:
    Compat.java              commands, overlay message, keybinding and player-name APIs
    tierlist/*Screen.java    search + profile screens (rendering APIs differ by version)
    resources/fabric.mod.json
```

### Build
Run Gradle with **JDK 25** (the 1.21.11 jar is still compiled for Java 21 with `--release 21`).
```
./gradlew build                  # all supported versions
./gradlew :mc1_20_6:build       # only 1.20.6
./gradlew :mc1_21_11:build       # only 1.21.11
./gradlew :mc26_1:build          # only 26.1
./gradlew :mc26_2:build          # only 26.2
./gradlew :mc26_3:build          # only 26.3
./gradlew :mc26_3:runClient      # dev client
```
Jars: `versions/<mc>/build/libs/AstraTiers-1.0.0+mc<mc>.jar` (use the one without `-dev` / `-sources`).

### Adding another Minecraft version
1. Add the version to `supportedVersions` in `settings.gradle.kts`.
2. Copy the closest `versions/<mc>` folder, then fix `gradle.properties`, `fabric.mod.json` and the files in
   that folder until it compiles. Put any new difference inside `Compat` (or the screens) rather than in `src/main`.

## Icons
Mode icons are the ones shipped with TierTagger. `spear` has no icon yet: add a png in
`assets/astratiers/textures/`, a glyph in `assets/minecraft/font/default.json`, and a `case` in
`GameMode#iconAndColor`.

## License / credits
Derived from [TierTagger](https://github.com/mctiers-dev/TierTagger) by **uku** and **netiyiy**
(original creator), licensed under **MPL-2.0** (see `LICENSE`). Modified files stay under MPL-2.0 and
their source must remain available; keep the credits in `fabric.mod.json`.
