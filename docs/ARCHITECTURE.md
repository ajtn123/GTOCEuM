# Architecture

| Folder | Contents |
| --- | --- |
| `core/` | GTOCEuM Core, the port of GTOCore's gameplay, and its GameTests. A Gradle build of its own. |
| `mods/` | Forks and add-ons as submodules, each with its own build |
| `resources/pastoral-compat/` | The resource pack with textures for the pack's mods, a submodule |
| `pack/` | The packwiz pack: pinned mods, settings and quests |
| `localization/` | All texts as YAML, and the language files made from them |
| `scripts/` | The commands behind `dev.ps1` |
| `docs/` | [This documentation](README.md) |
| `local/` | Ignored by Git: reference checkouts in `local/original/`, built libraries in `local/maven/`, test instances and logs |

## Where work belongs

- **Core** has the gameplay that public interfaces allow. [`GtoceumCore`](../core/src/main/java/dev/gtoceum/core/GtoceumCore.java) registers its content, [`CoreGTAddon`](../core/src/main/java/dev/gtoceum/core/CoreGTAddon.java) connects it to GregTech.
- **A fork's `-gto` branch** has what must change inside that mod: a small hook, or behavior that GTO changed in it. Do not use mixins in core for our own forks.
- **Ars Meteorites and Far Orbits** exist for this pack, so they need no such branch.
- **An add-on** is right for content that works without core, such as Far Orbits' worlds.
- **Data packs and settings** in `pack/` are enough for many changes.

## Core

| Package in `dev.gtoceum.core` | Contents |
| --- | --- |
| `api` | Base classes and systems: machines, structures, research, space, energy |
| `common` | Items, blocks, materials, machine definitions (`common/data/machines`) and their classes (`common/machine`) |
| `data` | Recipes and generated data |
| `ae`, `integration` | AE2 and other mods |
| `client` | Screens, models and effects |
| `mixin` | Changes to mods without a fork here |

`core/src/gameTest/` has the tests and `core/src/artwork/` the programs that draw the textures during the build.

**Converted and handwritten files** are side by side. The header of a converted file names its converter in `scripts/port/`. Change the converter, not the file. [Porting](PORTING.md)

## Scripts

`dev.ps1` starts `scripts/dev.py` through [uv](https://docs.astral.sh/uv/). Tasks that `dev.py` does not know go to core's Gradle.

| Path in `scripts/` | Contents |
| --- | --- |
| `dev.py` | The list of commands |
| `workspace.py`, `build.py`, `licenses.py` | Paths and Java, building all projects, checking JARs |
| `checks.py`, `status.py`, `refs.py`, `diagnose.py` | Checks without Java, counts, reference checkouts, log summaries |
| `pack/` | Staging the pack and exporting it |
| `verify/` | GameTests, test clients and test servers |
| `audit/` | Questions about progression, answered from exported recipes |
| `port/` | The converters from GTOCore |
| `parity/` | Comparing GregTech builds |
| `tests/` | Unit tests |
