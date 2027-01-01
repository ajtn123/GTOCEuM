# Architecture

| Folder | Contents |
| --- | --- |
| `core/` | GTOCEuM Core, the port of GTOCore's gameplay, and its GameTests. A Gradle build of its own. |
| `mods/` | Forks and add-ons as submodules, each with its own build |
| `resources/pastoral-compat/` | The resource pack with textures for the pack's mods, a submodule |
| `pack/` | The packwiz pack: pinned mods, settings and quests |
| `localization/` | Our texts as YAML, also those for the mods in `mods/`, and the language files made from them |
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
both depend on GT8. Core loads after both and supplies research, progression and cross-mod recipes.

| Change | Where to edit |
| --- | --- |
| Chemical definitions, hazards, secondary phases, native and industrial reactions | [Chemistry](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry) |
| Balanced reactions, grades, directions and allowed machines | [Reaction catalog](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction) and [GT8 recipe output](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe/ReactionRecipes.java) |
| Pack recipe replacements and ownership checks | [Chemistry converter](../scripts/port/chemistry.py) and [conversion tests](../scripts/tests/test_chemistry.py) |
| Equipment registration, plant layouts, port rules, machine logic and water treatment | [Chemistry machines](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine) |
| Casings, glass, parts, hatches and industrial fluid textures | [Chemistry assets](../mods/gregtech-chemistry/src/main/resources/assets/gregtech_chemistry) |
| Pack controllers, structure files and extension slots | [CorePlants](../core/src/main/java/dev/gtoceum/core/common/chemistry/CorePlants.java) and [patterns](../core/src/main/resources/gtoceum_core/pattern) |
| Chemical Plant and Complex scheduling, per-chamber hatches, settings and shared pressure | [ChamberRecipeLogic](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine/ChamberRecipeLogic.java), [pressure](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine/ChamberPressure.java), [controller](../core/src/main/java/dev/gtoceum/core/common/chemistry/ChemicalPlantMachine.java) and [panel](../core/src/main/java/dev/gtoceum/core/common/chemistry/ChamberPanel.java) |
| Reservoir yields, lake placement and air collection | [Mineralogy resources](../mods/gregtech-mineralogy/src/main/resources) and [Atmospheres](../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Atmospheres.java) |
| Material registration, fluid transport, saved fields and depletion | [GT8](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api) |
| Special reagents, conditions, generator scaling and recipe output | [CoreReagents](../core/src/main/java/dev/gtoceum/core/common/recipe/CoreReagents.java) and [CoreChemistry](../core/src/main/java/dev/gtoceum/core/common/recipe/CoreChemistry.java) |
| Pack collection machines | [AtmosphericRecipes](../core/src/main/java/dev/gtoceum/core/api/space/AtmosphericRecipes.java) |

GT8 runs one base chemistry pass. Its [provider](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/addon/ChemistryProvider.java)
selects Chemistry's implementations when installed. GT8 keeps the built-in recipes for standalone use.
Without Core, Chemistry provides a process plant, heated reactor and electrochemical cell with 19 modes.
With Core, specialized controllers use Chemistry's plant definitions and shared equipment.
GT8 chooses default deposits and atmospheric collection separately when Mineralogy is absent.

On each recipe reload GT8 also opens a [material handler](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/addon/MaterialChemistry.java).
It selects the eligible materials and offers their decomposition, ore grades, crystallization
and hot ingots to [Chemistry](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe/MaterialTreatments.java).
Chemistry validates the grade-specific recoveries before registering them under the existing
GT8 recipe IDs. Each declined operation uses its native handler. Alloy blast recipes remain
independent of cooling. The catalog keeps no live inventories or recipe output between reloads.

During machine recipe registration, the same provider hands single-block and large Chemical Reactor crafts
to [ReactorCrafts](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe/ReactorCrafts.java).
The [Core converter](../scripts/port/recipe_rewrites.py) passes its ULV machine and motor to that
builder in Core's own recipe pass. Only the shaped craft registers recycling data. Core derives
dismantling from the actual Assembler batch size.

