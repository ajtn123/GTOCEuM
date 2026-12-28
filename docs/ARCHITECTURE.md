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
- **Ars Meteorites, Far Orbits, GregTech Chemistry and GregTech Mineralogy** use their regular branches.
- **An add-on** is right for content that works without core, such as Far Orbits' worlds.
- **Data packs and settings** in `pack/` are enough for many changes.

### Chemistry and natural fluids

[GregTech Chemistry](../mods/gregtech-chemistry/README.md) and [GregTech Mineralogy](../mods/gregtech-mineralogy/README.md)
both depend on GT8. Core loads after both and supplies research, equipment layouts, progression and
cross-mod recipes.

| Change | Where to edit |
| --- | --- |
| Chemical definitions, secondary phases and reactions | [Chemistry](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry) |
| Casings, parts, membrane wear, catalyst hatches and water stages | [Chemistry machines](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine) |
| Reservoir yields, lake placement and air collection | [Mineralogy resources](../mods/gregtech-mineralogy/src/main/resources) and [Atmospheres](../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Atmospheres.java) |
| Material registration, fluid transport, saved fields and depletion | [GT8](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api) |
| Progression and recipe output | [CoreChemistry](../core/src/main/java/dev/gtoceum/core/common/recipe/CoreChemistry.java) and [AtmosphericRecipes](../core/src/main/java/dev/gtoceum/core/api/space/AtmosphericRecipes.java) |

GT8 retains its native chemistry and default deposit pack if their respective providers are absent.
Chemistry's optional [mixins](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/integration)
bind Stellaris and Extra Botany to GT fluids. Mineralogy suppresses the separate Stellaris oil roll.
Water, lava and NeoForge milk retain their native implementations. GT8 associates them with materials
and supplies the potion fluid, whose contents travel on individual fluid stacks.

### Ore generation

[Mineralogy](../mods/gregtech-mineralogy/README.md) selects ore blocks, indicators and veins through the
[ore provider](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/data/worldgen/ores/OreGenerationProvider.java)
in GregTech's `26.1.2-gto` branch. GregTech registers the blocks and owns the single chunk pass and prospecting data.
Mineralogy defines the ore materials, dimension layers, host restrictions and [veins](core/ores.md).
Core supplies the installed destinations, registers the 36 pack materials in order and enables their data packs.
Far Orbits supplies terrain and has no ore or cheese registrations.

GT8 calls [Mineralogy's chunk handler](../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/OreDistricts.java)
after ordinary placement to add the local part of an industrial deposit and save initial layer counts.
Core installs a [mining driver](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/common/machine/trait/miner/MiningDriver.java)
on GT's miners and deep drills. [Physical work orders](core/mining.md) live in Core and use actual machine
inventories, energy and filters. GT's standalone fallback remains available without Core.

[Mineralogy's catalog](../mods/gregtech-mineralogy/src/main/catalog) records mineral groups, variety parents
and the ore blocks needed outside the vein grid. Gradle reads it together with the
[veins](../mods/gregtech-mineralogy/src/main/resources/veins) and [pack rules](../mods/gregtech-mineralogy/gradle/resource-paths.json)
to determine eligible rock and mineral pairs before block registration. The fork supplies the factories,
links varieties to their processing materials and keeps its standalone veins disabled when Mineralogy is installed.

The full pack loads 157 grid veins and four features. A vein's ID is its path below `veins/` in the
`gregtech_mineralogy` namespace. Mineralogy samples biomes at each draw's horizontal center, adjusts
relative weights and returns the winners to GregTech. Moon Cheese shares a draw with the lunar minerals
and has its own ground filter for sand. Three veins can replace a few connected ore positions with a
[collectible pocket](core/ores.md#collectible-pockets). The generator rolls once per body before GregTech
splits the plan by chunk. This adds no grid draws or terrain scans.

The [replacement rules](../mods/gregtech-mineralogy/src/main/resources/replacements) remove 52 named
placements at default settings. Eighteen veins cover 28 of those placements using the source mods' own
blocks. GregTech's `removeVanillaOreGen` switch controls the vanilla removals, extra Terralith coal
and the two height profiles in the Nether debris vein.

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
