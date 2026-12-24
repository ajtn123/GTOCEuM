# Architecture map

This is a navigation aid. See the linked plans for design decisions and implementation detail.

## Entry points

- `README.md` covers JDK setup, Gradle tasks, local fork build order and pack smoke testing.
- `dev.ps1` dispatches the Windows development workflow. `core/` is the NeoForge Gradle build.
- `core/src/main/java/dev/gtoceum/core/` contains core registration and gameplay, divided into `api`, `common`, `client`, `data`, `config`, `mixin` and related packages.
- `core/src/gameTest/` contains NeoForge GameTests. Port planning and coverage are in [core-port](core-port.md), [machines](core-port-machines.md), [recipes](core-port-recipes.md) and [AE2](core-ae.md).

## Where work belongs

- Put gameplay using public APIs in core. [GtoceumCore](../core/src/main/java/dev/gtoceum/core/GtoceumCore.java) initializes registries. [CoreGTAddon](../core/src/main/java/dev/gtoceum/core/CoreGTAddon.java) hooks into GregTech recipe loading and replacement. Put internal changes in the corresponding GTO branch. GregTech owns the miner queue and AE2 owns interface paging, stock validation and standard cell capacities. The core miners and interface blocks supply the gameplay choices. Ars Meteorites and Far Orbits are pack-specific without separate GTO branches. See the [GregTech fork plan](forks/gregtech-modern-gto.md).
- Use an independent addon when content can stand alone. [Stellaris integration](forks/stellaris.md) places destinations in `mods/stellaris-far-orbits`. GregTech-dependent space gameplay belongs in core.
- Forks and addon checkouts are under `mods/`. [Mod integration](mod-integration.md) records selected dependencies and compatibility work. Fork-specific plans are under [docs/forks](forks/).
- `lib/` is reserved for licensed ports from GTOUtils, GTORenders and DataSyncLib. See [lib README](../lib/README.md).

## Source, generated and shipped files

- Core mixes generated and handwritten files under `core/src/main/`. Check the header for the converter. Machine declarations live in `common/data/machines`, implementations in `common/machine`, generated recipes in `data/recipe` and conversion scripts in [scripts/core-port](../scripts/core-port/).
- Generated resources are kept under source sets such as `mods/gregtech-modern/src/generated/resources/`; check the owning build before editing generated output.
- `pack/` is the packwiz manifest and index. `scripts/stage-pack.ps1` stages selected pinned and local mod builds into `local/pack-runs/`.
- Git ignores `local/`, including the reference checkouts in `local/original/`. Port references and revisions are recorded in [core-port](core-port.md).
- [Localization](../localization/README.md) covers the YAML texts, quests included, and the language files that scripts write from them. The core bundles `localization/gtoceum_core` and `localization/gtoceum_tooltips` at build time.

## References and submodules

- `.gitmodules` declares dependency forks including GregTech Modern, ModularUI, AE2, Ars Nouveau, BetterP2P, Ars Meteorites and Far Orbits. Their paths under `mods/` are submodules.
- Reference checkouts under `local/original/` inform ports but are ignored by Git. Consult the relevant fork or port plan for revisions and license requirements before reusing code or assets.
- The repository [AGENTS.md](../AGENTS.md) and [license notes](../lib/README.md#licensing) govern porting and attribution.

## Far Orbits

`mods/stellaris-far-orbits` is the standalone Stellaris addon for destination dimensions and planet data. The current split, content coverage, checks and licensing are documented in [the Stellaris plan](forks/stellaris.md). Core's optional integration and remaining progression work are tracked in [mod integration](mod-integration.md).