The provider supplies a fresh [ReactorLogic](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine/ReactorLogic.java)
for each ordinary reactor and the large controller. Core uses the same factory for ULV. GT8 alone
creates standard recipe logic. The optional [preparation hook](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/machine/feature/IRecipeLogicMachine.java)
applies settings before GT modifiers. The lock retains the registry recipe and only the working copy
gets the operating point. The Chemical Plant and Complex call the same calculation separately for each chamber. The Complex can link a chamber to another chamber’s exclusive GT outputs through a [view of the physical inventory](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine/ChamberBuffer.java).

The provider supplies the large controller and pattern under GT8's own ID. The
[shell](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine/ReactorShell.java)
is derived from the structure cache on formation. A route explicitly allows steel on its ordinary
recipe. GT8 copies that marker to the large type. The steel controller checks eligibility before
modification and uses GT's input and output limits for up to four simultaneous charges. PTFE
restores native perfect overclocking. Both paths keep GT batch mode and part checks. Core's
heat condition reads the fitted coil and paid point. Without Chemistry the original PTFE
structure, HV craft and overclocking remain in GT8.

[ProcessFitting](../core/src/main/java/dev/gtoceum/core/common/chemistry/ProcessFitting.java)
registers the leaching lid and manifold, flotation aerator, rare earth cascade, precision cooling section and two dryer upgrades as single-vessel parts.
Another three [production sections](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine/structure/ProductionSection.java)
fit the GT8 Cracking Unit and Large Chemical Bath. The same controller can form the normal
structure or an entire upgraded layout. The section sits directly behind the controller.
[Installation and recovery](progression/chemistry.md#upgrading-a-cracking-unit-or-large-chemical-bath)
describe the host position and how to finish a paid charge after a layout change.

Chemistry defines thirteen [flotation feeds](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/FlotationFeed.java).
Core adds [two later treatments](../core/src/main/java/dev/gtoceum/core/common/recipe/FlotationReagents.java)
per feed when building the catalog, and provides the milled ore prefix during recipe registration.
The [dryer](../core/src/main/java/dev/gtoceum/core/common/chemistry/VacuumDryerMachine.java)
records its temperature and mode-specific fittings on each paid batch. Chemistry's
[equipment rules](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine/DryingChamber.java)
check restored jobs against the current heat and vacuum supply.

Chemistry builds the [reaction catalog](core/recipes.md#chemical-reactions) once from material IDs,
phases and formula units. Each reload resolves the GT8 materials. The registration group selects the
base pass or the industrial recipe book independently of the equipment. The latter uses Core's
namespace and requirements in the pack. Standalone Chemistry supplies its own industrial book.

Each [batch](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/Batch.java)
provides ordered feeds and products. Equations check fixed compositions, while one-way recoveries
describe variable-grade streams and independent rolls. Reusable catalysts participate in lookup
and occupy a real input slot. Their quantity stays fixed when the route scales its feed.
[Resin columns](core/production.md#rare-earth-recovery) generate the shared stages and define
their engraving costs. The recipe adapter binds the carrier and the available engraving machines.

[Special reactions](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/SpecialReaction.java)
carry an ordered set of feeds, fixtures, yields and controller requirements. The
[writer](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe/SpecialRecipe.java)
retains component predicates, selector positions, chance rolls and cell transfers. The
[converter](../scripts/port/chemical_specials.py) applies this model to the selected
pack loaders after resolving optional ingredients. A final compile checks each declaration
and reports its source if registration would otherwise be lost.

GT8 and Core use the same [coil discounts](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/common/data/GTRecipeModifiers.java)
for the standard Cracking Unit and its Large Cracking Bank. The threaded Hub uses full power. Each tier above Cupronickel saves 10% of the overclocked
voltage, up to 80%. The blast furnace applies its temperature discount before overclocking.
Both discounts preserve amperage and leave at least one EU/t per amp on powered jobs.

Catalog recipes set `GTRecipe.WAIT_FOR_OUTPUTS`. GT8 carries the flag into large reactor copies
and single distillery cuts. At full progress [recipe logic](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/machine/trait/recipe/RecipeLogic.java)
simulates all outputs before finish callbacks or chance rolls. A blocked destination keeps the
paid job at full progress. Delivery retries use no additional feed or energy. Reactor repairs use
this check for every recipe. The independent chambers have their own buffered delivery path.
The [route audit](progression/routes.md) compares the live registry on both sides of a reload.

[Electrolyzers](../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe/Electrolysis.java)
run complete recipes. A [bath or cell](core/production.md#electrochemistry) instead finds two
electrodes through GT8's [inventory index](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/recipe/lookup/RecipeDB.java).
Only the deposition type enables alternative recipes at a shared input path. This preserves
both chlorine programs and both oxygen programs independently of registration order.
The catalog validates their charge, membrane and product rules at startup. During operation
the machine checks the actual feeds and free output space
before it spends either side or wears the membrane. Core adds pack workpieces, including rotor
coatings and carbon fiber treatments. Flow-cell charging retains its own energy and volume rules.

Both installations have [Retorts](../mods/gregtech-chemistry/README.md#using-a-retort),
[Compact Evaporators and Filter Presses](../mods/gregtech-chemistry/README.md#recovering-water-and-crystals)
and [Compact Gas Compressors](../mods/gregtech-chemistry/README.md#compressing-gases).
Compact compression divides each non-steam batch by four while keeping the plant's voltage and gas grade.
The equation must divide exactly for every input, output and loss.
The two adjustable machines store the operator's temperature and absolute pressure separately from
the running recipe. Editing a control wakes an idle machine and invalidates the next batch's cached
settings. GT8 owns inventories, power and the recipe lock. Named slurries use normal fluid storage
and travel through pipes between machines. Only explicit recovery routes can separate them.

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

### Building blocks

[families.tsv](../core/src/building/families.tsv) lists the forms Core supplies. Each line gives the stable
ID stem, one source block ID, forms, sprite IDs and mining tags. If the source is absent, Core skips
the entire line. Put a new base block before any finishes that use it as their source.
Only the block registry establishes availability. Leftover resources in a mod can supply a sprite.
For example, Core cuts `stellaris:mars_stone` into `gtoceum_core:mars_cobblestone` using the existing
`stellaris:block/mars_cobblestone` sprite. Include `block` and its shapes on the same line to make those
shapes from the new block.

[BuildingBlocks](../core/src/main/java/dev/gtoceum/core/common/building/BuildingBlocks.java) registers blocks and
items after the material registries. [building.gradle](../core/gradle/building.gradle) generates one-way recipes,
loot tables, tags and data maps for copper and axe stripping at build time. The crafting table makes
six-sided wood, fences, gates, doors and hanging signs. The stonecutter makes the remaining forms. A full block yields two horizontal or vertical slabs, or four
quarter slabs. Breaking a double slab returns both pieces.

[woodcuts.tsv](../core/src/building/woodcuts.tsv) adds single-input stonecutter recipes for existing wooden
building blocks, six-sided wood and fences. Each line gives the source item, output item and output count.
The recipe loads only when both items exist. The stonecutter also strips logs and six-sided wood without
producing wood dust. Keep the existing routes for making planks, hanging signs, doors and fence gates.
Hanging signs still need chains. GregTech can recover two wood dust from one oak door or fence gate.
Cutting either from one plank would double the dust yield.

A `quarter_slab` is a half-height, half-depth tread. [QuarterSlabBlock](../core/src/main/java/dev/gtoceum/core/common/building/QuarterSlabBlock.java)
inherits stair facing, top or bottom placement, waterlogging and corner joins. Corners bend with neighboring
stairs and quarter slabs. It drops one piece in every shape. Use `gtoceum_core:quarter_slabs` to target this
shape specifically. Include a quarter slab for every family with existing or new stairs.

Red nether bricks and petrified oak are legacy exceptions. Leave both families and their proposed finishes
out of the building plan and registry. The original Minecraft blocks and recipes stay available.

[BuildingFire](../core/src/main/java/dev/gtoceum/core/common/building/BuildingFire.java) uses the source
block's ignition and spread rules for placed building shapes. Water suppresses both until drained.
For furnace fuel, [WoodenSlabItem](../core/src/main/java/dev/gtoceum/core/common/building/WoodenSlabItem.java)
looks up the matching horizontal slab at use time. A wooden vertical slab burns for the same duration,
and a wooden quarter slab burns for 100 ticks if that slab is fuel. Non-flammable wood stays excluded.
Both shapes use their own tags to avoid accepting them in ordinary slab recipes. The nether brick gate
has the block tag for connections, without the fuel item tag.

[BuildingModels](../core/src/main/java/dev/gtoceum/core/client/building/BuildingModels.java) builds models
on each client resource reload. The sprite field accepts one ID, a comma-separated side/top/bottom triple, or
`material` for a GT material's layers and tints. Core uses Minecraft and mod sprites where possible.

[BuildingArt](../core/src/artwork/java/dev/gtoceum/artwork/BuildingArt.java) draws new base surfaces
from the [finish palettes](../core/src/artwork/finishes.tsv) during `generateBuildingArt`. The RGB
swatches describe the material in the first frame. Waxed copper uses the corresponding unwaxed sprite.
Stripped logs use a separate end grain. Six-sided stripped wood uses just the side grain.

[MasonrySprites](../core/src/main/java/dev/gtoceum/core/client/building/MasonrySprites.java) composes
cracked and mossy finishes, polished bricks, chiseled bricks and chiseled mud bricks when the client
reloads the block atlas. Each shape samples the same finished sprite. The client reads the source block's
actual face textures, including separate caps, and keeps their resolution, alpha and animation. It
polishes the parent first for a weathered polished brick. An explicit replacement PNG takes precedence
at either step.

For a new masonry finish, put the parent family first in `families.tsv`. Set the source to its block ID
and give the new family one sprite ID per parent face slot. Reuse the same ID for matching caps.
Use the `cracked_` or `mossy_` prefix, or `polished_` with a name ending in `brick` or `bricks`.
Leave these derived sprites out of `finishes.tsv`. The Core JAR contains only the recipes for
compositing them, so Minecraft and mod artwork stays in its original resource pack.

To override these in a resource pack, put PNGs under `assets/gtoceum_core/textures/`. Use
`block/building/<stem>.png` for a finish, `_top.png` and `_bottom.png` for distinct end faces and
`block/building/<wood>_door_top.png`, `_door_bottom.png` and `_trapdoor.png` for woodwork.
Icons use `item/<item_id>.png`. Sign boards use `entity/signs/<wood>.png` and
`entity/signs/hanging/<wood>.png`. The hanging sign editor uses `gui/hanging_signs/<wood>.png`.
Ordinary archwood signs reuse the Ars Nouveau entity sprite and icon. The wall placement of each
sign shares the same item and loot table. Include matching `.png.mcmeta` for animated replacements.

The 61 glass families use stairs, slabs, vertical slabs, quarter slabs, walls and panes. Keep the 17
Minecraft and three Botania panes. [GlassBlocks](../core/src/main/java/dev/gtoceum/core/common/building/GlassBlocks.java)
lets dry glass shapes transmit skylight, including double slabs. Tinted glass keeps its light blocking.
Cut industrial glass is decorative and stays out of the machine casing tier map. The processing plates for
glass, chromatic glass, elf glass and mana glass remain separate items. Use panes to build windows.
All panes join the `c:glass_panes` block tag. Only Core's tinted glass and two AE2 quartz glass panes
also join the item tag. This preserves the existing ingredients for GT terminals and ULV solar panels.

[ChromaticGlass](../core/src/main/java/dev/gtoceum/core/client/building/ChromaticGlass.java) animates
the active GT masks on the client. The original `gtoceum_core:chromatic_glass_block` and all six shapes
share a sprite. The material items, liquid and plasma follow the same 360-tick color cycle. Keeping the
animation in the atlases lets placed blocks change color without rebuilding chunk meshes.

Add each family name to `localization/mit/{en_us,zh_cn}/building.yaml` and run `port-lang`. Run
`verify-core building_blocks` for the Core dependencies and `verify-pack --reuse` for the staged pack.
To check block states, face assignments, inventory models, material colors and masonry pixels without opening a world, run
`runClient -Pgame_run_root=<staged pack directory> -Pverify_building=true` through the development script.
The test logs its counts and closes the client.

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
