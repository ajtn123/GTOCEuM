# Development

Run the commands from the repository root. The examples use PowerShell 7.
On Linux or macOS, use `uv run scripts/dev.py` in place of `.\dev.ps1`.
Use `--help` for a list of commands or `<command> --help` for its options.
If you keep local settings in `local/dev-env.sh`, run `source local/dev-env.sh`
in each new Bash session before running `uv run scripts/dev.py status`.

## Setup

1. Install a 64-bit JDK 25 and [uv](https://docs.astral.sh/uv/) (`winget install astral-sh.uv`). uv gets Python 3.15 and the YAML parser by itself.
2. Run `git submodule update --init --recursive`.
3. Run `.\dev.ps1 build`. The first build downloads and recompiles Minecraft.

`dev.ps1` finds the JDK through `JAVA_HOME`, `PATH` or the usual folders. If NeoForm cannot write `package-info.java` in a sandboxed shell, build once in a normal one.

Logs are in `local/dev/`. `.\dev.ps1 diagnose <log>` sums one up with line numbers.

## Building

| Command | Result |
| --- | --- |
| `.\dev.ps1 build` | Builds and tests every project in the right order and checks the licenses in the JARs |
| `.\dev.ps1 build-runtime` | Builds only the JARs of the mods |
| `.\dev.ps1` | Builds only core |
| `.\dev.ps1 runClient` | Any other word is a Gradle task of core. This one starts core with its libraries only. |

ModularUI, GregTech, AE2 and Ars Nouveau are published to `local/maven`, where the others find them through [`workspace-maven.init.gradle`](../scripts/workspace-maven.init.gradle). Core also compiles against the JARs of GregTech Chemistry, GregTech Mineralogy, Ars Meteorites and Better P2P. Every project has its own Gradle wrapper. Core's versions are in `core/gradle.properties`.

## Play and package

| Command | Result |
| --- | --- |
| `.\dev.ps1 play` | Starts the whole pack in `local/play-modern/client/` |
| `.\dev.ps1 play --fresh` | The same in a new folder |
| `.\dev.ps1 pack` | `pack.mrpack` for Prism Launcher → Add Instance → Import |
| `.\dev.ps1 pack --full` | `pack-full.zip` for a client with Minecraft 26.1.2 and NeoForge 26.1.2.130 |
| `.\dev.ps1 pack --server` | `pack-server.zip` for a server with the same NeoForge. Install it and accept the EULA yourself. |
| `.\dev.ps1 stage` | Installs the pack for tests in `local/pack-runs/` and prints the folder |
| `.\dev.ps1 pastoral-compat` | `local/dev/pastoral-compat.zip` |
| `.\dev.ps1 pastoral-compat --gallery` | The same ZIP and an [offline mineral and texture gallery](pack/rendering.md#mineral-textures) in `local/dev/pastoral-compat.html` |

`play` updates the mods and keeps worlds and your own settings. A default setting changes only while you have not edited it. Close the game first.

Prism downloads the pinned mods itself. **Publish only `pack.mrpack`.** The other two contain mods that [do not allow it](LICENSING.md#publishing).

`stage` checks the hashes of all downloads and takes our builds in place of the pinned AE2. `--build-local` builds them first, `--published` uses only pinned mods. A changed pack index gets a new folder.

**Pinning a mod:** prefer Modrinth. If a file is only on CurseForge, pin it there. Run `packwiz refresh` in `pack/` afterwards and stage again. [Installing packwiz](https://packwiz.infra.link/installation/)

## Tests

| Command | What it checks | Starts |
| --- | --- | --- |
| `.\dev.ps1 check-tools` | Scripts, texts, licenses, converter reports, links and mentions | Nothing |
| `.\dev.ps1 verify-chemistry` | GT8 alone, then GT8 with Chemistry, including native generator values and reloads | Two GameTest servers in sequence |
| `.\dev.ps1 verify-chemistry --client` | Check controller models, fluid textures, tints and Chemistry’s equipment and search tabs before and after a resource reload | Two disposable clients in sequence |
| `.\dev.ps1 verify-core [test]` | Core GameTests with GT8, Chemistry, Mineralogy, AE2 and their dependencies, without JEI or FTB Quests | A server without a window |
| `.\dev.ps1 verify-pack [test]` | GameTests in the staged pack, a comparison of production routes before and after reload, and the [19 survival builds](progression/survival.md#stages) | The same with all mods |
| `.\dev.ps1 verify-space` | Worlds, ores, oxygen, stations, the elevator and restarts | A dedicated server |
| `.\dev.ps1 verify-logins` | Two players at once: cells, terminals, JEI, claims, quests, tunnels, menus | A server and two clients |
| `.\dev.ps1 verify-flight` | A flight to Lunea and back, a leaking shelter, maps | A client |
| `.\dev.ps1 verify-effects` | [Machine effects](pack/rendering.md#machine-effects), as screenshots | A client |

`verify-core` and `verify-pack` take the name of one [test](../core/src/gameTest/resources/data/gtoceum_core/test_instance/), for example `gto_research_branches`. Commands for the pack stage it first. `--reuse` skips that, which is right only if no JAR or setting has changed. `--build-local` builds the mods before.

Use both profiles when changing an optional integration. For example,
`verify-core core_loaded` checks that Core loads without FTB Quests and
FTB Filter System. With those mods present, `verify-pack core_loaded`
also exercises the [ME Quest Detector](core/ae2.md#quest-detector) with
exact items, tags and compound filters.

**Writing a test:** a test that builds a machine needs a [structure](../core/src/gameTest/resources/data/gtoceum_core/structure/) that covers it. The rooms are 5 blocks apart, in changing order and are never cleared, so a machine that sticks out can break its neighbor.

**A longer run of the computing grid,** 12,000 ticks instead of 400:

```powershell
$env:GTO_NETWORK_SOAK = 'true'
try { .\dev.ps1 verify-pack --reuse gto_optical_grid }
finally { Remove-Item Env:GTO_NETWORK_SOAK }
```

### Chemistry and Mineralogy

Each addon has a headless Gradle `test` task. The Chemistry checks inspect the compiled mixins
against the cached Stellaris and Extra Botany Revived JARs. When a pinned download is missing,
those checks skip. Supply the file paths as described in the [addon guide](../mods/gregtech-chemistry/README.md).
Mineralogy checks the built-in data pack paths and reservoir parameters. The pack's `check-tools`
also compares material ownership, both languages, recipe groups, equipment and the GT8 fallback.

The [route audit](progression/routes.md) covers the two standalone installations and
the pack. Run `verify-chemistry` after building GT8 and Chemistry. A full `verify-pack`
compares the installed routes on first load and reload, then checks survival progression.
Use `verify-chemistry --client --profile chemistry` to check the standalone Process Plant,
Heated Reactor and Electrochemical Cell. That profile creates a temporary flat world
so the client has the item components it needs to build the creative tabs.
Before and after a resource reload, the equipment tab and Creative search must
each contain one copy of every Chemistry machine, including the catalyst hatch.
The GT8-only profile stays on the title screen. The machines’ built-in resource
pack loads only when Chemistry registers those machines. Core supplies its own
controllers. The
[client probe](../core/src/gameTest/java/dev/gtoceum/core/ControllerModels.java)
also checks all GT8 fluid models, including both potion variants. The
[Chemistry gallery](pack/rendering.md#chemistry-windows) checks the full pack with
AE2's eight ME machines present.

The `gto_fluids` GameTest checks material identity, aliases, thermal effects and water tags.
`gto_fluid_transport` checks actual buckets, potion contents, pipe and ME cell transfers,
and reservoir depletion. The flight test fills a helmet and a room distributor with
oxygen from GT8.

Use `gto_catalyst_power` for the [late catalyst chain](progression/survival.md#power-for-the-last-catalysts).
It checks voltage rejection with one OpV hatch, then fits the second one and
measures the EU spent on the actual products. It supplies the inputs and fills
the energy buffers directly.

Use `gto_chamber_acceptance` for pressure, vacuum, recipe selection and mixed jobs.
`gto_chamber_products` exercises contested outputs and wear. `ae_pattern_recovery`
checks paid and queued orders on a real ME drive. For a chunk unload and world restart,
run `verify-effects --reuse --shaders off --only window_plant_restart` on a staged pack.
The [factory guide](progression/factory.md#measuring-chemical-plants) describes the
32-controller workload and its timing counters.

The gallery, `verify-space` and `verify-logins` use the [same two saved orders](../core/src/gameTest/java/dev/gtoceum/core/api/pattern/PlantRecoveryTest.java).
Chamber A pauses after two ticks with two charges paid at 600 kPa. Its next request
is one charge at 100 kPa. Chamber B holds finished silica sol behind a closed outlet.
After recovery, opening the outlet must deliver B without drawing power. A must
wait for the full 1,000 mB of high-pressure nitrogen and then deliver exactly
2,000 mB of dinitrogen tetroxide. A saved controller can still say it is formed
while it waits for its hatches to attach.

Use `gto_electrochemistry` for the separate electrode banks. Its high-voltage bath
checks the combined cost of parallel, serial and sub-tick batches against the limiting
electrode, membrane and outlet. `gto_flow_fuel_cell` checks a rejected antimatter
charge, a complete ethanol charge and discharge stalls at both the dynamo and the fluid
outlet. The [standalone checks](progression/routes.md#verify-standalone-installations)
exercise all three Chemistry structures after reload.

### Space

`verify-space` makes a new server that only listens on this computer, with seed 271828 or `--seed N`. It crafts the first tools and the first ME cell from what the world gives, looks for ore and fluids on every world, mines on Lunea, and moves a player with the elevator. Then it restarts the server and checks that machines, storage and paid jobs survive.

- `--start-only` stops after the [first crafting table](progression/survival.md#first-crafting-table).
- `--restore-backup` also loads a backup by FTB Backups and repeats the checks.
- If the watchdog stops the server while generating new terrain, `--timeout-scale 4` allows four minutes for a tick. The setting applies to the temporary server and its restart and backup copies. The default keeps Minecraft's one-minute limit.

### Logins

`verify-logins` uses a server that only listens on this computer. One player reconnects while the other goes on. Nothing touches your own profile. Do not build core meanwhile.

Both clients check the equipment tab and Creative search. Each must list the
14 pack machines once and omit the three standalone controllers. Both clients
check [Chemistry recipes](pack/rendering.md#chemistry-windows) and fluid models
on joining. The returning player repeats the recipe and fluid checks after
recipe synchronization and again after reconnecting. The mounted terminal must
stay open during each check. The [server](../core/src/gameTest/java/dev/gtoceum/core/api/space/MultiplayerFactory.java)
keeps the optical array running, unloads the remote connector and Chemical Plant
together, then checks the original orders on a new controller. It recharges
the two dense cells every 100 successful transfers and records that energy
separately. It leaves both cells alone while the remote chunk is unloaded.

Before the clients join, `verify-logins` generates the terrain at spawn, both workshops, the power towers and both ends of the connector. It releases those chunks so the Plant can still unload during the test.

The pattern terminal must show five rows before the test filters it to row 32
and places a ghost ingredient with JEI. The server also checks each player's
[ME Quest Detector](core/ae2.md#quest-detector) before and after consent.

When startup takes several minutes, add `--timeout-scale 4` to give `verify-logins`
four times as long to start the server and clients and finish the session.
It scales the temporary server's watchdog as in `verify-space`. From pack
configuration onward it allows 120 seconds for a network read and up to
60 seconds for a keepalive reply. Minecraft starts that timer when it
queues a ping. A reload can delay the ping behind recipe data. The server
requires the client's reply to the original ping. Only the loopback test
uses these extended timeouts.

The same option extends the three-minute limit per phase of `verify-flight` and the fifteen-minute limit for the whole `verify-effects` gallery. All four default to a scale of one. The checks for individual actions, the factory workload and the required results stay the same.

- `--1080p` takes larger screenshots, at GUI scales 4 and 3.
- `--shader <ZIP>` turns on a shader pack for one client, for example the staged `client/shaderpacks/photon_v1.4.zip`.

The screenshots in `local/dev/` start with `GridEast-` and `GridWest-`. Look at them, because the test cannot judge them: menus, containers with CozyUI, the terminal, Better P2P, mana filters. In the client's log, the size of `minecraft:textures/atlas/gui.png-atlas` shows whether [too many sprites](forks/modularui.md) are in the atlas.

### Flight

`verify-flight` gives the pilot a suit and two 1,000 mB fuel cells on Pelara.
It supplies a rocket and launch pad for each leg, turns off monsters and
flies by itself. **Do not touch the controls.**
The test checks thrust, altitude, health and oxygen, including a walk on
Lunea. It skips crafting the equipment and recovering the rocket.

The test waits for each of the eleven screens to render before taking
its picture in `local/dev/verify-flight*.png`. The client must receive the
Rings of Velis warning and draw the text on two separate frames. This gives
the cached HUD time to display the new message.
The camera follows the rocket during ascent and returns to its previous
position at the destination menu. The test uses the staged shader
settings by default. On a renderer that cannot run the staged shaders,
use `verify-flight --shaders off` to disable them in the temporary profile.
Use `verify-effects --shaders photon` to check the shader path separately.

### Menus

Core replaces the title and pause menus with Modern UI if that mod is there. `-Dgtoceum.vanillaMenus=true` keeps the normal ones. **Continue** opens the last world or server from `gtoceum-last-session.txt`. The sky behind the menus stands still with Panorama Scroll Speed at zero.

## Converting

[Porting](PORTING.md#converters) describes the converters. Run one at a time.

## Looking without Java

| Command | Result |
| --- | --- |
| `.\dev.ps1 status` | What is ported and what is still missing |
| `.\dev.ps1 port-diff [commit]` | How these counts differ from a commit |
| `.\dev.ps1 refs` | Whether the reference checkouts match the [pinned commits](PORTING.md#references) |
| `.\dev.ps1 audit-…` | [Questions about progression](progression/survival.md#using-the-audits) |
| `.\dev.ps1 audit-ores` | Checks direct ore placements against [Mineralogy's rules](ARCHITECTURE.md#ore-generation). Add `--json` for the full vein and placement inventory. |
| `.\dev.ps1 audit-dependencies` | Writes the [dependency lists](generated/dependency-forest.md) of the staged mods |

`status`, `port-diff`, `refs` and `diagnose` take `--json`. `check-tools` needs neither submodules nor reference checkouts, so CI runs it as well.

`audit-ores` uses source data for GregTech, Mineralogy, Far Orbits and Core, plus the cached Minecraft JAR,
server-side downloads and other local mod JARs. With `--built`, the first three come from their JARs.
Add `--origins` with the GTOCore checkout to verify the 36 ported materials and enumerate
[ore blocks by deposit and host](core/ores.md). With `--built`, the audit compares the packaged
definitions and each pack's compiled ore inventory to the working tree. It also checks the group and
family tags by gem grade. Both modes verify the removal of named ore and scattered ore placements,
including the target states and replacement rules of the 28 native placements
covered by 18 veins. Structures, mixed terrain and crystal growth have separate generation paths.
The `mineralogy` GameTest checks ore blocks, variety tags and processing, regional weights, Lunea ground
filters, dike positions and biome attachments. The `gto_space_progression` test checks the GT8 cheese ore, its drops and reversible food storage.
Run it in both the core and full pack profiles after a build.
