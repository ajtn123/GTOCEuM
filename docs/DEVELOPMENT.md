# Development commands

Run these commands from the repository root in PowerShell 7 on Windows. Helpers use Python 3.11+. `check-tools` and the [converters](#regenerate) also need [uv](https://docs.astral.sh/uv/), which runs the pinned YAML parser. Set `GTO_PYTHON` to an interpreter path to override discovery. Gradle tasks require JDK 25. See [setup and pack prerequisites](../README.md) for local forks and packwiz.

## Survival factory replay

Run `./dev.ps1 audit-balance --replay` for the [progression bypass review](balance-review.md). Add `--stellaris-dev` for the second profile. This uses the same exports as the factory replay and never modifies pack recipes.

Run `./dev.ps1 audit-factory` against the stable pack export or add `--stellaris-dev`. See [factory audit](factory-audit.md) for setup, power budgets and ledger fields.

## Play and package

Run `.\dev.ps1 play` to refresh the local runtime mods and launch Gradle's `runClient` with the full pack. Plain `.\dev.ps1 runClient` uses the core development profile. Close the game before refreshing the same profile.

The persistent profile is `local/play-modern/client/`. Each `.\dev.ps1 play --fresh` creates a new `local/play-fresh-*/client/` and prints the path. Saves stay in their original profiles, including older `local/pack-runs/` instances. Existing options and Iris settings are preserved. Other defaults update only while they match the previous managed copy. The launcher refreshes pack binaries at their managed paths and removes obsolete managed binaries only if unchanged.

All export commands build from clean staging directories and write to the repository root. They include the compiled core and omit personal saves, logs and settings.

- Import `pack.mrpack` from `.\dev.ps1 pack` through [Prism Launcher → Add Instance → Import](https://prismlauncher.org/wiki/help-pages/zip-import/). Prism downloads pinned mods, resource packs and shaders from Modrinth and CurseForge. Review any external download prompt for `edge.forgecdn.net`. The archive includes local builds and settings in shared and side-specific overrides.
- Extract `.\dev.ps1 pack --full` output `pack-full.zip` into a Minecraft 26.1.2 client instance with NeoForge 26.1.2.130 installed.
- Extract `.\dev.ps1 pack --server` output `pack-server.zip` into a matching NeoForge server installation. Install the server and handle its EULA separately.

These are local builds. Check redistribution permissions for embedded mods and packs before publishing any archive. Build and staging logs live in `local/dev/`.

## Build the workspace

Run `.\dev.ps1 build` (alias `build-all`) or `python3 -B scripts/dev/workflow.py build-all` with JDK 25 and the submodules initialized. Each build uses its own Gradle 9.9.4 wrapper with a pinned distribution checksum. CozyUI Modern pins ModDevGradle 2.0.150 and NeoForge 26.1.2.130 in `build.gradle`. ModularUI and GregTech use `gradle/libs.versions.toml`, and the other projects use `gradle.properties`.

The command publishes ModularUI, GregTech Modern, AE2 and the shaded Ars Nouveau JAR, in order, into the ignored `local/maven` repository. Gradle uses the forks’ publications via [a workspace init script](../scripts/dev/workspace-maven.init.gradle). Core resolves the workspace coordinates (with versions in `core/gradle.properties`), not `~/.m2`. GuideME is a transitive runtime dependency of AE2 in standalone runs; pack runs use the staged mods. The command also builds CozyUI Modern, Better P2P, Ars Meteorites, Far Orbits, lib and core GameTest classes. Better P2P uses its standalone AE2 dependency. Logs go to `local/dev/build-*.log`. Run `.\dev.ps1 verify-pack` separately to stage and test the pack. The staging list in `scripts/local-mods.json` covers only the mods bundled from local builds.

The staging script installs Pastoral, Photon and [CozyUI Modern](../mods/cozyui-modern/README.md) on clients. The login fixture checks the procedural chest and Pastoral selection. Inspect `local/dev/GridEast-skin-0.png` through `-5.png` for the Ender Chest, red and blue shulkers, dispenser, dropper and ordinary chest respectively.

Compare `GridEast-skin-1.png` with `GridEast-jei-search.png` for the same red shulker before and during a diamond search. The blue shulker capture follows clearing the query. Check that JEI retains the search bar and hides the item grid when the query is empty.

Use `./dev.ps1 verify-logins --1080p` for native 1920 × 1080 screenshots at GUI scales 4 (GridEast) and 3 (GridWest). The fixture checks the PNG dimensions and saves these captures with a `-1080p.png` suffix.

The disposable login clients disable shaders unless `--shader` specifies a ZIP for GridEast. For Photon, pass the staged `client/shaderpacks/photon_v1.4.zip` path. Run this fixture separately from other Gradle runs.

Both login profiles open an HV macerator and capture `gt-macerator` at each GUI scale. They check the shared slot and animated gradient, and reject accidental stitching of the full chest sheet or GregTech background. Check `minecraft:textures/atlas/gui.png-atlas` in the client log after changing [ModularUI's sprite list](forks/modularui.md) or the enabled packs.

Historical measurements before switching to Pastoral and Photon follow.

| Minecraft 26.1.2 client | Previous GUI atlas | With explicit ModularUI sprites | RGBA8 allocation |
| --- | --- | --- | --- |
| CozyUI+ no-fonts 1.11 and Sequent | 16384 × 16384 | 4096 × 4096 | 1,024 → 64 MiB |
| CozyUI Modern without either bitmap pack | 8192 × 8192 | 4096 × 2048 | 256 → 32 MiB |

The GUI atlas uses a single RGBA8 level. These figures cover that allocation only. Standalone images can still consume GPU memory when opened, and switching textures can affect draw batching. Measure total GPU memory and frame times separately.

## Check survival routes

A full `verify-pack` run also checks 19 milestone builds. Results are in `local/dev/survival.log` and `local/dev/survival-dev.log`. Use `python scripts/dev/survival.py --check --json` on the last staged export for quantities and blocked core jobs. Add `--stellaris-dev` for the development profile. Use `python scripts/dev/survival.py --tier EV moon_data_chip` or `python scripts/dev/survival.py --bill 256 nanotube_spool` for individual routes. See [assumptions and limits](survival-progression.md#how-to-read-the-results).

## Inspect without starting Java

| Command after `.\dev.ps1` | Result |
| --- | --- |
| `status` | Inventory counts and leading omissions. Machine counts use generated blockstates. |
| `port-diff HEAD^` | Compare the working tree with a commit containing converter reports. Defaults to HEAD. |
| `refs` | Compare the 12 [documented checkouts](core-port.md#references) with local Git HEADs without fetching. The [upstream record](UPSTREAM.md) distinguishes updated references from ported changes. |
| `diagnose local/dev/verify-pack.log` | Summarize tests, recipe counts, conflicts and errors with line numbers. |
| `check-tools` | Run Python tests and check converter totals, resources, language files, research translations and Java notices. |

The first four commands accept `--json` for detail. For offline CI or Linux use `python3 -B -X utf8 scripts/dev/report.py check-tools`. This needs neither submodules nor the original sources. uv downloads the YAML parser on the first run.

## Verify gameplay

Prefer Modrinth for new packwiz pins. For a source-only change, match the exact JAR by hash, retain its filename and side, and use the Modrinth version’s SHA-512 and direct download URL. Keep CurseForge when the same build is unavailable. Run `packwiz refresh` from `pack/` and stage both profiles.

Run `./dev.ps1 verify-logins` after staging the stable pack to open two test clients. A disposable offline development server binds only to 127.0.0.1. One player rejoins while the second keeps transferring EU. Both clients check inventory gestures, saved sort bindings, Pinyin search, JEI registration, both portable cell screens and the five slots on the right of the issued crafting terminal. See the `GridEast-issue-terminal` and `GridWest-issue-terminal` captures in `local/dev/`. The clients edit a pattern row through JEI, set a 5-billion-item target on page four of the tier V cable part and edit both ExtendedAE tag buses. Add `--1080p` to capture both GUI scales at 1920×1080. The server checks seven temporary detector tasks, a terminal reopened after recipe sync, cell contents after reconnect and an in-flight restock with a second player still online. Its switched optical array and ME power supply stay active during connector unload. The test quests live only in the disposable server. Let the login run finish before rebuilding core resources. The reconnect reads live pack metadata from the build directory. Logs are under `local/dev/login-*.log`.

The same run covers the three JEI nanite tabs, survey and research lookup, gear and queued rewards across two respawns, claim and ME controller revocation, Xaero pins, food history, resource and data pack probes and the Ars guidebook index after reload. See [rendering checks](rendering.md) for the survival HUD and animated item screenshots. Add `--shader path/to/pack.zip` to enable an existing shader on GridEast only. No settings or test quests are written to the player profile.

The login fixture also picks up a charged Mana Tablet and right-clicks the ghost slots of an Export Bus, an ME Interface and a Pattern Encoding Terminal. It checks the JEI converter round trip, and the server reads back the filter, stock amount and encoded 29-mana input. See `local/dev/Grid{East,West}-mana-{export,interface,processing,encoded}.png`.

The default login check compiles against the staged [Better P2P](forks/better-p2p.md) JAR. Each client opens an Advanced Memory Card on its own ME tunnel, links a second tunnel and names the pair. The server checks roles, frequency, name and the output's live input. See `local/dev/login-server.log` and `local/dev/Grid{East,West}-better-p2p.png`.

After a staged reload, run `python scripts/dev/progression.py --check` to test the machine and research constraints. Use `python scripts/dev/progression.py --bill 1 rocket_drive_1` to inspect [batched material costs](supply-sources.md#batch-quantities). Use `python scripts/dev/supply_sources.py` for [missing source classifications](supply-sources.md) and `python scripts/dev/research_audit.py` for the [normal research tree comparison](research-audit.md). Both read the staged server’s `supply-graph.json`. They accept `--stellaris-dev`.

After a staged reload, run `python scripts/dev/supply.py --baseline cosmic_mainframe` for the immediate missing ingredients. Use `--sources` for one set of unproduced inputs that would make a route reachable. The script chooses alternatives locally and does not guarantee the smallest set. Omit both options to inspect cycles after granting all unproduced inputs. Use `--stellaris-dev` for the development profile. Both reports assume external mods supply their ingredients and ignore machine access, research, amounts and power.

```powershell
.\dev.ps1 verify-core gto_research_branches
.\dev.ps1 verify-core
.\dev.ps1 verify-pack
```

To extend the combined ME and optical workload from 400 to 12,000 game ticks, run the following in PowerShell against a staged pack.

```powershell
$env:GTO_NETWORK_SOAK = 'true'
try { ./dev.ps1 verify-pack --reuse gto_optical_grid }
finally { Remove-Item Env:GTO_NETWORK_SOAK }
```

Use a test filename without the extension from [test instances](../core/src/gameTest/resources/data/gtoceum_core/test_instance/). Both verification commands accept one test. A full core run builds the jar, checks packaged licenses and runs every test. A full pack run stages mods, runs every test and compares recipe counts before and after reload. Both check the fresh GameTest XML against the requested tests. A test that builds a machine needs a [structure](../core/src/gameTest/resources/data/gtoceum_core/structure/) that covers it. The runner places the rooms 5 blocks apart, in an order that changes, and never clears them, so a machine outside its room can break a neighbour's.

Use `verify-pack --build-local` after changing local mods. Use `verify-pack --reuse` only when the current index has already been staged and the jars and configuration are unchanged. The index hash alone cannot detect a rebuilt jar.

Run `./dev.ps1 verify-space --reuse --start-only` to [check the first crafting table](survival-progression.md) in a fresh Overworld. Add `--seed 314159` for the second fixture or `--stellaris-dev` for the other profile. This test stops before the flight and restart checks.

The `verify-logins` clients also open the synced FTB research task, exercise empty and matching tree searches, check the equipped cell shortcuts and reconnect across a global data reload. The fixture requires the staged GreyTech chapter and its translations.

Both clients capture the Modern UI title and pause menus in `local/dev/Grid{East,West}-{main,pause}-menu.png` and click Back to Game before testing portable cells. Check the captures for a visible star field on the title screen, the live world on pause and a dark panel limited to the buttons. Both menus share `client/menu/MenuLayout.java`. Every screen using Minecraft’s panorama shares the orbital sky in `OrbitBackdrop.java` and `shaders/core/orbit.fsh`. Check the world list, creation, loading and saving screens. Each screen retains its own blur and overlays. Setting Panorama Scroll Speed to zero freezes the sky. Nether and End portals keep their own backgrounds.

For troubleshooting, launch with `-Dgtoceum.vanillaMenus=true` to keep the original screens. Clients without Modern UI also use the original screens. Continue reads `gtoceum-last-session.txt` in the game directory. It requires a local save or a server address still in Minecraft's server list. LAN and Realms sessions clear the shortcut. The test clients use a disposable LAN connection.

Run `./dev.ps1 verify-space` or `./dev.ps1 verify-space --stellaris-dev` to check natural ore generation and bedrock fluid yields. Both accept `--reuse` after staging. The disposable server keeps ticking without connected players so that long chunk-unload tests can finish. Each run copies the staged server mods, configuration and existing Far Orbits development server EULA into a temporary directory. The server binds to loopback, generates seed 271828 by default, crafts a first ME cell using generated Ancient World resources and a supplied workshop, checks powered round trips to the void, flat world and Nether, checks up to 16 grid centers per destination including natural Tartarite on the Solar Surface, runs an MV drill against each deposit, processes two natural water buckets through an MV electrolyzer and mixer, checks tier 1 oxygen refill, mines a natural lunar ore into a survival inventory, separately verifies lunar ore delivery to an AE2 cell, checks fuel selection and capacity, tests lunar transfer, exercises a docked orbital collector and transfers a simulated player up and down a powered Space Elevator, then shuts down. Use `--seed 314159` for a different world. Add `--restore-backup` to schedule a one-minute FTB backup in the temporary server. After the ordinary restart, another fresh server runs the same factory checks against the archived world. Non-default seeds get their own logs under `local/dev/verify-space*.log`.

Run `./dev.ps1 verify-flight --reuse` or `./dev.ps1 verify-flight --reuse --stellaris-dev` with the corresponding staged pack. Each opens Minecraft in a disposable survival world. The test disables natural monster spawning and excludes arrows in this world to isolate damage from flight and exposure. Leave the client controls alone while it flies Earth–Moon–Earth. Before launch it builds a sealed room in Saturn’s Ring. It checks that the unpressurized room offers no protection, that a powered oxygen distributor protects the interior and that a breach damages a survival occupant and sends the ring warning. The dedicated server runs the same check. The fixture equips the full Stellaris suit and tier 1 oxygen module, packs both fuel cells on Earth, supplies satellite components and runs a Moon survey and scanner. The pilot aims at their powered ME storage array and opens `/gto_grid map`. The test checks for the array’s Xaero pin button, both elevator interactions, a tier V ME stock request and the shelter warning before supplying a fresh empty rocket on each pad. It checks slot refueling, sends Stellaris launch and braking inputs, opens the map from the planet screen, selects Saturn Ring and Barnarda C, returns to Stellaris, sends the destination packet, checks both touchdowns and verifies lunar oxygen consumption on foot. It requires two star map captures and four ascent and descent screenshots under `local/dev/verify-flight*.png`. Loading warnings stay in `local/dev/verify-flight*.log`. Resource pack fallback, a passenger update for an unknown entity or a missing success marker fails the command.

Run `./dev.ps1 verify-effects --reuse` to screenshot every [machine effect](rendering.md#machine-effects) in a client.

Each step overwrites its own log in `local/dev/`. Focused tests use separate logs. Read the summary first, then inspect the indicated lines. Other arguments go straight to Gradle, for example `.\dev.ps1 runClient`.

### Stellaris development profile

The published pack stays on Stellaris 2.0.11. To exercise the 2.1 travel APIs locally, use JDK 25 and the upstream `26.1-dev` checkout. Clone only if the directory is absent. The tested commit is `99a574b40a6ff1a66804af37c896bb4645298f4c` (2.1.0-alpha-1).

```powershell
git clone --branch 26.1-dev https://github.com/st0x0ef/stellaris-2.0.git local/stellaris-reference
git -C local/stellaris-reference switch --detach 99a574b40a6ff1a66804af37c896bb4645298f4c
.\local\stellaris-reference\gradlew.bat -p local/stellaris-reference :neoforge:build
.\dev.ps1 verify-pack --stellaris-dev
.\mods\stellaris-far-orbits\gradlew.bat -p mods/stellaris-far-orbits -I ../../scripts/dev/stellaris-dev.init.gradle runGameTestServer
```

The pack workflow replaces the Stellaris pin only in `local/pack-runs/<index hash>-stellaris-dev`. To stage without running tests, use `.\scripts\stage-pack.ps1 -StellarisDev`. Keep one assembled 2.1 JAR in `local/stellaris-reference/neoforge/build/libs`. Both workflows exclude the raw and source JARs. The Gradle init script switches Far Orbits' test and runtime dependencies and uses separate game directories. Its GameTest checks destination data and terrain noise. Flight, landing and return still need client checks.

## Regenerate

Check `.\dev.ps1 refs` and the [source revision](core-port.md) first. The converters read `local/original/GTOCore-Main`. Save any manual work in generated directories first.

- `port-lang` converts the [YAML texts](../localization/README.md#editing) into the language files of the quests, the machine tooltips and, merged with GTOCore's names, core. It needs no JDK.
- `port-machines` regenerates machines, runs data generation and copies owned models. The copy step clears the scratch directory `core/src/generated`.
- `port-recipes` regenerates recipes and research branches.
- `port-all` first regenerates planetary material lists, ore veins and bedrock fluid packs with `port_space_ores.py` and `port_space_fluids.py`, then runs both workflows in that order. Run one converter workflow at a time because they share outputs.

Each workflow refreshes localization and reports changes against HEAD. Inspect `git diff --stat` and the changed omission groups. Edit the responsible converter and regenerate to correct generated output. Run `check-tools` and the relevant GameTests before committing.
