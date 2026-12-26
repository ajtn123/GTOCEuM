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
- **Ars Meteorites, Far Orbits and GregTech Mineralogy** use their regular branches.
- **An add-on** is right for content that works without core, such as Far Orbits' worlds.
- **Data packs and settings** in `pack/` are enough for many changes.

### Ore generation

[Mineralogy](../mods/gregtech-mineralogy/README.md) selects ore blocks, indicators and veins through the
[ore provider](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/data/worldgen/ores/OreGenerationProvider.java)
in GregTech's `26.1.2-gto` branch. GregTech registers the blocks and owns the single chunk pass and prospecting data.
Mineralogy defines the ore materials, dimension layers, host restrictions and [veins](core/ores.md).
Core supplies the installed destinations, registers the 36 pack materials in order and enables their data packs.
Far Orbits supplies terrain and has no ore or cheese registrations.

Mineralogy owns [40 default GT8 veins](../mods/gregtech-mineralogy/src/main/resources/data/gtceu/gtceu/ore_vein)
under their original IDs. The fork mounts its standalone catalog only without a provider supplying those defaults.
The [114 pack entries](../mods/gregtech-mineralogy/src/main/resources/gtoceum) come from
[`port-mineralogy`](../scripts/port/mineralogy.py). The Overworld keeps separate stone, deepslate and crystal
draws. Both elemental dikes use the recorded vein center. Moon Cheese shares a draw with other lunar minerals
and has its own ground filter so it can form in sand.

With the full pack and default settings, [28 more veins](../mods/gregtech-mineralogy/src/main/resources/data/gregtech_mineralogy/gtceu/ore_vein)
place the source mods' own blocks. Seven new weighted pools run after the existing draws. The Overworld gains
Stellaris titanium. The [biome modifiers](../mods/gregtech-mineralogy/src/main/resources/data/gregtech_mineralogy/neoforge/biome_modifier)
remove 52 named placements. With Far Orbits and no Core, Mineralogy enables a separate set of 12 planetary veins.
GregTech's
`removeVanillaOreGen` switch controls both the vanilla removals (including Terralith coal) and the new debris veins.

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
