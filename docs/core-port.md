# GTOCore port

GTOCEuM Core (`core/`, mod ID `gtoceum_core`) rebuilds GTOCore's gameplay on GregTech Modern 8 for NeoForge 26.1.2. It is a GregTech addon: it registers its content through its own `GTRegistrate` and depends on the GregTech Modern GTO Edition fork. [GregTech GTO port plan](forks/gregtech-modern-gto.md)

## References

| Source | Revision | License | Use |
| --- | --- | --- | --- |
| GTOCore-Main | `7c444ff6` (2026-12-19) | Code: PolyForm Noncommercial 1.0.0 since `be76b59c` (2026-10-20), LGPLv3 before | The behavior reference. `local/original/GTOCore-Main` |
| GTOCore | `3121e23` (2026-08-04) | LGPLv3 | Older public repository. Only for history. `local/original/GTOCore` |
| GTOLib | Private submodule of GTOCore-Main | Unavailable | GTOCore's own API layer: machine, recipe, quest, wireless, data and annotation APIs, and the material builder. 971 of GTOCore-Main's 1,817 source files import it. Its behavior is rebuilt from how GTOCore uses it, on GregTech Modern 8's APIs. |
| GregTech Odyssey pack | `345f4107` (2026-12-19) | See below | Bundles `gtocore-forge-1.20.1-26.10.5`. |

[GregTech Odyssey's license statement](https://github.com/GregTech-Odyssey/GregTech-Odyssey/blob/main/README.md#license), read on 2026-12-22:

| Part | License |
| --- | --- |
| GTOCore's code | PolyForm Noncommercial 1.0.0. Any use keeps its copyright notices and Required Notice lines. |
| GTOCore's original textures, models, texts and other assets that are not code | CC BY-NC-SA 4.0 |
| GTOCore's quest data: `com/gtocore/data/quest/`, the quest textures, `questbook.json` and the `gtocore.quest.*` texts | All Rights Reserved |
| GTOCore's monitor system | All Rights Reserved |
| GTOLib, and the pack's mod selection, configuration and scripts | All Rights Reserved |
| GTO-Translations | CC BY-NC-SA 4.0 |

Texts written inside Java files, such as the machine tooltips, fit both of the first two rows. This port follows both licenses for them.

[GTOCore-Main `7c444ff6`](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/7c444ff6/gradle.properties) declares the dependency versions below. The last column tracks the corresponding checkouts under `local/original/` for `./dev.ps1 refs`. See the [upstream record](UPSTREAM.md) for changes since the last gameplay sync.

| Reference | Version required by GTOCore-Main | Checkout revision |
| --- | --- | --- |
| GregTech Modern GTO | 26.12.7 | `c01965cf86` (26.12.7) |
| GTOUtils | 26.12.1 | `cac009b37` |
| GTORenders | 26.12.1 | `dd110d827` |
| DataSyncLib | 26.11.4 | `eefdaa036` |
| RecipeSearch | 26.8.4 | `3f0a1e778` |
| Applied Energistics 2 GTO | 15.2612.7 | `9ebc21a1e8` |
| ExtendedAE GTO | 1.2612.5 | `f8da417e4` |
| Ars Nouveau GTO | 4.12.30 | `69b14766d` |
| Botania GTO | 457.2611.6 | `ef377ebd57` (500.2611.6, [separate behavior review](forks/botania.md)) |

Converters record their actual source revision when generating files. Existing port headers retain their provenance. The 26.1.2 pack and local forks keep their own build versions.

The GTOCore-Main checkout also records GTOLib at `81f4034a` and GTOSeal at `74d7efd7`. These are submodule pins only. GTOLib remains private and GTOSeal is outside this port.

## Decisions

- **Licensing:** each file in `core/` states its license in an SPDX header. Files ported from GTOCore-Main keep PolyForm Noncommercial 1.0.0 with GTO's Required Notice, name their source file and revision, and list what was changed. GTOCEuM's own code stays MIT. GTOCore's wording follows both PolyForm Noncommercial and CC BY-NC-SA 4.0. It is kept [apart from GTOCEuM's own texts](../localization/README.md#licensing), and the machine tooltips have files of their own. GTO textures will keep CC BY-NC-SA 4.0 when they are added; none are shipped while the question to GTO is open. The core jar carries `LICENSES/` and `NOTICE-GTO.md`. The pack stays free and open source, as the noncommercial terms require.
- **Namespace:** content registers under `gtoceum_core`, not `gtocore`. GTOCEuM targets fresh worlds.
- **GTOLib:** nothing from it is available. Each GTOLib type GTOCore uses is replaced by GregTech Modern 8's equivalent where one exists, or by a small GTOCEuM type written from GTOCore's usage.
- **Quests:** GTO's quest data cannot be copied without permission, so the pack has [original chapters](quest-integration.md) written from its own recipes.
- **Monitors:** GTO's monitor system is All Rights Reserved. Displays for this pack need a design, code, texts and art of their own, or GregTech Odyssey's permission.
- **Content conversion:** by hand or with scripts where easier. Scripts written for a step live in `scripts/core-port/`.
- **GregTech behavior:** the core changes GregTech only through hooks added to the fork (step 3 of the GregTech plan), not by copying GTO's GregTech changes.

## Inventory

| Area | GTOCore-Main | Plan |
| --- | --- | --- |
| Materials and elements | About 1,420 materials in `common/data/material`, 60 elements, material flags, icon sets, material types | Step 2 |
| Tag prefixes and material items | GTO's prefixes behind its `GENERATE_*` flags (catalysts, nanites, milled, curved plates, components, ceramics, crystal seeds, coins, targets, breeder rods and others) | Step 3 |
| Items, blocks, fluids, effects, damage types | `GTOItems`, `GTOBlocks`, `GTOFluids`, `common/item`, `common/block` | Step 4 |
| Recipe types and recipes | `GTORecipeTypes`, 233 files in `data/recipe` | Step 5 |
| Machines | 428 files in `common/machine`, on GTOLib's machine API | Step 6, area by area |
| Wireless, research, electrochemistry, transactions | `common/wireless`, `api/research`, `api/electrochemistry`, `data/transaction` | With the machines that use them |
| Worldgen and dimensions | 26 worldgen and 21 dimension files, `GTOOres`, `GTOBedrockFluids` | Step 7, with the Stellaris add-on |
| AE2 integration | 84 AE2 mixins, `integration/ae` | With the AE2 GTO fork's interfaces |
| Recipe viewer, Jade, FTB Quests integration | `integration/emi` (EMI, replaced by JEI), `integration/jade`, `integration/ftbquests` | With the content they show |
| Rendering | [Native item and material effects](rendering.md), shaders, planet renderers | Core supplies the item animations and the [machine effects](rendering.md#machine-effects). |
| Quests | `data/quest`, `common/quest` | Not ported. The pack has [original chapters](quest-integration.md). |

## Port order

1. **Foundation.** Done. The core compiles against the GregTech fork from `local/maven`, registers as a GregTech addon (`CoreGTAddon`, `CoreRegistration.REGISTRATE`), and carries the licenses. In pack runs GregTech comes from the staged mods folder; standalone runs take it from `local/maven`.
2. **Materials.** Mostly done, including GTOCore's edits to GregTech's materials; see [Materials](#materials).
3. **Tag prefixes.** Mostly done; see [Tag prefixes](#tag-prefixes).
4. **Items and blocks.** Done for everything without behaviour of its own; see [Items](#items), [Blocks](#blocks) and [Fluids, effects and damage types](#fluids-effects-and-damage-types).
5. **Recipe types and recipes.** The recipe types and GTOCore's own recipe loaders are done; see [Recipe types](#recipe-types) and [Recipes](#recipes). Next are GTOCore's copies of GregTech's loaders, recipe conditions and categories, and the recipe type hooks.
6. **Machines,** by area, each with GameTests. Done so far: the structure system, GTOLib's builders and generic machine classes as stand-ins, the registration helpers for single-block machines, the steam parts, the void, infinite water and steam fluid parts, GTOLib's tier-casing multiblocks, GTOCore's large and mega turbines and large semi-fluid generator, the first small electric multiblocks, the vacuum and gravity recipe conditions with their pumps and hatches, GTOCore's third cleanroom level with its filter casing and cleaning hatches, the load regulating auto maintenance hatches, the catalyst hatches, towers with the neutron activator, its accelerators and the sensors, the radiation hatches with the biochemical reaction room and the incubators, the Isa mill with its grind ball hatch, the blaze blast furnace, the large coke oven, the large steam storage tank, the cold ice freezer, the Kerr-Newman homogenizer, the industrial flotation cell, the thermal power pump, the algae farm, the water purification plant with its eight units and their lens housing and indicator hatches, the rotor hatch, the checked temperature coil machines, the brick kiln, and the [wireless energy grid](#wireless-energy); see [Machines](#machines). Next are GTOCore's own machine and part classes, area by area.
7. **Worldgen and dimensions.**

## Materials

`scripts/core-port/port_materials.py` converts GTOCore's element, flag and material files into `core/`, and each output file lists the conversions it went through. Rerun it to pick up a newer GTOCore revision, then compare the diff. `CoreMaterialBuilder` replaces GTOLib's `GTOMaterialBuilder` and works on GregTech Modern 8's `MaterialBuilder`. GTOCore's `material(name, cn)...buildAndRegister()` chains become `material(name, cn, b -> b...)`, which GregTech runs when the material registers, as it does for its own materials. Tool types and other registry content in a chain cannot load during mod construction. `scripts/core-port/gen_material_builder.py` regenerates its delegates from GregTech's builder.

Ported:

- All 74 elements, as registrate entries.
- The material flags, plus `NO_ORE_SIFTING` from GTO's GregTech fork.
- The 25 icon sets, including [animated cosmic forms and material halos](rendering.md).
- The `LEGEND` and `COSMIC` rarities, as NeoForge enum extensions.
- The three extra fluid storage keys.
- 1,421 materials from `MagicMaterial`, `MaterialA`, `MaterialB`, `MaterialC`, `MaterialSpaceEra` and `MaterialComposite`, under `gtoceum_core`. None share a name with GregTech Modern 8's 657 materials.
- `GTMaterialExtend`: GTOCore's four new materials (Amprosium, Platinum Metal, Palladium Metal, Naquadah Oxide Mixture) and its edits to GregTech's materials. These edits are flags, properties, components, ore byproducts, plasmas, high-pressure gases and carcinogen hazards.
- `MaterialIgnored`: item forms that GTOCore leaves out, and the other mods' items that GregTech uses in their place.

### Editing GregTech's materials

The core needs no GregTech fork hook for this. GregTech Modern 8's `PostMaterialEvent` allows flag and property edits, and its tag prefixes take a new generation condition and ignored materials. The core listens at `HIGH` priority. NeoForge runs each priority for every mod before the next one, so the core's edits come after GregTech's own `HIGHEST` setup and before its alloy blast pass at `NORMAL`, which reads GTOCore's `DISABLE_ALLOY_PROPERTY` flags.

**Neutronium and Amprosium.** GTOCore's swap is kept (user decision, 2026-12-12). At mod construction, the core declares Amprosium and assigns it to `GTMaterials.Neutronium`. `GTOMaterials.Neutron` keeps GregTech's `gtceu:neutronium`. GregTech reads the field only later, when it builds materials, recipes and tools. So its Neutronium recipes, the miner's and tool helper's pickaxe, the coated rotors and the Neutronium tool tier all use Amprosium, as in GTO. Neutron gets GTOCore's blast temperature of 17,690 K, its tools and rotor, and its coin.

**Differences from GTOCore.** GregTech Modern 8 refuses to overwrite a property, so:
- blast, tool, rotor, wire and hazard properties are removed before they are set;
- ore properties are added only to materials that have none;
- fluid, dust and ingot properties are added only where they are missing, which keeps GregTech Modern 8's own fluids.

Rhodium-Plated Palladium does not get `DISABLE_ALLOY_PROPERTY`, because GTOCore also removes its blast property, which that flag requires.

**Other mods' items.** These are looked up by ID, and only when their mod is loaded:
- AE2: Fluix, Certus Quartz, ender dust;
- Stellaris: Desh's raw ore, raw ore block, ingot and block;
- Botania, Extra Botany and Masterful Botany: the metals, gems and blocks;
- Ars Nouveau: the Source Gem.

Stellaris has no Ostrum, Calorite, Etrium, steel, iron plate or iron rod items, and World of Silence has no soul crystal, soul dust or resonarium. GregTech makes those items itself.

**Removed or changed in GregTech.** Rhodium-Plated Palladium loses its blast property, and with it GregTech's electric blast furnace recipe. GTOCore's own recipe comes in step 5.

**Checks.** The pack's warnings and errors matched the run without these changes. The new tiny and small dust conditions removed no recipe that logs a warning. GameTest `gtoceum_core:gto_material_edits` checks:
- the Neutronium field and the components that use it;
- Neutron's blast temperature;
- the alloy blast ordering and Rhodium-Plated Palladium's blast removal;
- Oxygen's high-pressure gas;
- the small and tiny dust conditions;
- AE2's fluix crystal and Stellaris' Desh ingot standing in for GregTech's items.

Changes from GTOCore:

- GTOLib builder options without a GregTech counterpart are kept in `MaterialExtras`: the Chinese name, temperature, item rarity and glow. Later steps apply them.
- GTOCore's five-argument fluid pipe properties are acid proof, because GTO's GregTech fork has no acid proofing.
- Materials that use GTOLib's vajra tool types make no tools until those tools are ported.

Not ported yet:

| Part | What it does | When |
| --- | --- | --- |
| `MaterialPostInit` | Layered block icon sets, fiber extrusion temperatures and wire voltages | With the recipes that use them |
| `MaterialType` | GTOCore's material classification, from its recipe generator | Step 5 |
| Upstream art | Original GTO textures and bespoke shader models | Use [original sprites and native animations](rendering.md) in the owning mod. |

### Parts of UEV to MAX machines

GregTech Modern 8 keeps a list of the parts in its tiered machines, hatches and transformers, but fills it only up to UHV. Above that, 387 recipes fell back to wood, iron, lead and red alloy. [`CraftingComponents`](../core/src/main/java/dev/gtoceum/core/data/CraftingComponents.java) adds GTOCore's parts for UEV to MAX through GregTech's `CraftingComponentModificationEvent`, which runs on every data reload. GregTech's own parts up to UHV stay. Only the four UHV transformers change, because they now step up to UEV and take its Mithril cable.

Three of GTOCore's entries are corrected:
- the quadruple cables are listed as quadruple cables; GTOCore put them in the list of single wires;
- UXV and higher cutters use Neutron saw blades, because Amprosium has none;
- high-current transformers use the springs of their own cables; GTOCore left red alloy and tin springs.

**The first OpV cable.** UXV transformers take Crystal Matrix cable. Its plasma starts from Corporeal Matter, which the Star Ultimate Material Forge Factory makes, and a Plasma Condenser turns the plasma into metal. Both jobs run at OpV before any OpV power exists. Two UXV energy hatches on each machine raise it to OpV, by the pack's [dual chamber setting](CONFIGURATION.md). The survival audit follows this route.

GameTest `gtoceum_core:high_tier_parts` reads the finished recipes and fails if one from UEV to MAX takes a fallback part.

## Tag prefixes

`GTOTagPrefix` registers 36 of GTOCore's item forms through the core's registrate. Most of GTOCore's builder calls carry over unchanged:
- catalysts, which last 10,000 uses;
- ion exchange membranes for 20 materials, nanites and contaminable nanites, milled forms and curved plates
- the six machine component parts and connecting rods for the bio-oscillation generator;
- rough blanks (a block), bricks, flakes, artificial gems, coins, crystal seeds, superconductor bases, particle sources;
- the target bases, targets and excited targets, breeder rods and depleted breeder rods;
- MXenes (named MBorene for boron materials) and their precursors;
- fibers, fiber tows and fiber meshes, and nano forms.

Items for a GregTech material register under `gtceu`, as GregTech Modern 8 does for every prefix; for example, copper gets `gtceu:curved_copper_plate`.

GTOCore's conditions for GregTech's prefixes are ported too:
- tiny and small dust only for materials that have another property besides dust, or GTOCore's `GENERATE_TINY_DUST` or `GENERATE_SMALL_DUST` flag;
- no hot ingots for composite materials.

The bio-oscillation generator accepts four grades of connecting rods. Its hatch spends one point of durability per accepted generation cycle. Some nonplanetary stone prefixes still depend on their modded stone blocks.

The optical data stick uses GregTech's data stick texture. Core adds a radioactive halo to particle sources, excited targets and active breeder rods. Depleted rods keep their unlit icons.

## Items

`scripts/core-port/port_items.py` ports GTOCore's `GTOItems`. It covers 687 items, including the data disc, optical data stick, crafting components, circuits (with GTOCore's tiered universal, suprachronal and magneto resonatic sets, in GregTech's circuit tags), vein essences, algae, coins and the like. They register under `gtoceum_core` through `CoreItems`, which replaces GTOLib's item helpers, and appear in the core's item tab.

GTOCore's generated resources hold what GTOLib's helpers produced. The script and `gen_lang.py` take from them:
- names and summary tooltips, from the language files;
- item models, with the 26.1 client item definitions for them;
- GTOCore's own item tags (vein essences, algae, algae fibers).

The script also writes the GregTech tags that GTOCore names in code, such as circuit tiers and crafting tools. It resolves them through GregTech Modern 8's `CustomTags`, so they use GregTech Modern 8's tag paths, such as `gtceu:crafting_tools/file`.

The client adds each item's `<description id>.tooltip` text under its name, as GTOCore does, plus the tier lines of GTOCore's circuits. GTOLib's animated text colours are replaced by fixed colours, except the full-colour tier, which cycles its hue.

The [behavior review](item-coverage.md) maps custom items, covers, armor, blocks and information tools to the systems that implement them. The header of `GTOItems` only lists omissions from that converter. Some of those features live in other registries or forks. Core supplies original models and textures for the items that used custom upstream artwork.

`MaterialIgnored` now uses the Neutron Coin, Kevlar fiber and woven Kevlar items.

With the circuit tags filled, GregTech's UHV-and-above machine recipes no longer log empty ingredients: 165 warnings drop to 6. GameTest `gtoceum_core:gto_items` checks the item count, the tags, durability, the tier tooltip line, the Neutron coin and both language files.

## Blocks

`scripts/core-port/port_blocks.py` ports GTOCore's `GTOBlocks` in the same way. It covers 426 blocks, including 40 tower units for ME energy storage and the twelve grades of Star Stone.
- machine casings in all of GTOCore's forms, glass casings and active casings;
- the heating coils, which register with GregTech's coils after GregTech's eight;
- the ULV and UEV to OpV hermetic casings, which complete GregTech Modern 8's LV to UHV set;
- stone, sand, wood, leaves and reinforced obsidian;
- the law filter casing, a GregTech cleanroom filter that gives the law cleanroom, with a model made as GregTech Modern 8 makes its filters' and GregTech's pickaxe-or-wrench tag.

They register through `CoreBlocks`, which replaces GTOLib's block helpers and follows GregTech Modern 8's casing, glass, coil and hermetic helpers. They appear in the core's block tab.

`BlockMap` keeps GTOCore's tier maps for multiblock patterns, such as glass, component assembly line casings and the space elevator modules. The tiered casings add themselves as they register. GregTech's machine and hermetic casings are added in `BlockMap.init`, in place of GTOCore's GregTech mixin. The terminal's block categories come with the terminal.

The script takes blockstates, models and tags from GTOCore's generated resources:
- Mining tags: GTOCore's pickaxe-and-wrench casings use `gtceu:mineable/pickaxe_or_wrench`, as GregTech Modern 8's casings do. Forge tags become common (`c`) tags.
- The converter supplies local panel models or vanilla parents for 35 blocks with hand-made upstream models. Hermetic casings and coils use GregTech templates.
- Loot: GTOCore gives its blocks drop-self loot at runtime, so the script writes drop-self loot tables.

The 26.1 chunk render layer comes from the textures, so GTOCore's render layer settings are dropped. Glass casings are `TransparentBlock`s, as GregTech Modern 8's are.

Left out until their features: ME storage cores, and blocks with their own classes. `GTOBlocks`' header lists them.

Both port scripts record the resource files they write in `scripts/core-port/outputs/`. Each run removes only its own earlier files, because the item and block scripts share the `items/` and `models/item/` directories.

GameTest `gtoceum_core:gto_blocks` checks the block count, a coil's registration and tier, the glass, hermetic and machine casing maps, the mining tags, a casing's drop and both language files.

## Fluids, effects and damage types

`GTOFluids` declares GTOCore's 11 fluids through the core's registrate. Each has a source, a flowing fluid, a block and a bucket, with the same IDs as in GTOCore.

Gelid Cryotheum and Blazing Pyrotheum used their own deferred registers and fluid classes in GTOCore. Those classes only set properties and textures, so the two fluids are now registrate fluids with GTOCore's properties. Their blocks keep their effects on mobs: Gelid Cryotheum slows and freezes, and Blazing Pyrotheum slows and burns with the `blazing_plasma` damage type. Blazing Pyrotheum's client particles (`SolarSurfaceFX`) come with GTOCore's renderers.

The buckets are in the core's item tab until the core has a fluid tab.

`GTOEffects` registers the two Machine God effects. `GTODamageTypes` gives GTOCore's damage sources and their death messages. The machine heat wave source takes the machine's name and temperature in place of GTOLib's `IHeatContainer`.

`scripts/core-port/port_fluids.py` writes the data from GTOCore's generated resources:
- the fluid blocks' blockstates and models. The two hand-made ones get the particle-only model that registrate makes for a fluid block;
- the buckets' 26.1 item definitions, as NeoForge `fluid_container` models, keeping GTOCore's upside-down gas bucket for Vapor of Levity;
- the `c:experience` tag for XP juice, in place of `forge:experience`;
- the five damage types.

GameTest `gtoceum_core:gto_fluids` checks:
- the experience tag, the fluid name key and the buckets;
- that the effects and damage types are registered;
- the language files;
- that iron golems in Gelid Cryotheum and Blazing Pyrotheum take the right damage. The test records every damage type each golem takes, because a golem in Blazing Pyrotheum also burns. It runs in `fluid_pool`, a structure with a stone floor that holds both fluids and golems.

## Recipe types

`scripts/core-port/port_recipe_types.py` writes `GTORecipeTypes` from GTOCore's. It registers GTOCore's 149 own recipe types through the core's registrate with GregTech Modern 8's recipe type builder, under `gtoceum_core` and in their GTOCore groups (`magic` is GTOCore's own group). Each type keeps what the builder supports: IO sizes, EU direction, sound, simple builder defaults, recipe viewer visibility and research slots.

The UI parts use GregTech Modern 8's UI layout builder:
- progress bars become GregTech Modern 8's textures. The bath and mixer bars are circular, as GregTech's own are. Bars without a GregTech Modern 8 texture (arc furnace, unpacker, replicator, recycler and GTOCore's two space module bars) are arrows for now;
- slot overlays name their slots. GTOCore's "last slot" overlays become ranges over the type's slots.

The builder takes ModularUI drawables, so core compiles against ModularUI too (`modularui_version` in `core/gradle.properties`). GregTech's published metadata lists ModularUI for runtime only.

Left out until their features, as listed in the file header:
- GTOLib's recipe type options: data info, data requirements and properties shown in the recipe viewer, custom UI builders and slot layouts, ingredient and item converters, the search switch, placeholder energy, the small recipe map, `onRecipeBuild` hooks and GTOCore's own sounds;
- the half reaction UI of the electroplating and fuel cell types;
- the recycler's custom recipe logic;
- GTOCore's edits to GregTech's own recipe types: the assembler's research slot, the canner, chemical bath and fusion IO sizes, the packer's defaults, the fuel properties of the combustion generator and gas turbine, and the gas collector's intake hatch hook.

The names, which also name each type's default recipe category, come from GTOCore's generated language files. GameTest `gtoceum_core:gto_recipe_types` checks the type count, the arc generator's ID, IO sizes, group and recipe category, and the magic group.

## Recipes

The recipe and machine converters compile intermediate Java sources in `core/build/port-recipes/src`. They request English compiler diagnostics so the conversion rules also work on localized JDKs. They write the converted loaders and machine definitions to the main source tree after the last compile round succeeds.

The [AE2 progression](core-ae.md) has a separate loader. Regenerate its normal-preset recipes from the project root with `python -I scripts/core-port/port_ae.py local/original/GTOCore-Main core`. The script reuses the general converter and writes only `GeneratedAERecipes.java`. Handwritten machine recipes and the list of upstream shortcuts live in `AEProgression.java`.

`scripts/core-port/port_recipes.py` ports GTOCore's own recipe loaders (`data/recipe/`) into `dev.gtoceum.core.data.recipe`. `CoreRecipeLoader` runs them in GTOCore's order from `CoreGTAddon.addRecipes`, after GregTech's loaders and before recycling. The script:
- points imports to the classes on core's compile classpath, which `scripts/core-port/classpath.init.gradle` prints. GTOLib's helpers become the core's stand-ins: `RLUtils`, `RegistriesUtils` and `TagUtils` in `dev.gtoceum.core.utils`, and `GTORules` in `dev.gtoceum.core.config`. `GTORules` holds only the rules the recipes read, fixed at GTOCore's default normal preset. It also writes `GTORecipeDataKeys`;
- adapts GTOLib's builder calls to GregTech Modern 8's: recipe IDs, `save()`, crafting helper outputs, fluid amounts, item stacks, cleanrooms, item IDs given as strings, blocks as items, the core's fluids as source fluids, and crafting components, which hold item stacks in GregTech Modern 8;
- compiles the result with javac and removes what still fails, round by round. When the failing statement uses a recipe builder, the whole builder chain goes. [`core-port-recipes.md`](core-port-recipes.md) lists what is left out, by what it is missing. Rerunning the script after porting more brings those recipes back.

The normal preset emits 12,015 recipe IDs in the stable staged pack including the separate AE2 loader. The 2.1 profile adds Mars satellite, world data and cosmic surveys for three additional IDs. This counts IDs before Minecraft checks ingredient tags and GregTech resolves lookup conflicts. The [recipe report](core-port-recipes.md) counts omitted source statements. One statement can register multiple tiered recipes.

**IDs.** Recipes are `gtoceum_core:<type>/<name>`. GTOCore's recipes shared GregTech's namespace, so a recipe with the same type and name as a GregTech recipe replaced it. Examples include plasma generator fuels and the primitive blast furnace's steel. The core removes `gtceu:<type>/<name>` for each matching recipe it adds under its own namespace (`CoreRecipes.removeReplaced`, from `CoreGTAddon.removeRecipes`).

**Differences from GTOCore.**
- Chances keep their base chance. The expert one-step fluid recipes retain their combined base probabilities. GregTech Modern 8 has no per-tier chance boost. The normal preset does not load these expert recipes.
- A recipe's catalyst (GTOLib's `catalyst(material)`) is an input of one catalyst item. A bus uses it up whole; the catalyst hatch (`CatalystHatchPartMachine`) holds only catalysts and takes one durability point per run, whatever the parallel, as GTOCore's did. Any recipe input a catalyst in the hatch meets is treated so, where GTOLib marked a recipe's catalysts. The ME catalyst pattern buffer supplies shared non-consumable inputs.
- GregTech's lens tag by colour (`CustomTags.lens(DyeColor)`) is GregTech Modern 8's field for that colour's tag.
- GTOLib's `chancedInput(prefix, material, chance)` sets the builder's chance around a plain input, as GregTech Modern 8's own `chancedInput` does.
- GregTech's `OilHeavy` and `OilLight` are GregTech Modern 8's `HeavyOil` and `LightOil`. A fluid entry's source is cast to `Fluid` in `new FluidStack(...)`, which GregTech Modern 8's overloads otherwise find ambiguous.
- The World Data Scanner can record each vanilla dimension locally. Large gas collectors require the exact dimension record, including stack components. Damascus steel uses the Ancient World. Planetary gas recipes use Stellaris and Far Orbits keys. Gas collectors and air scrubbers also run in the Flat and Void building worlds that a Void Transporter opens. The remote scans of the Nether and the End from those worlds stay out. The Otherside is unavailable.
- The core's fluids get `c:<name>` fluid tags, because GregTech Modern 8 matches a recipe's fluid stack by that tag.
- `RecipeTypeModify` configures slot limits and the crystal scanner during common setup. The wiremill keeps its second input for the Modern circuit selector. The Mega Wiremill test checks that a selector from one programmable group cannot control the other. Disassembly uses [finalized recipes](recipe-parity.md#generated-recipes) after tags bind. The normal preset keeps Modern’s cutter and circuit-assembler behavior. Magic machine variants remain deferred.

**Known issues in the pack run.**
- The converter gives the Overworld scrubber circuit 7. In the extractor, circuit 1 selects liquid sunshine from glowstone or a sapling from rubber leaves. Circuit 2 extracts raw rubber from 16 leaves. Use circuit 1 for light concrete cobblestone and the H8N4C2O4 rocket fuel mixture.
- Verification flags rejected GregTech lookup entries and over-capacity core recipe declarations. The brick furnace includes its selector slot, and the centrifuge allows a seventh output for depleted breeder rods.
- The algae access hatch and pigment mixer have no registered outputs. The converter lists their recipes as omissions. The port uses GregTech steel blocks and falls back to farmland without rich soil. The rarity forge requires both optional magic blocks and cannot form in survival without them.
- `TagUtils` maps the tags whose names changed: Forge's `cobblestone` and `stone` are the common `cobblestones` and `stones`, and GregTech Modern 8 names Plutonium `plutonium_239`.

[GregTech recipe parity](recipe-parity.md) describes shared loader coverage, deliberate overrides, crafting collisions, research and material checks.

**Other content:**
- other mods’ recipes (`mod/`, `builder/`); `magic/` is ported through `scripts/core-port/port_magic.py` and the remaining [AE2 variants](core-ae.md#survival-recipes)
- custom recipe categories and remaining research rewards tied to missing equipment.

GameTest `gtoceum_core:gto_recipes` checks the number of ported recipes, a few recipes the adaptations above recover, and that GregTech's `plasma_generator/tin` is replaced.

## Machines

`scripts/core-port/port_machines.py` ports GTOCore's machine definitions (`common/data/GTOMachines.java` and `common/data/machines/`) into `dev.gtoceum.core.common.data`. `GtoceumCore` runs `GTOMachines.init()` after the recipe types, with the core's machine creative tab selected. The script reuses `port_recipes.py`'s import mapping and compile loop. At each compile error it leaves out the innermost builder call that only adds to a machine, such as a tooltip, a renderer, a part option or a structure module. Otherwise it leaves out the whole definition. [`core-port-machines.md`](core-port-machines.md) lists what is left out, by what it is missing. Rerunning the script after porting more brings those machines back.

The mana machines that depend on Botania are written by hand in `MagicMultiblocks` and `MagicPorts`, with the Large Crusher that the leyline crystals need; see [the magic routes](magic-progression.md#larger-mana-machines). Remaining work includes additional AE2 machines beyond the [core integration](core-ae.md), GTOCore's copies and changes of GregTech's machines (`GCYMMachines`, `GTMachineModify`), and the remaining space station protocols and modules (`StationModules`, `Towers`, `GTOMachineProtocols`).

**Stand-ins.** GTOLib is closed, and GTOCore's GregTech fork's structure API is not in GregTech Modern 8, so the core has stand-ins named as GTOCore uses them, written from that usage:
- `api.pattern`: `Structure`, `Piece`, `Symbols`, `Slot`, `PortKey`, `ParamKey` and `MultiBlockFileReader` build GregTech Modern 8 patterns from GTOCore's structures. A piece's aisles become the pattern's slices. `MultiBlockFileReader` reads GTOCore's 234 `.mbs` structure files, which the core ships in `gtoceum_core/pattern/`. `GTOPredicates` and `StructureModuleKeys` are ported;
- `api.registry`: `MultiblockBuilder` and `GTOMachineBuilder` map GTOLib's multiblock and single-block builders onto GregTech Modern 8's: rotation, appearance block, structure, renderers to models, tooltips, recipe types and overclocking. `MachineRegisterUtils` has GTOCore's registration helpers over the core's registrate: `machine`, `multiblock`, the tiered machines and multiblocks, the steam machines, and GregTech's simple machines, simple generators and laser hatches with GTOCore's overlays and amperages. `GTORegistration` stands in for GTOLib's registrate (only its `GTO` instance, over the core's registrate) and `BlockRegisterUtils` for its language helper, which does nothing because `gen_lang.py` names the machines. `api.GTOValues` holds GTOLib's tier names, read back from GTOCore's language files;
- `api.registry.model`: GTOCore's GregTech fork drew machines with renderers. Its overlay, maintenance, steam, generator and plain renderers become GregTech Modern 8's model generators. Where a model is missing, because GregTech Modern 8 renamed it or because it is one of GTOCore's own models, which wait for GTO's answer like the textures, the machine falls back to GregTech's plain hull or steam hatch. Machines without a renderer look like GregTech's hull;
- `api.machine.multiblock`: `ElectricMultiblockMachine`, `CrossRecipeMultiblockMachine`, `CoilMultiblockMachine`, `CoilCrossRecipeMultiblockMachine`, `CustomParallelMultiblockMachine`, `CoilCustomParallelMultiblockMachine` and `GCYMMultiblockMachine` sit over GregTech Modern 8's workable and coil multiblocks, each with GTOLib's parallel limit: the Parallel Hatch's, the coil's (doubling for every 900 K, as GTOCore's tooltip says), or the machine's own. `IParallelMachine.PARALLEL` applies the limit. A coil machine's `getTemperature()` is its coils' temperature. GTOLib's checked temperature machines (`createCheckedTemperatureParallel`) refuse recipes whose `ebf_temp` is above it; with the flag GTOCore sets on the machines whose tooltip says so, each voltage tier above MV adds 100 K, as in GregTech's blast furnace. They take no other blast furnace bonus. GTOLib's infinite coil parallel machine (the desulfurizer) runs unlimited recipe threads in GTOCore; here the hatch bounds concurrent jobs. `NoEnergyMultiblockMachine` is GregTech Modern 8's workable multiblock. GregTech Odyssey's fork's `RecipeModifier.accurateParallel(n)` becomes `IParallelMachine.accurateParallel(n)`, which runs up to n parallels without overclocking. GTOLib's parallelizable overclocks also take a Parallel Hatch's parallel. The large cracker and large pyrolyse oven combine Parallel Hatch limits with non-perfect overclocking. The cracker saves 10% EU/t per coil tier up to 80%. The oven uses Modern's coil speed bonus.
- the tier-casing multiblocks (`TierCasingMultiblockMachine`, `TierCasingCrossRecipeMultiblockMachine`, `TierCasingParallelMultiblockMachine`, `CoilTieredCasingMultiblockMachine` and `ITierCasingMachine`): `TierCasings` reads the tier of each tier key's blocks (glass, hermetic casings, component assembly casings and so on, paired as GTOCore's `tierBlock` predicates pair them) when the structure forms. A recipe whose data asks for a higher tier fails with GTOCore's "requires block tier" reason. The glass-tiered machines run 4^(glass tier) in parallel, the formula in GTOCore's language files.

`GTOPartAbility` extends `PartAbility` as GTOCore's did, so the static imports of GTOCore's definitions also reach GregTech's abilities. The steam multiblocks (`common.machine.multiblock.steam`) are ported over GregTech Modern 8's steam multiblock, with GTOCore's parallels and duration multipliers at the normal preset (8 and 1.5, large 32 and 1.2) in `GTORules`. Their parts (`common.machine.multiblock.part`) are ported too:
- the Steam Vent Hatch vents from its front after each recipe through GregTech Modern 8's exhaust vent trait, and holds the next recipe while the vent is blocked. Carpet does not block it;
- the large steam input hatches each take one steam fluid and hold GTOCore's capacities;
- the void output buses and hatches delete the outputs they take. Outputs go to the parts with the highest output priority first, set in the part's screen; with GregTech's ordering, a void part below the other output parts takes only what they cannot hold. The filtered ones void only what their filter matches;
- the infinite water hatch holds endless water for recipes, and pipes cannot drain it;
- the steam fluid input and output hatches hold 16 buckets and swap with a screwdriver.

GTOCore's generators (`common.machine.multiblock.generator`) are ported over GregTech Modern 8's:
- `TurbineMachine` serves GTOCore's large turbines (Rocket Large Turbine, Supercritical Steam Turbine) and, as `MegaTurbine`, the four mega turbines. It is GregTech's large turbine with GTOCore's output: 2 times the tier's voltage, 2.5 for the rocket turbines, and 4 times that for mega turbines. A mega turbine's rotor holders must all hold rotors of one material, its speed is their average, and its heating coils spin the rotors up faster. High speed mode, a toggle among the machine's buttons, triples the output, wears the rotors 10 times as fast and brings maintenance problems 8 times as soon (GTOCore's normal preset, in `GTORules`). GregTech's own large turbines keep GregTech's class;
- `CombustionEngineMachine` serves the Large Semi-Fluid Generator. It is GregTech's large combustion engine, with GTOCore's output of 2 times the tier's voltage (4 when boosted) and GTOCore's air intakes: while nothing stands in front of them, they take in 8 buckets a second of the air the gas collector makes in the dimension (`AirIntake`), into a 128 bucket tank its recipes draw from. GregTech's own combustion engines keep GregTech's class, so the air that GTOCore's combustion fuel recipes ask for has to be piped into them;
- `GTOPredicates.RotorBlock` and `RotorBlockFacingOutwards` accept a rotor holder of the turbine's tier with air in front of it.

GTOCore's small electric multiblocks (`common.machine.multiblock.electric`) are ported over the core's stand-ins:
- `PrecisionAssemblerMachine`: its glass tier sets its parallel limit (4 to the power of the tier) and its machine casings cap its voltage tier;
- `ComponentAssemblerMachine`: its component assembly casings set the highest casing tier its recipes may ask for, capped at IV (the assembly module raises the cap to UV);
- `NanoPhagocytosisPlantMachine` and `MoltenCoreMachine` run their base recipe type (macerator, fluid heater); their grinding module and distillery chamber unlock the others. GregTech Modern 8 lets the player pick any of a machine's recipe types, so a locked type's recipes fail with the module they need;
- `BedrockDrillingRigMachine` needs bedrock nine blocks below its controller and breaks it with a chance of 1 in 10 per finished recipe.

`StructureModules` answers whether a machine has a structure module. None is ported yet, so the machines behave as GTOCore's do without their modules.

GTOCore's vacuum and gravity recipe conditions are registered with GregTech Modern 8 (`GTORecipeConditions`, `common.recipe.condition`):
- `RestrictedMachineCondition` requires a multiblock for tempered glass and an exact controller for cosmic singularity or trinium compound.
- `VacuumCondition` needs a vacuum of at least a tier, from a vacuum part of the multiblock or from a vacuum machine beside the machine (`IVacuumMachine`, standing in for GTOLib's). The vacuum pumps give it: the electric ones (LV to HV) pump down while they work, up to their tier plus one, and lose it when idle; the steam ones give tier 1 after a minute of running (30 seconds at high pressure) and a high pressure one tier 2 after a minute. A steam pump's running time adds up over pauses, to two minutes at most, and it loses the vacuum twice as fast as it makes it. The Vacuum Maintenance Hatch gives its multiblock tier 4;
- `GravityCondition` needs zero or strong gravity from the multiblock's Gravity Maintenance Hatch, which a toggle among its buttons sets to 0 or 100;
- sneak-using a raw vacuum tube on a machine that gives a vacuum seals it into a vacuum tube (`RawVacuumTubeHandler`).

GTOCore's recipes ask for cleanroom levels 1 to 3. Levels 1 and 2 are GregTech's cleanroom and sterile cleanroom; level 3, the law (absolute clean) cleanroom, is `GTOCleanroomTypes.LAW_CLEANROOM`, a GregTech cleanroom type above them. GregTech Modern 8 counts a cleanroom as every lower level, as GTOCore did. GregTech's Cleanroom built with law filter casings gives it, and so do the law cleaning maintenance hatch and, for the sterile level, the sterile one (`CMHatchPartMachine`, over GregTech's cleaning maintenance hatch).

GTOCore's load regulating auto maintenance hatches (`ACMHatchPartMachine`, over GregTech Modern 8's configurable maintenance hatch) are fully automatic and set a recipe duration multiplier between the difficulty rules' limits, 0.8 to 1.2 at the normal preset. Sneak-placing one starts it at the minimum (`ConfigurableMaintenanceHandler`). The cleaning ones give their cleanroom level, the vacuum one vacuum tier 4, and the gravity one a gravity from 0 to 100.

GTOCore's neutron activator (`NeutronActivatorMachine`) is the first tower: a layer repeated on top of the base, then a top (`Towers`, a GregTech Modern 8 repeatable slice). Its neutron accelerators (`NeutronAcceleratorPartMachine`, energy hatches) turn up to 0.8 times their voltage in EU a tick into 10 to 20 eV each. A recipe starts only strictly inside its kinetic energy range and spends its per-tick energy, times the parallel to the 1.2 and the layer efficiency (0.95 for each layer past 4, which also shortens the recipe); it waits while there is too little. Without a working accelerator the energy decays by 72 keV a second; graphite or beryllium dust in an input bus absorbs 10 MeV each; above 1,200 MeV the machine explodes. The sensors (`SensorPartMachine`) put out a redstone signal at their front that follows a reading through a set range, optionally inverted; the neutron sensor reads the kinetic energy in MeV.

GTOCore's radiation hatch (`RadiationHatchPartMachine`) takes a radioactive rod from the radiation hatch recipes and gives its dose for the recipe's duration, less the inhibition set (0 to 40 Sv, which also lengthens it) and more with more rods left; without a rod the dose falls off, and a redstone pulse clears it. The creative radiation hatch gives any dose. The biochemical reaction room and the incubators (`RadioactivityTrait`) run a recipe that names a dose only while their hatches give it within 5 Sv. The incubators' glass caps their voltage tier, and their cleanroom filters set the filter tier their recipes ask for: 1 for the standard filter, 2 for the sterile one, 3 for the law one, the lowest one counting.

The Isa mill (`IsaMillMachine`) runs a recipe only with the grind ball it names in its grind ball hatch (`BallHatchPartMachine`), soapstone or aluminium, and each run wears the ball by one point plus the parallel, divided by one more than its Unbreaking level; the hatch hurts a player who opens it while the mill runs. The blaze blast furnace (`BlazeBlastFurnaceMachine`) runs 64 parallels at half the duration with GregTech's blast furnace overclock, and burns 10 mB of blaze a second, doubled for each voltage tier past MV, to start and keep running. The cold ice freezer (`ColdIceFreezerMachine`) does the same with ice for vacuum freezing, at GregTech's usual overclock; both wait through the shared `FluidUpkeepRecipeLogic` while the fluid runs short. The large coke oven runs 8 parallels, and the large steam storage tank holds only steam. The Kerr-Newman homogenizer runs its Parallel Hatch's parallels, and the industrial flotation cell (`IndustrialFlotationCellMachine`) runs them with perfect overclocking.

Machines that make their own recipe each run, as GTOLib's custom recipe logic holders did, use `CustomRecipeLogic`: the machine builds the recipe, and the logic runs it if the hatches can take it and asks again after every run. The thermal power pump (`ThermalPowerPumpMachine`) turns steam into as much water each second, up to 256 times its biome's pump modifier, half again while it rains, and does not work in the Nether. The algae farm (`AlgaeFarmMachine`) grows 1 to 9 algae every 10 seconds from 5,000 to 9,900 mB of water, ten times as many with 10,000 mB of fermented biomass; an alga in its bus picks the kind and multiplies the harvest by one for every four held.

The water purification plant (`WaterPurificationPlantMachine`) runs 2-minute cycles that power the purification units within 32 blocks whose owner is the plant's or in its team. Each cycle every idle unit, the most demanding first, prepares a recipe from its hatches with as much water as the plant's remaining voltage pays for (a unit's multiple in EU/t for each 2 mB), and the plant draws their energy together and finishes them with its cycle. It needs 1,000 EU stored to start. Units 1 to 4 are ported: the clarifier (water to grade 1 at 70%, more for spending higher grades; its filter clogs and is washed with air and water into scrap), ozonation (grade 2; the ozone held sets the chance, and above 1,024,000 mB it explodes), flocculation (grade 3; the polyaluminium chloride taken over the cycle sets the chance) and pH neutralization (grade 4; sodium hydroxide and hydrochloric acid must bring a random pH to 7 ± 0.05), extreme temperature fluctuation (grade 5; liquid helium and helium plasma must swing the water above 10,000 K and back below 10 K, each swing adding 33%), high energy laser (grade 6; the lens indicator hatch signals when the laser wants the next glass lens colour in the lens housing), residual decontaminant degasser (grade 7; the degassing control hatch's signal names the one fluid to feed) and absolute baryonic perfection (grade 8; the controller's signal names a pair of quark releasing catalysts to feed one after the other). GTOLib's item part (`ItemPartMachine`), a filtered slot its multiblock reads, has a core stand-in; it serves the lens housing and the rotor hatch, which refills an idle mega turbine's empty rotor holders every second.

**Differences from GTOCore.**
- Cross-recipe electric and coil machines accept Thread Hatches. Each job selects a compatible input group, mode and recipe. The giant workstation uses its own scheduler for paired half-reactions.
- Machines show GTOCore's statistics, tips and stories in a layout of the core's own (`api.tooltip`). Hold Shift for the details. [Machine tooltips](#machine-tooltips) describes how they are made. [Machine effects](rendering.md#machine-effects) use simpler shapes than GTOCore's. Controllers use GregTech's default modifiers unless a ported rule overrides them.
- The optional structure parts are in, including the ME Energy Substation's [access hatch](core-ae.md#me-hatches-and-buffers). The Algae Farm also takes up to two of GregTech's ME fluid input hatches.
- A named optional piece joins matching opposite ports. The base pattern remains valid when the extension is absent. Re-form the controller after installing an extension. An unformed structure is checked again after a change to any block of any of its shapes. The preview shows the base shape.
- The neutron activator shows status lines in place of GTOCore's flow page, and uses a moderator dust only while there is kinetic energy to absorb, where GTOCore used one on every change to its input buses. The accelerators take no wireless energy covers. The sensors' screen has GTOCore's controls; the machines that hold heat, pH or tissue sensors update them.
- The radiation hatch's slot is not an input of its multiblock's recipes, and its screen is a ModularUI one with GTOCore's slot, field and lines. The radiation dose and filter tier show as status lines.
- The large steam storage tank holds Integer.MAX_VALUE mB, GregTech Modern 8's most, where the capacity rule's normal preset is 8,640,000,000 mB. The large coke oven's output tank keeps the coke oven's 32,000 mB, where GTOCore's held 512,000 mB.
- Electric and coil controllers using `RecoverableRecipeLogic` retain paid work during structural repairs. The same controller resumes at the saved progress with the original output roll. An explicit stop or controller removal cancels work. Custom recipe logic can have different behavior.
- The cold ice freezer checks the atomization module before condensation. GTOLib's upgrade and power amplifier modifiers are left out. The Kerr-Newman homogenizer shows its [black hole](rendering.md#machine-effects). The vacuum interface stays out: GTOLib's `UTILITY` part ability is closed and no GTOCore structure names it.
- A formed flotation extension enables eight threads. Use a screwdriver on the controller to toggle duplicate recipes.
- A purification unit takes as much water as the plant's energy pays for, up to the parallel limit set in its window (1 parallel is 1,000 mB a cycle; it starts at the most). While it runs, its window and the portable scanner show the chance of success and what it measures or wants: pH, temperature, lens, fluid or catalysts. The clarifier always shows how clogged its filter is. The plant lists its linked units, and a button shows the 32-block link range as a sphere. The cooling sound is left out. A unit's recipe uses all its hatches, where GTOLib's took one group of hatches at a time. The clarifier checks for both its wash fluids before it takes either.
- Tier blocks such as glass accept any tier. GregTech Modern 8's predicates hold no match data, so mixed tiers are not reported; a tier-casing machine counts the lowest tier it has.
- The filtered void parts take a GregTech filter item: any filter for the Filter Void Output Bus and Hatch, a tag filter for the tag-filtered ones. GTOCore had its own 81-slot list with a reverse toggle and white and black tag fields.
- The steam fluid hatches use GregTech's normal screen style, not GTOCore's steam one.
- A steam multiblock with a large steam input hatch runs on that hatch's steam at its rate, and takes recipes of up to 4, 16 or 64 times its normal EU/t. The large ones can also overclock up to 2, 4 or 6 times, set in their window. Each overclock halves the time and takes four times the steam. GregTech's own steam hatches allow none.
- GregTech's simple machines and generators that GTOCore registers use GregTech Modern 8's overclock and generator logic. GTOCore's generator efficiency and its upgradeable overclock come with GTOCore's recipe modifiers.
- EU now follows ME networks across dimensions. See [Wireless energy](#wireless-energy) for the supported parts and limits.
- A limit set on an `.or(...)` of predicates applies to each predicate, as in the GregTech GTOCore was written for: the converter marks such unions `recursive()`, because GregTech Modern 8 limits the union as a whole.
- GregTech Modern 8's predicates set no facing, so structure previews do not turn rotor holders outward.
- [Space conditions](#space-progression) can also satisfy vacuum and gravity requirements. The gravity hatch still selects between two recipe settings and the vacuum pump screen omits its tier.
- The cleaning maintenance hatches leave out GTOCore's tooltip that lists the cleanroom levels they give.
- The load regulating hatches apply their multiplier after the recipe modifiers, as GregTech Modern 8's configurable hatch does, where GTOCore applied it before overclocking. The environment control (modular) hatch has a slot for each module and shows the temperature, gravity, vacuum and cleanroom. A setting needs its module. Without a heater, the hatch takes in heat through its front face from the [heat network](machine-coverage.md) and loses it slowly. It never gives heat back, unlike GTOCore's.
- GTOCore's editable screen for simple tiered machines, and its steam machines' screen, are GregTech Modern 8's simple machine screen.
- `noneRotation()` also turns extended facing off: GregTech Modern 8's multiblocks allow it by default, and the structure check then reads an upwards facing that a block without rotation does not have.
- The turbines leave out the expert preset's multiplier regulator and GTOCore's extra readouts. Every large turbine, GregTech's own included, repairs rotors that have a magical coating and Mending with experience fluid from its input hatches: each second, up to 10 durability per level at 100 mB a point. With its auxiliary array, a large turbine makes twice the power and a mega turbine three times, with as much more rotor wear, and the fuel lasts 1.2 or 1.3 times as long. The array covers one side of a large turbine, so the rotor holder goes on the other. With its auxiliary combustion chamber, the Large Semi-Fluid Generator makes four times the power and takes in three times the air. GregTech's own large turbines and combustion engines keep GregTech's structures and have no extensions.

**Models.** GregTech Modern 8 makes machine blockstates and models with its own builders in data runs. Run `./gradlew runData` in `core/`, then `python scripts/core-port/copy_machine_models.py core`. That copies the machines' files into `src/main/resources` and removes the data run's output, which would otherwise be packed next to the script-written files. Two datagen-only mixins let the data run work for the core: `ModelProviderMixin` stops Registrate's model provider from requiring a definition for every core block, as GregTech does for its own, and `ExistingFileHelperMixin` lets models reference core sprites before the artwork task generates them. Multiblocks that GTOCore drew with a renderer of their own look like their casing. The script copies the files of every machine the data run made a model for, and `gen_lang.py` names those machines.

The current inventory counts 1,039 machines. The [machine report](core-port-machines.md) lists 39 omitted definitions. A single definition can produce many machines. For example, 26 wireless hatch arrays register 286 hatches.

GameTests:
- `gtoceum_core:gto_machines` checks that the ported multiblocks register and that every structure builds;
- `gtoceum_core:gto_multiblock_forms` builds the Evaporation Plant from its pattern's preview, forms it, and checks its parallel limit;
- `gtoceum_core:gto_pattern_helpers` checks that reusing a builder preserves earlier pieces and that remapped extensions compile.
- `gtoceum_core:gto_optional_structure` checks both upstream and ported module keys before and after removing the distillery chamber.
- `gtoceum_core:gto_steam_piston_hammer` verifies that the steam-powered hammer consumes three iron ingots and delivers two iron plates.
- `gtoceum_core:gto_steam_multiblock_forms` forms the Steam Compressor with the Steam Vent Hatch its structure requires;
- `gtoceum_core:gto_single_block_machines` checks the single-block machines: the count, the Arc Generator's recipe type, an IV 16,384 A laser target hatch, and that the Large Steam Input Hatch takes steam but not water;
- `gtoceum_core:gto_multiblock_parts` checks that the Void Output Bus takes every output and passes on its priority, that the tag-filtered bus takes only a tag filter, that the Infinite Water Hatch never runs dry, and that a Steam Fluid Input Hatch swaps into the output hatch with its fluid;
- `gtoceum_core:gto_tier_casing_forms` forms the Physical Vapor Deposition, checks that it read its glass tier, and checks the glass parallel formula;
- `gtoceum_core:extended_turbine`, `extended_engine` and `steam_overclocks` compare the Rocket Large Turbine and Large Semi-Fluid Generator with and without their extensions, and run the Large Steam Macerator with each large steam hatch;
- `gtoceum_core:gto_turbines` forms the Rocket Large Turbine, checks its output with a titanium rotor and in high speed mode, and checks that the Steam Mega Turbine is a mega turbine;
- `gtoceum_core:gto_combustion_engine_intake` forms the Large Semi-Fluid Generator and waits for its intakes to take in the overworld's air;
- `gtoceum_core:gto_precision_assembler` forms the Precision Assembler and checks its glass parallel and its casing-capped voltage tier;
- `gtoceum_core:gto_component_assembler` forms the Component Assembler and checks its IV casing tier cap;
- `gtoceum_core:gto_module_locks` checks the Molten Core's and the Nano Phagocytosis Plant's locked recipe types and the Bedrock Drilling Rig's bedrock check;
- `gtoceum_core:gto_vacuum_and_gravity` checks that a vacuum and a gravity recipe load with their conditions, that a vacuum hatch beside an autoclave meets vacuum tier 4 but not 5, the gravity hatch's toggle, and an idle vacuum pump;
- `gtoceum_core:gto_law_cleanroom` checks that a recipe loads with the law cleanroom, that the law cleaning hatch gives it and the levels below, and that the law filter casing is a GregTech cleanroom filter;
- `gtoceum_core:gto_configurable_maintenance` checks the load regulating hatches: the multiplier's limits and its effect on a recipe, and the cleaning, vacuum and gravity ones' conditions;
- `gtoceum_core:gto_catalysts` checks that every catalyst the recipes ask for exists, that a recipe takes its catalyst, and that the catalyst hatch holds only catalysts and spends one durability point per run;
- `gtoceum_core:gto_circuits_and_chances` checks the tiered circuit sets and their tags, the universal circuits' packing, and a chanced prefix input's chance;
- `gtoceum_core:gto_neutron_activator` forms the neutron activator with its four-layer tower, checks its kinetic energy range, per-tick drain and moderator dust, an accelerator's energy, and a sensor's signal;
- `gtoceum_core:gto_radiation` forms the incubator and reads its filter tier, fits a creative radiation hatch and checks the 5 Sv window, and has a radiation hatch take a uranium rod and give its dose;
- `gtoceum_core:gto_isa_mill` forms the Isa mill and checks its grind ball rule and wear;
- `gtoceum_core:gto_blaze_blast_furnace` forms the blaze blast furnace and checks its parallel, that it waits for blaze, and how much it burns;
- `gtoceum_core:gto_large_coke_oven_and_steam_tank` forms the large coke oven and checks its parallel, and that the large steam storage tank takes steam but not water;
- `gtoceum_core:gto_cold_ice_freezer` forms the cold ice freezer and checks its parallel, its module lock, that it waits for ice, and how much it burns;
- `gtoceum_core:gto_thermal_power_pump` forms the thermal power pump and checks that it turns its steam into as much water;
- `gtoceum_core:gto_algae_farm` forms the algae farm, checks a harvest without an alga, and with AE2 swaps a wall for an ME fluid input hatch;
- `gtoceum_core:gto_water_purification` forms the water purification plant and a flocculation unit 16 blocks away, and checks the link, the recipe that energy and the parallel limit allow, the scanner lines, the windows, and the flocculation and ozonation chances;
- `gtoceum_core:gto_water_purification_upper` forms the extreme temperature fluctuation unit and checks a second of liquid helium cooling, the laser's first lens and the degasser's requested fluids;
- `gtoceum_core:gto_coil_temperature` forms the vacuum drying furnace and checks its temperature, coil parallel, temperature check and voltage bonus;
- `gtoceum_core:gto_brick_kiln` crafts the primitive blast furnace hatch from two chests and a primitive brick casing, uses it in the kiln recipe and forms the unpowered kiln. `gto_primitive_hatch` tests five connected ports, rejects a sixth, checks directional transfers and verifies that cached access stops after disassembly. The GregTech GTO fork exposes the optional port ability and core supplies the hatch. The staged pack also uses the Farmer’s Delight cooking pot in the Electric Cooking controller recipe.

### Space progression

`SpaceBody` maps 15 destinations and 12 orbits to tiers, galaxies and available solar output values. Mars requires Stellaris 2.1. Solar Surface uses tier 7 provisionally. The pack assigns solar values of 14 to Saturn Ring, 256 to Solar Surface and 512 to Solar Surface orbit. Orbit counts as zero gravity for recipes, and natural vacuum requires an orbit without local oxygen. Pumps and maintenance hatches still work.

Open `/gto_starmap` before launch or choose **Star map** above the Stellaris destination screen. Select a star system and a body. Filled markers show unlocked destinations, hollow ones need a survey. The map opens on the first missing survey and shows the circuit, matching drive and fuel, suit and module requirements, stellar distance and full-sphere receiver load. In a rocket it also checks the installed modules. Close the map to return to Stellaris for destination selection. The server checks travel independently.

Run `/gto_space` for tiers, survey circuit numbers and team discoveries. `/gto_space gas io` reads the current orbital gas recipes. `/gto_space mining 1 1` and `/gto_space drilling 1 1` list the active fuel, output and duration alternatives for a drone tier and circuit. Earth starts unlocked. Operators can use `/gto_space unlock <player> <body>`.

1. Make a blank planet data chip in a circuit assembler. Build a planet scan satellite and the target tier's drive. Tiers 1–6 use the assembler, tier 7 the assembly line and tier 8 the Space Elevator assembler module.
2. In the Satellite Control Center, select the destination's circuit and supply the satellite, chip, matching loose drive and 16,000 mB of fuel. For the Moon use circuit 1, a tier 1 drive and Rocket Fuel. The 6,000-tick survey consumes the satellite and fuel and returns data on the chip. Keep the drive for the rocket.
3. Process the recorded chip in a team member's GregTech scanner. The 600-tick scan costs 120 EU/t before overclocking. Successful output returns a blank chip and unlocks the destination and its orbit for the scanner owner's team. The server syncs each player’s own team flags.
4. Install the drive on a Stellaris rocket at the engineering station. Higher drives cover lower destinations. Saturn Ring also requires a debris deflector. Solar Surface and its orbit require a thermal and radiation shield. Returning to Earth or Earth orbit needs no GTO drive. Creative players bypass the flight gates.

The Satellite Control Center uses GregTech's satellite launch recipes. Its shape follows GTOCore's original pattern. The controller recipe uses an HV field generator in the booster slot. Supply an item input bus, a fluid input hatch, an output bus, energy and maintenance. The circuit and drive stay in the machine.

#### Rocket fuel

The engineering station installs one motor. Fitting a drive selects its fluid. The highest drive wins on older rockets carrying multiple drives. Each drive tier adds 1,000 mB of capacity to the base 3,000 mB. The deflector and thermal shield are separate modules.

| Tier | Fuel | Tank without extra modules |
| --- | --- | ---: |
| 1 | Rocket Fuel | 4,000 mB |
| 2 | RP-1 | 5,000 mB |
| 3 | Dense Hydrazine Fuel Mixture | 6,000 mB |
| 4 | Rocket Fuel CN3H7O3 | 7,000 mB |
| 5 | Rocket Fuel H8N4C2O4 | 8,000 mB |
| 6 | Cryogenic Rocket Fuel | 9,000 mB |
| 7–8 | Stellar Energy Rocket Fuel | 10,000–11,000 mB |

The mixer and fuel refinery use blue ice in place of Ad Astra ice shards. Stable Stellaris charges 1,000 mB for a tier 1 launch and another 250 mB per higher drive tier. Stellaris 2.1 reads the travel graph from the planet records. The map shows native distances. When billing fuel between known destinations, core converts distances above 60 to 60 + 12 × ln(distance / 60), then Stellaris applies its fuel multiplier. This keeps outer planets reachable with the matching drive's tank. Earlier add-on records without a connected route use a core fallback. The special destination rules apply to both the surface and its orbit.

#### Life support

A Stellaris helmet with a filled oxygen module works with NanoMuscle or QuarkTech chestplates, leggings and boots. Mix compatible pieces by slot. The helmet and oxygen drain remain under Stellaris control. Mixer circuit 1 converts 1,000 mB of GregTech oxygen into 1,000 mB of Stellaris oxygen at 30 EU/t for 100 ticks. Stellaris continues to drain the helmet independently of the environmental checks below.

Every second, an unsealed player outside a pressurized area takes 2 points of heat or cold damage above 60 °C or below −50 °C. The check uses the local Stellaris temperature timeline where available, otherwise the midpoint of the recorded extremes. A sealed suit protects against these temperature extremes.

The Saturn Ring and Solar Surface require additional protection on arrival. Fit a battery to the chestplate in the Equipment Foundry and charge it before departure. The Saturn Ring accepts NanoMuscle or QuarkTech and drains 512 EU/s. The Solar Surface and its orbit require QuarkTech and drain 2,048 EU/s. Without protection the radiation damage is 2 or 4 points per second respectively before mitigation. A pressurized area with a solid roof provides shelter. Rocket passengers, creative players and spectators are exempt. Rocket shields and deflectors cover travel only.

#### Station assembly

Build the station in a mapped orbit. Place a Space Station controller, a docking module and an environmental maintenance module face-to-face in a connected chain. Supply the controller with HV power. Right-click any module to inspect the connected station. Team membership follows machine ownership. Unloaded chunks and other teams' blocks never bridge two stations.

A standard core supports four blocks, including itself. The large core supports 16. Transparent docks and observation decks also count as docks. A powered station energy converter halves processing time while the station stays operational. Supply it with a second of UXV power at a time. Each extension adds four slots, up to 32. Multiple connected cores disable the workspace. The core pays 32 EU/t plus 12 EU/t per linked block in one-second intervals. Environmental maintenance enables the industrial workspace. Players still need Stellaris life support.

Place a docking module directly beside the Planetary Gas Collector controller. Its circuit selects an orbital gas recipe. Workspace checks run before inputs are consumed and during processing. Losing power, ownership or a required module pauses work. Reconnecting the station lets it resume.

The same docking rule applies to the Space Drone Dock, Orbital Smelting Facility, Orbital Fine Materials Factory, Orbital Nanoprecision Processing Chamber, Space Bio Research Module and Space 3D Printer. Each controller needs its own hatches and power. The smelter uses a heating coil. Its blast and alloy blast modes accept only zero-gravity recipes. The bio module switches between biochemical reactions, incubation and bio research.

Both 3D printers require a cleanroom, a programmed Data Disc and the matching molten material. Assemble a blank disc from two LV circuits, a silver plate, eight polyethylene foils and 144 mB PVC. Make the first component from bent plates in the Laser Welder. Scan the sample and blank disc together. The scanner consumes both and writes the exact component and material to the disc. The printer keeps the disc for reuse. The six shapes are motor enclosures, pump barrels, piston housings, emitter bases, sensor casings and field generator casings. The compact controllers use new crafting recipes in the elevator assembler.

#### Photovoltaics

Build the surface station with an HV, IV or ZPM hull and four matching panels in an assembler. Upgrade a station with two station control casings to make an orbital sail controller. Both structures use nine exposed rooftop panels and an energy output hatch. Each cycle lasts one second. A blocked roof, the wrong environment or a destination without a solar output value prevents a cycle from starting.

Energetic, pulsating and vibrant arrays multiply the local solar value by 1, 4 and 16 respectively. At full daylight a ground array produces 15 times that product in EU/t. Minecraft sky darkening reduces the output with weather and time of day. Sails multiply the product by 16 and consume one quarter of the product in mB of distilled water per cycle. An energetic sail in Earth orbit produces 512 EU/t for 8 mB each second.

| Location | Base value | Energetic array output | Operating conditions |
| --- | ---: | ---: | --- |
| Saturn Ring | 14 | Up to 210 EU/t | Ground station, affected by sky brightness |
| Solar Surface | 256 | 3,840 EU/t | Ground station, constant light with a clear roof |
| Solar Surface orbit | 512 | 8,192 EU/t | Sail, 128 mB distilled water per second |

These three values are pack balancing choices. Solar Surface has no vanilla skylight, so its stations ignore sky darkening. All three locations still require unobstructed panels.

With Botania Revived installed, place 64 Daybloom Motifs in one input bus slot and a Mana Pool two blocks directly below the controller. Keep the dynamo installed. The motifs switch the entire output to mana at one mana per EU and stay in the bus. The sail still needs distilled water. If the pool cannot accept a full tick, generation waits. Remove a motif to resume EU generation.

#### Space Elevator

The elevator, assembler and resource collection module each use a 3×3×3 structure. Use the in-game preview for the casing layout. Place each module controller three blocks to either side of the elevator controller at the same height and facing the same direction. All controllers must belong to the same team. Each needs its own energy input.

The elevator runs 400-tick cycles at UV on a surface with an orbit. Keep 256 nanotube spools in its item bus. They represent the installed cable and are recoverable. The power module inside the elevator sets the maximum allowed recipe tier. Research upgrades II–V in sequence to build higher modules. The interstellar drive uses the working assembler, a tier 7 drive, a wetware mainframe, Glacio air and UV components. It opens the tier 8 Barnarda C route after the team completes its survey.

The resource collection module switches between mining and fluid drilling. An ordinary run requires 16 reusable drones of one tier, a circuit and rocket fuel. With MK1 drones and circuit 1, 10,000 mB of Rocket Fuel yields a mixed ore batch in mining mode or 1,000,000 mB of hydrogen in drilling mode. Size the output hatch accordingly. Each power module upgrade quadruples the parallel limit. The assembler has four fluid inputs for multi-fluid recipes including the three space probes.

Mount an Interstellar Engineering Module opposite a working assembler or resource collection module. Put a data crystal in the same team's Interstellar Engineering Data Holder. This passive module needs no energy hatch. Successful output contributes batch work. At UV, 18 units of work yield one engineering point. The module saves the remainder and doubles the award when a powered station connector is loaded at the lift's X and Z in orbit.

Road of Heaven uses the same placement rules and requires 1,024 spools. The mega assembler and mega resource miner require this upgraded elevator. Their parallel limit grows by a factor of eight per tier. The base modules use a factor of four. The mega assembly line needs Road of Heaven and a data access hatch. It uses GregTech assembly line recipes and doubles parallelism per upgrade. In orbit a shield hatch and laser input together provide workspace on compatible machines. Work requiring station conversion still needs a dock.

#### High-performance computing arrays

Use the standard GregTech HPCA and an optical computation transmitter. Upgrade four advanced computation components or four active coolers in the assembler to make one NICH part. Repeat with four parts of the preceding grade for GWCA and Stellar. Processors also need two field generators, four data modules and solder. Coolers need four pumps and PCB coolant. The assembly voltage and field generator or pump tier progress together.

| Grade | Assembler | CWU/t per processor | CPU standby / peak EU/t | Cooling per matched pair | Peak PCB coolant per cooler |
| --- | --- | ---: | ---: | ---: | ---: |
| NICH | UV | 64 | 30,720 / 491,520 | 16 | 16 mB/t |
| GWCA | UHV | 1,024 | 491,520 / 7,864,320 | 256 | 64 mB/t |
| Stellar | UIV | 16,384 | 7,864,320 / 503,316,480 | 4,096 | 512 mB/t |

Each active cooler draws the matching processor's standby power. Install one matching cooler per processor and supply PCB coolant through an input hatch. Three Stellar processors and three coolers leave three positions for heat sinks or a bridge. They provide 49,152 CWU/t with a peak draw of 1,533,542,400 EU/t and at most 1,536 mB/t of coolant. Use a MAX energy hatch or two OpV energy hatches at full load. Larger networks need bridges and optical network switches. NICH and GWCA also supply the UEV through OpV integrated control core recipes.

#### Dyson spheres

Use the assembly line after Dyson Sphere research to build a Launch Silo and Receiving Station. The silo recipe substitutes GregTech energy clusters for the unavailable Extremely Max Battery. Place the silo on a planetary surface. Each launch takes 64 Dyson Swarm Modules, 512 CWU/t and 31,457,280 EU/t for 50 ticks per distance unit. Earth takes 200 ticks and Pluto takes 7,900. All teams in the galaxy share the resulting sphere. Run `/gto_space dyson` for the current galaxy's launches, damage and power.

The receiving station accepts one optical computation hatch above its controller, one fluid input and up to eight dynamo, substation or laser outputs. For N launches it uses floor(√N) mB of Gelid Cryotheum per second and max(1, floor(N × distance / 10)) CWU/t. Each launch adds one MAX voltage unit of output before damage. The distance factor is the rounded number of quarter AU from the local star, with a minimum of one. Moons and rings use their parent planet's stellar distance. Glacio uses one AU and Barnarda C uses 0.3 AU around its own star, independent of the travel distances. The solar system values use rounded [JPL orbital elements](https://ssd.jpl.nasa.gov/planets/approx_pos.html) and [NASA's Ceres distance](https://science.nasa.gov/dwarf-planets/ceres/facts/).

The sphere can hold 100,000 launches. Completed generation cycles can increase damage. Above 60% damage, power falls and the receiver emits a redstone warning. The next launch repairs damage instead of adding capacity, even if all 100,000 slots are full. A damage event at 100% removes one launch. Only one receiving station or boosted probe can use a galaxy's sphere at once.

The `gto_dyson` GameTest connects two stocked HPCAs to a silo and receiver using optical pipes. It completes the final 200-tick launch with a GWCA array. A competing load on the Stellar array leaves 39,999 CWU/t and the Earth receiver waits. Once 40,000 CWU/t are available it transmits 4,294,967,296,000,000 EU over 20 ticks through adjacent 1,048,576 A OpV laser hatches. The test advances machine ticks directly, checks energy and coolant draw and uses the registered components' actual capacities.

The `gto_optical_grid` GameTest runs 36 Stellar arrays with HPCA bridges behind 27 Network Switches. Cutting power to a trunk reduces capacity from 1,769,472 to 884,736 CWU/t. Restoring power brings back all 36 arrays.

A 40-launch Earth receiver feeds a laser input hatch. The test reserves computation for the receiver, requests the Saturn system load, increases it to Pluto’s 1,580,000 CWU/t and allocates the remaining capacity for 400 ticks. Each branch uses two UIV chemical reactors, one base coolant mixer and two PCB coolant mixers. It must finish with at least its starting reserves and make at least 614,400 mB of PCB coolant.

The fixture supplies startup energy, launches, Gelid Cryotheum, biphenyl dust, chlorine, lazurite dust and distilled water. It meters transfers between machines and drains hydrochloric acid. The laser link and the adjacent dynamo and fluid hatches use native automatic transfers. Long-distance factory cabling, raw material sourcing and long-term sphere maintenance remain separate checks.

#### Probe reception and planetary drilling

Place the Space Probe Receiver in orbit and keep a 9×9 area above the roof clear. Insert a reusable probe and select circuit 1 for Heavy Lepton Mixture, 2 for Starlight or 3 for Cosmic Element. Higher circuits require higher probe tiers. The six base recipes work independently of a station. With exclusive access to a sphere of at least 200 launches, output is multiplied by the number of complete groups of 100 launches. A busy sphere leaves the base recipes available.

The Starcore Miner reads the current dimension's GregTech vein registry. Each 20-tick cycle at MAX voltage requests space for 65,536 standard ore blocks per distinct material. Use an ME Output Bus facing a powered drive. Pending ore in the bus prevents another cycle from starting. The lunar fixture fills a 1k cell partway through the first transfer and checks that the miner stops drawing EU. Adding two 256k cells lets the bus drain and mining resume. Two batches deliver 2,752,512 blocks across 21 materials. Dimensions without eligible veins leave the miner idle.

For passenger travel, place an elevator connector in a powered orbital station at the same X and Z as the elevator controller. Keep two blocks clear above the connector and provide a clear landing with solid footing in front of the elevator. Sneak and right-click an endpoint with an empty hand. The link rejects duplicate endpoints, blocked landings, foreign teams and inactive machinery. The transfer uses the running elevator and consumes no rocket fuel. Keep the other end loaded so its energy and structure state are current.

The staged pack adds four surface gas recipes and 13 orbital gas recipes. Six drone tiers have debris recipes for each of three galaxies. The Planetary Gas Collector uses the station workspace. The Space Drone Dock runs the debris recipes in a powered station workspace.

With Stellaris 2.1, core registers 305 ore variants across 11 host stones and loads 20 normal-preset bedrock fluid deposits. The stable profile omits the Mars stone and its deposit.

`port_space_ores.py` expands 45 GTOCore vein definitions into 105 entries for 12 destinations, or 93 entries without Mars. Each worldgen layer targets one dimension. Barnarda C uses ordinary stone and Glacio also accepts deepslate. The Far Orbits integration removes 12 standalone ore features from five biomes on Glacio, Mercury and Venus. Only newly generated chunks pick up these changes. The converter also ports the separate Ancient World Anima Tree Leyline into the AE progression pack: its dike replaces stone and deepslate, and does not generate in the Overworld. The two elemental crystal dikes join GregTech Modern's Overworld veins on a core layer over stone and deepslate. A fourth pack adds six veins to Alfheim, on a core layer over livingrock and with their own ore prefix: the leyline, both crystal dikes, Elementium, Manasteel and Gaia. The Otherside entries have no counterpart, since the pack's Otherside has no sculkstone ores.

Pluto's Certus Quartz uses Modern's layered generator. With Far Orbits installed, the Moon Cheese Vein replaces Stellaris moon sand and moon stone at Y 84–94. The dike has cluster size 40, density 0.8 and weight 20. It selects Moon Cheese Ore and Cheese Blocks at 4:1 odds. Moon deepslate is outside the lunar stone rule. Mine the ore for edible cheese, use Fortune for more or Silk Touch to keep the ore. Nine cheese pack into a block and unpack without loss. Run `gto_space_progression` to check the layers, ore lookups, sample lunar placement and team data. `verify-space` checked fresh dedicated worlds on both profiles. It found ore on 11 stable surfaces and 12 with Mars. GregTech returned valid fluid yields on every expected destination, including the Solar Surface. Glacio has no deposit. Each destination test forms an MV Fluid Drilling Rig, checks energy use and runs 20-tick cycles at initial yield, half reserves, one operation left and exhaustion. The fixture advances reserves between samples using GregTech's depletion API and checks the actual yield and remaining operations after drilling. The Glacio rig must stay idle. Both profiles passed on seeds 271828 and 314159.

### First Moon flight

Use an HV assembler for the satellite. It takes two HV sensors, four HV cadmium batteries, two HV emitters, two advanced power thrusters, two solar panel covers, one HV robot arm, four stainless steel rods, 16 stainless steel plates and 1,152 mB of PVC. For the tier 1 drive, use one HV sensor, one HV emitter, four advanced power thrusters, eight small steel fluid pipes, 12 tier 1 heavy-duty plates and 2,304 mB of aluminium.

Craft the four Stellaris suit pieces and install the tier 1 oxygen module in the helmet. This module uses iron ingots, titanium nuggets and clear glass. A mixer on circuit 1 converts GregTech oxygen to Stellaris oxygen one for one. Fill the helmet before launch. Make an engineering station, nose cone, four fins, engine, titanium plating for the launch pad and two fluid cells. Use the engineering station to assemble the rocket with eight titanium ingots and the rocket parts. Budget Rocket Fuel for the survey and both legs of the flight.

The staged test crafts each pattern with sample ingredients and matches the rocket in a placed station. The EV audit excludes planetary resources until first landing. Earth orbit supplies zero gravity for the Quantum Eye in the control center’s HV field generator. The client fixture carries both 1,000 mB fuel cells from Earth, wears the full Stellaris suit with a 1,200 mB tier 1 oxygen module, and spends at least 10 mB on foot on the Moon before returning. Each leg still uses a supplied empty rocket.

### Component production

Hand-form curved copper plates with hammers for the first ULV motors. The pump, regulator, arm and conveyor also work as covers. Two regulators go into the precision steam mechanism. Superconductor bases use wiremill circuit 5. Sinter ceramic blanks and cut each block into nine bricks, then cut each brick into four flakes. The loom on circuit 4 converts two fibers into mesh. The drawing tower accepts the jumbo spool for bulk fiber production.

The hydrogen recipes use GregTech hydrogen. The precision assembler uses sculk catalysts in place of Deeper and Darker sculk bones to make reinforced echo shards for the bedrock drill and grinding head. Soul crystals take World of Silence echo grass, a silicon seed, liquid echo shards and helium with a reusable Apothic Enchanting soul-touched sculkshelf. The extraction recipe for cerebrum accepts the upstream villager or witch spawn egg catalyst. Optional organ byproducts remain unavailable.

### High-tier supply routes

The super blast smelter uses 64 rotary hearth furnaces and 64 blast alloy smelters in place of the old GCYM mega controllers. Its assembly requires laser high-temperature processing research. Cut silicon carbide and germanium-doped crystals into 64 wafers each in an EV cleanroom, then engrave and cut the patterned wafers into six IGBT or FPGA chips at IV. Ultra-fine grinding in the Nano Phagocytosis Plant supplies nanoscale niobium and zirconium.

Vacuum-freeze an ender pearl at 120 EU/t for 600 ticks, then arc-smelt it with 576 mB of blaze at 480 EU/t for 200 ticks to get a warped ender pearl. Core supplies the frozen intermediate in place of Torchmaster. The speeding pipe uses a normal tungsten steel fluid pipe inside the huge stainless steel pipe in place of Ad Astra's duct.

The greenhouse samples the weakest skylight across its nine planting positions. Darkness blocks new work and resets progress at the next one-second check. Light levels 1 through 12 subtract ten ticks per second. The greenhouse is also a crafting ingredient for the incubator and large greenhouse.

#### Infinite Cell Component

The Infinite Cell Component is a crafting and research item. The Suprachronal Assembly Line needs 64 components. Scanning one gives 120 Data Storage points and it serves as the tier 11 data-testing input.

Each component requires 64 of the AE2 fork's 256M components and 64 Creative Energy Cells among its assembly inputs. Surround a UV Field Generator with eight Dense Energy Cells to craft a Creative Energy Cell (Inert). The crafted version cannot power a network. Creative-menu copies still work. The pack's AE2 fork enforces this distinction through placement and dismantling.

#### Processing tanks and pigment mixing

On Glacio, use a World Data Scanner with a reusable Glacio record and 20 Glacio stone to recover one spirit in 1,600 ticks at IV. Far Orbits has no Glacian Rams. The scanner replaces the upstream drop. Each of the four reaction recipes uses one spirit and 16 gold ingots, gilded blackstone blocks, raw porkchops or gunpowder to make a reusable Pygro, Pygro Brute, Mogler or Sulfur Creeper sample respectively. These stand in for the missing Ad Astra eggs.

The extraction controller waits up to 100 ticks for ME parts. The first 400 continuous ticks consume inputs without yielding products. Supply concentrated cloud seed, fire water and vapor of levity at ticks 100, 300 and 400 respectively. Keep the other two stage fluids out of the input hatches at each checkpoint. Nutrient distillation is due every 20 recipe ticks.

The digestion tank checks coil heat and marks the active pool with steam. Contact inflicts heat damage once per second. The dissolving tank checks the ratio across input hatches before parallel processing. Incorrect proportions consume the batch without output unless the extension is present. The pigment mixer uses perfect overclocking. The `gto_processing_tanks` test fills a four-tank hatch with a registered recipe, checks the exact ratio and adds one extra mB of water to verify that only that batch spoils. With the extension installed the same inputs must yield 30,000 mB of solution and leave the extra mB. The extraction test stalls without nutrients, supplies all three startup fluids, then reforms the controller during a paid batch and checks the sample and both outputs. The `gto_pigment_mixer` test checks formation.

#### Eye of Harmony

Research Universe Simulation, assemble the controller, and provide an exact World Data Scanner record and a programmed circuit from 1 to 4. Each simulation consumes 1,024,000 mB of cosmic element and 1,024,000,000 mB each of hydrogen and helium. The connected ME grid prepays startup EU over successive transfers. Each circuit step doubles speed and multiplies energy cost by eight. The machine advances after starting 17 plus four times its current tier in matching runs. Lower-tier repeats do not advance it.

The `gto_harmony` test forms the Eye, fills the output bus and verifies that no EU is drawn. It then supplies all but one EU and verifies that the input survives. The last EU completes prepayment. The test advances 21 jobs through native item buses and checks the tier unlock and total debit. It uses a test grid provider and small item batches.

`gto_harmony_bulk` runs the loaded Overworld recipe. A formed storage array with MAX storage and transfer units and a UIV transfer booster pays over two server ticks. A repeated lookup on the first tick must leave all three fluids untouched. The test preloads the ME input hatch and the array, then compares every item and fluid in the ME output buffers with the recipe. It supplies AE network power separately.

Start with the Overworld, then the Moon, then the End or Mars. The End supplies tier 3 on stable Stellaris. Planetary deposits determine simulation products on reload. Tier 3 and above yield 65,536 mB of raw star matter plasma per tier. Tier 6 and above also yield 16 mB of spacetime per tier. Barnarda C is tier 9. The final tier uses 64 quantum chromodynamic charges instead of a record.

The Solar Surface has Tartarite deposits beneath lava in its Tartarite biome. Elevator mining circuit 31 also yields Tartarite with MK5 or MK6 drones. Circuit 32 requires MK6 drones for Starmetal. Starmetal plasma from the stellar forge is an earlier source because MK6 drones themselves need Starmetal wire.

Distill 121,000 mB of liquefied Glacio air for 2,000 mB of aether. The cracking route returns 999 mB per bucket and needs a starting supply. Distill the same volume of liquefied Jupiter air for 3,000 mB of salamander. The arc generator uses Botania Revived’s blaze quartz with salamander for sanguinite. Both superheavy alloys use the orbital smelter with their registered component ratios.

World of Silence replaces Deeper and Darker. The local starter recipe autoclaves 16 resonant quartz and 16 echo shard dust with 1,000 mB of transcending matter for one resonarium gem. Use the GregTech gem upgrade recipes for the flawless and exquisite grades. This is a pack balance choice, subject to survival playtesting.

The alloy blast smelter produces Abyssal Alloy using Barnarda air, radon and the registered dust ratios at 10,800 K. This supplies the plates used in cosmic diodes. Soul crystals supply the celenegil route into legendarium plasma. The stellar forge takes Apotheosis gem dust and sculk catalysts for BlazeCube plasma. Extract dragon breath from Apothic Enchanting infused breath. Convert Far Orbits Barnarda C logs one for one in a crafting grid before using them in the incubator.

### Extraction, processing and maintenance

Run the world data scanner at the destination. Vanilla dimensions use their local dust and air. Space destinations use stone dust, air and the numbered circuit shown in the recipe viewer. Each survey also consumes a data stick and PCB coolant.

- Void mining uses a dimension record in an item bus and drilling fluid. The rig also needs a numbered circuit to select a registered deposit. The infinite rig draws from the local bedrock deposit without depleting it. It produces 256 times the normal yield at ZPM and 384 times at UV.
- The advanced infinite drill surveys a five-by-five chunk area. Insert a drill head in its input bus and supply blaze or blaze cube fluid to reach 2,000 K. A neutron drill head increases yield with heat. Distilled water, liquid oxygen and liquid helium cool a running drill. A powered drilling control center within 16 blocks boosts same-team infinite drills by 50% per tier above IV. Only the strongest center applies.
- Digital miners use GregTech's native ore mining, enchantments and protection checks. The multiblock limits range by power and framework tier. Use one configured GregTech item filter on the controller. Sneak with an empty hand to retrieve it. A paid cycle mines a batch on one layer. The single HV miner handles up to four blocks. The multiblock limit is `4 × 2^tier` blocks. Use an empty bucket on the controller to cycle ignore, collect and void modes. Only source blocks qualify. Install a GregTech fluid filter to limit the selection. Sneak with an empty hand to recover the item filter first and the fluid filter second. A full collection tank leaves the source in place.
- Install a matching-tier electric machine in the processing plant. The optional extension raises the parallel limit from four to eight times the supply tier. The compound extreme cooling unit needs its wings for plasma condensation.
- The heat exchanger returns cooled alloy and one steam grade. After 800 continuous ticks it upgrades steam to high-pressure steam or high-pressure steam to supercritical steam. A missing water supply stalls the recipe.
- The magnetic fluid generator limits plasma parallelism by laser and glass tier. Its accelerator increases parallelism and fuel duration. The Artificial Star accepts a laser output or a wireless interface with a finite local buffer. The ME grid applies port and storage limits.
- Both reactor controllers use GregTech fluid transfers. Blocked cooling outputs preserve the input. Excess damage shuts down the controller. This port omits destructive meltdowns.
- A charged HV, EV or IV maintenance drone in an appropriate drone hatch services loaded same-team maintenance hatches and moves muffler contents to a free output bus. Ranges are 64, 256 and 512 blocks. For portable maintenance, use a charged drone in hand to deploy it and use it again to recall it. The carried drone scans one loaded chunk per tick within 32, 96 or 288 blocks. Both modes charge for completed service only. Dispatch is simulated on the server. The [three drone icons](rendering.md) show paired rotors, a camera and a tier marking.

The Infinite Intake Hatch collects 8,000 mB of the dimension’s gas collector fluid each second when its face is open and the hatch is enabled. The Air Vent is both a crafting component and a cover for a fluid input. It collects up to 200 mB of the local gas every 20 ticks. A blocked face, a missing gas collector recipe or a full tank stops intake. The `gto_utility_covers` test checks blocked, open and removed vents.

### Heat transport and processing encapsulation

Connect the heater and consumer with copper heat pipes. A valve gates the path with redstone. Use a screwdriver to invert its signal. The server searches up to 256 nodes in loaded chunks. The boiler checks room for steam before spending water. Run `gto_heat_network` to check the valve, cooler and boiler.

Use a GregTech tool data stick on the access port of a running chemical plant, reaction furnace or polymerization reactor. Use the stick on a terminal of the powered encapsulation center. Repeat in production order, placing the terminals from bottom to top, then north to south, then west to east. Link the center to the execution module with the stick. Keep the linked machines loaded and on the same team.

The module consumes external inputs and carries matching intermediate outputs between steps. A blank AE2 pattern requests encoding. The implementation accepts deterministic item and fluid steps and rejects unsupported capabilities and arithmetic overflow. The public source exposes the structures. The interaction and accounting rules here are local replacements for private GTOLib code.

### Electrochemistry

The electroplating bath runs one balanced pair of half reactions per batch. Looking at the controller, place input hatches on opposite sides of the top layer. Its center strip accepts outputs and exactly one membrane hatch. The basic hatch holds one membrane. The advanced hatch holds nine and selects a compatible membrane automatically.

For a first cycle, supply 2,000 mB of hydrogen on one side and 1,000 mB of oxygen on the other. Install a proton exchange membrane, provide power and maintenance, and leave room for 2,000 mB of water. A cation membrane cannot substitute for a proton membrane.

The converter stores the electrolyte and produced and required ion amounts on each recipe. The bath reads the current recipe map and checks each side independently. Opposite charges determine the smallest whole batch counts. Repeated ion demands add up and the other side must supply them. After those demands are met, remaining ions can yield water, hydrochloric acid, salt or sodium hydroxide, in that order. At least one constituent must cross the membrane.

The bath checks scaled inputs and output space before starting. A Parallel Control Hatch allows multiple batches, limited by the supplies on each side. Membrane material changes duration and EU/t. The `gto_electrochemistry` GameTest checks 20 materials, 25 standard half reactions, 1,560 two-material turbine rotor coatings, side isolation, a limiting input, blocked outputs, a full powered cycle and the product of combining excess ions.

The giant electrochemical workstation requires Laser Reaction Condition Control research. In plating mode it pools input hatches, combines the demands of both halves and consumes them together. Its parallel limit doubles for each 900 K of coil temperature. Cupronickel coils permit four batches. Switch to electrolyzer mode for ordinary GregTech recipes without a membrane.

Both machines charge membrane wear at the start. The basic hatch uses the square root of the batch count, rounded up. The advanced hatch uses the fourth root, rounded up. Remaining durability limits the number of batches. The `gto_electrochemical_workstation` GameTest checks four simultaneous batches, the last use of a worn membrane and a switch to water electrolysis.

Install one Thread Hatch to run several distinct recipes together. UV provides four threads and each higher tier doubles that count up to 256 at MAX. Without a hatch the workstation runs one recipe at a time. Each recipe still uses its own coil parallel limit. A balanced pair occupies one thread, even when both input orientations match.

Switching the workstation mode changes which recipes can start. Running jobs continue to draw power and keep their remaining work through a save and load. They share the output hatches and wait if another job fills the available space. The controller shows the first job's progress. The workstation test runs electrolysis alongside plating and checks both outputs after a save and load.

GregTech provides Parallel Control Hatches from IV to UV. Core extends the series from UHV through MAX, using the native adjustable parallel limit from 1,024 through 1,048,576. Each Thread Hatch requires its own tier of Parallel Control Hatch. The MAX arm, conveyor and pump serve as crafting components and cannot install covers.

#### Programmable inputs

Each Programmable Hatch on the giant workstation forms a separate group of item slots and fluid tanks. Put both halves of a plating reaction in the same hatch. Ordinary input buses and hatches still form a shared group. Power, membrane durability and outputs are common to all groups.

Use a screwdriver on a connected hatch to cycle through plating, electrolysis and following the controller. Sneak and use the screwdriver to read the current selection. New hatches follow the controller. A pinned mode stays selected when the controller switches and survives a world reload. A Thread Hatch lets different groups run different recipes concurrently.

With AE2 installed, assembler recipes cover LV through OpV. They take the LV circuit, vibrant quartz glass and eight PVC foils used to make the upstream virtual item provider directly. The MAX parts and virtual provider configuration are unavailable. Cross-recipe controllers isolate each group's inputs and restore paid jobs after structure repairs. The Wiremill test runs separate copper and gold jobs through a repair. Other controllers see an ordinary dual input hatch. The `gto_programmable_inputs` test checks the 13 recipes, mode persistence, input isolation and parallel limits.

#### Flow fuel cell

In charge mode, put fuel and its reactants on one side and spent electrolyte on the other. Provide a compatible membrane, input power and room for charged electrolyte and reaction products. Membrane efficiency and electrolyte density determine the whole mB stored. The controller checks both input banks before draining either.

The loader derives fluid fuel energy from combustion, gas turbine and rocket generator recipes on each reload. It searches each fuel tag for a fluid with a known composition. This keeps the diesel recipe available when another mod's diesel appears first. Both test environments check for 38 fluid fuels, metallic hydrogen and six electrolyte templates.

Switch modes while idle and feed charged electrolyte back into the machine. Each discharge batch consumes 200 mB over 200 ticks, spends one membrane use and returns 190 mB of spent electrolyte. The dynamo, membrane and available fluids limit parallel batches. The `gto_flow_fuel_cell` GameTest charges iron-chromium electrolyte with ethanol and checks the energy and fluid balances.

The assembler recipe requires the Chemical Energy Devourer. This generator draws air from the dimension through an unobstructed intake and uses 10 mB of lubricant every 72 running ticks. With UV or better output, 320 mB of liquid oxygen doubles generation. Adding 480 mB of dinitrogen tetroxide raises the multiplier to four. The generator checks boost fluids every 20 running ticks and applies the result to subsequent batches. Run `gto_chemical_energy_devourer` to check both assembler recipes and generator operation.

### Research

Put a Sample Crystal and one item or 1,000 mB of fluid into a GregTech scanner. Each scan takes 400 ticks at 8 EU/t plus 8 EU/t per byte before overclocking. The five crystal sizes range from 4 KiB to 4 GiB. Forms of the same material share their first scan. Repeats give one sixteenth of each domain's points, rounded down. The scanner records discoveries on successful output. The crystal carries the points until a Sample Analysis Station consumes it using EU and optical computation. Slots accept one crystal. The Sample Analysis Holder must face the same way as the controller.

Scan the EV Data Access Hatch for the Data Bank, then the LuV Scanner for the Sample Analysis Station and its holder. Either scan order works. Team history lives in the overworld's saved data and uses the effective FTB party when available.

The intelligent scanning platform reads one unlearned sample per powered cycle and uses the highest-capacity available crystal. Its ME proxy skips already learned samples. The analysis and research center uses the same progression at half duration. The supercomputing center runs GregTech computation components with matched cooling and casing tiers. Leave output space for spent thermal conductors.

#### Recording assembly line templates

For a first Standard Template Construct (STC), scan an IV field generator to unlock basic assembly line components. Build the IV Recipe Exporter in an assembler using the AE2 printed calculation circuit. The exporter has its own `data_export` recipe type in addition to the 149 generated types.

1. Put a blank data stick in the powered exporter. Look at the machine and run `/gto_research export electric_motor_luv`. Use Tab after `export` for recipe names.
2. The exporter consumes one carrier and runs for 600 ticks at IV power. Once you have a formed research data center, you can instead hold a single blank carrier and run the same command while looking at its controller. The center writes the held item immediately.
3. Put the recorded carrier in the assembly line's data access hatch. For bank-only media, use a data bank and an optical data connection. Templates can be shared across teams. Removing the last available copy revokes access. A motor template cannot unlock a pump from the same node.

The writing machine and player must belong to the same team and that team must have unlocked the node. Carrier tiers follow GTOCore from data stick, orb and module through Neural Matrix, Atomic Archives, Obsidian Matrix, Closed Timelike Curve Guidance Unit and Microcosm. The port accepts blank media only. The Quantum Force Transformer produces Microcosms. With GregTech research disabled the assembly line has no data hatch, so the owner's team unlock applies directly. Recipe types outside the regular and suprachronal assembly lines retain team checks.

Open `/gto_research tree` to search localized names or IDs, filter available technologies, follow prerequisites and assign a team center. Use `/gto_research tree <node>` to open a technology directly from a JEI hint. [Research tasks](research-audit.md#ftb-quests) open the same view. Refresh to read current progress. Run `/gto_research info <node>` to see the required carrier and available templates. Click a recipe name to fill in the export command. The nine MAX component recipes use qualified names such as `/gto_research export suprachronal_assembly_line/max_electric_motor`. Record each on a blank Closed Timelike Curve Guidance Unit. A scanner can back up a template onto another blank carrier of the same kind. It rejects attempts to overwrite a recorded template or downgrade a bank-only carrier.

For remote access, put the carrier in a formed data bank's data access hatch. Supply power and connect the bank's optical data transmission hatch to an optical data reception hatch on the consuming machine. A data module or higher carrier requires the bank. Power loss or a broken optical route prevents new recipe starts.

`gto_research_export` powers an exporter for 600 ticks, serializes the result and checks a different team's formed assembly line. It replaces the local hatch with an optical receiver and checks a powered bank, duplicate carriers, scanner copies, cable removal and power recovery. It checks MAX authorization through the receiver without crafting MAX components. The pack reload test checks both template indexes against current recipes. The separate `gto_max_production` test supplies the full suprachronal structure with a powered bank, a wireless template and the ingredients for one MAX motor. The dedicated-world tests complete biology and optical sampling in orbit with changes to radiation and a powered beam under vacuum.

#### Research data centers

Scan the Data Bank and accumulate 14 data storage points and 120 computation points to unlock the Research Data Center. The assembly line recipe uses the AE2 fork's 16M cell component. A Computational Sampling Holder in a powered High Performance Computation Array (HPCA) adds computation points to its team's crystal every five seconds. It samples the square root of active capacity and buffers up to 1,024 points. The cached load bonus is pending.

Use `/gto_research` to see team points, progress and numbered data centers. Use `/gto_research start <slot> <node>` to assign a formed center and `/gto_research cancel <slot>` to release it. Unloading a center pauses its work. Breaking it removes its slot. Earned computation stays with the team. Each center needs a computation receiver, PCB coolant and power. LuV glass allows 16 CWU/t before the data slot bonus, doubling each glass tier. Every 20 working ticks use 100 mB of coolant. Scanning the previous fusion reactor discounts the work for tiers II and III by 92% under normal rules.

Use `/gto_research <page>` to browse ten nodes at a time and `/gto_research info <node>` for prerequisites, thresholds, scan targets and work. The normal preset has 153 registered nodes. The converter treats the normal tech tree as level 1 for ME Smart Gating Clustering. The recipe converter runs `port_research.py` to follow prerequisites, generate `ResearchBranches.java` and map source names and tiered arrays to stable IDs. Existing team progress and queue entries use the same IDs. All 153 nodes have scan targets. A team may pay the full computation cost when a discount is unavailable. Magneto Resonatic Circuit Upgrade adds one circuit per operation before parallel scaling. Cybernetic Exoskeleton accepts a Bioware Processor in place of the unported Prototype Heart.

Bio, black hole and virtual universe data hatches have 25, 36 and 49 slots respectively. Each distinct GregTech recipe on valid data carriers adds 1% to the data center's slot-adjusted limit. The center rounds down after both bonuses. Duplicate carriers count once. The next computation request reflects inventory changes and recipe reloads.

Research Data Center Overclocking requires Bioware Supercomputing. With the team unlock, a center capped at 16 CWU/t can request 32 when the network offers 48, or 64 when it offers 144. As in GTOCore, the higher supply is a threshold. The center draws only the accelerated rate, capped by remaining work. Scanning stem cells earns biology points. The separate biology sampling holder works in the Space Bio Research Module.

`gto_research_queue` checks hatch sizes, duplicate data sticks, removal of the final copy and the bonus calculation on a formed center. It supplies research points and simulated network capacities to test the overclock thresholds, team isolation and persistence. The live optical connection in this test supplies 4 CWU/t.

Scan the IV field generator for LuV components and the IV energy input hatch for LuV energy input and output. The component casing chain requires its corresponding component technology and the previous casing from ZPM onward. Assembly points start at ZPM and energy points at UV in their respective casing and hatch chains. Assembler, circuit assembler, assembly line and assembler module outputs earn four assembly points when no explicit scan reward overrides them. The first scan after a recipe reload rebuilds this index.

Seven additional sampling holders share a team-bound, capacity-limited buffer. Energy samplers fit dedicated positions on mega turbines and the large and hyper reactors. Each completed run above 4,194,304 EU/t earns points after 900 continuous ticks. A sampler needs a separate power output. Chemical plants and complexes support catalyst sampling. Interstellar sampling runs on the Space Elevator engineering module, biology sampling on the Space Bio Research Module and optical sampling on the Optical Resonance Testing Platform. Batch export and power-loss refunds remain open.

The `gto_research` GameTest uses actual scanner lookup and output, checks concurrent discoveries and team isolation, and forms the station. It advances scanner and station completion directly. The `gto_research_queue` test powers an HPCA, samples a crystal and transfers computation through an optical cable to a formed center. It checks EU and coolant consumption, point thresholds, saved progress and slot ownership across dimensions.

`gto_research_branches` checks saved names, 64-bit work totals, assembly rewards, component prerequisites and energy hatch unlocks. The recipe smoke test checks all 64 LuV through OpV assembly line component replacements. `gto_energy_sampling` forms a Large Naquadah Reactor with a dynamo and a sampling holder, advances a synthetic generator recipe through warm-up and checks the resulting crystal and fractional points.

#### Storage and thermal sampling

The Data Storage Testing Plant consumes an AE2 cell component on circuit 1. Use a dedicated sample network. **Inserting material destroys it.** The low-priority ME interface accepts inputs only during compression and charges whole bytes per insertion. Analysis uses 400 ticks plus 20 per fragmentation unit. Points scale with distinct keys, squared fill fraction and squared log₂ of capacity. The port recipe substitutes an AE2 interface and four 64k components for the missing storage access hatch and T4 storage cores.

Fill the Thermodynamic Analysis Platform's two heat hatches with at least 1,000 mB each. Start within 10 K of equilibrium, then change the temperature difference before the 600-tick ZPM cycle ends. Basic and advanced hatches cap temperatures at 850 K and 3,600 K. Place a hatch beside a machine controller to condition recipes. Liquid helium at 4 K satisfies the two fuel recipes requiring less than 10 K. Empty contacts cannot satisfy either bound.

### Wireless data and computation

Install a transmitter in a data bank or computation array and a receiver on the consuming machine. Both hatches must be loaded, formed and owned by the same team. Use a screwdriver to cycle through 16 channels. Sneak to cycle backwards. Data banks must stay powered. Computation uses the provider’s live capacity. The research export and queue tests switch real machines from pipes to wireless hatches and check revocation.

### Block conversion rooms

The conversion room works on blocks below its controller once per second. Install a block bus and use a Conversion Simulation Card on the controller to convert inventory instead. Sneak with an empty hand to retrieve the card. The small room converts up to four times the voltage tier minus seven blocks per second. The large room starts at 64 blocks per second at MV and doubles per tier above UHV. A full bus can replace a whole stack in place. Partial conversions wait for output space.

### Processing and generator arrays

Use a stack of identical machines on a formed controller to install or exchange it. The Machine Access Interface gives players and pipes access to the same stack. Disconnecting the structure locks the interface until repair. Sneak with an empty hand to retrieve it. A running array locks its stack. Breaking the controller drops the installed machines.

IV and LuV Processing Arrays accept up to 16 and 64 single-block electric machines respectively. The lowest glass tier limits the machine tier. Installed machines select the recipe type, cap the voltage and set the parallel limit. The Generator Array accepts up to four generators of one kind. Its normal preset multiplies their combined voltage by 1.3, capped by the output hatch. Whole batches consume fuel and supply energy. The array discards secondary products. Use a wireless dynamo for wireless output.

### Drawing optical fiber

The drawing tower accepts 16 to 96 drawing layers. A hotter coil and taller drawing section change the cycle time. Above 10,000 K the coils can also increase parallelism. Install the matching spool in the spool hatch. Each start consumes one spool. Circuits 1, 2, 3, 14 and 15 select micro through jumbo spools. The two largest sizes require tier 4 vacuum. The silica tube and optical preform each carry their current processing step. Each subsequent recipe checks the exact stage.

### Industrial components

The compressor takes 64 AE2 matter balls, 64 AE2 singularities or 64 neutron piles to make one small standard, extended or special component respectively. Five small components make one medium component. Five medium components make one large component. Upstream calls the standard recipe IDs `blasting_industrial_components_*` despite their standard output. The separate blasting family has no compressor chain in the reference. The four families use [distinct board designs](rendering.md), with one, two or three boards to mark the size.

### Plasma forging and batteries

The forge produces the Infinity Catalyst from contained exotic matter, essentia matter, infinity and high-energy quark-gluon plasma. An autoclave consumes the catalyst with 1,000 mB of spacetime to make the Spacetime Catalyst. The forge reuses that catalyst to produce Spacetime Continuum. Core draws the Infinity Catalyst as an animated sprite and the Infinity Singularity with its own static core and rim.

The UHV and UEV fusion computers use the normal GregTech ring with MK IV and MK V casings and their matching coils. Sixteen input hatches give 1.28 and 2.56 billion EU of startup capacity. `gto_high_fusion` forms both rings, rejects a one-EU shortfall, checks the tier boundary and verifies that a hot ring pays the startup cost once. Taranium-rich helium plasma requires 1.2 billion EU and Infinity requires 2.1 billion.

The Hyperdimensional Plasma Fusion Core runs plasma and stellar recipes. Use a uniform set of Uruium coils for stellar forging or plasma recipes up to 32,000 K. Infinity coils support 36,000 K plasma recipes. Mixing coil types invalidates the structure. The five rechargeable MAX batteries run from UEV through MAX, with a capacity of 9,223,372,036,854,775,807 EU each.

### Nanite modules

The processing center checks mounted ore extraction, bioengineering and polymer twisting controllers against the recipe family. Both sides must be formed and share a team. Use a stack of booster nanites on the center to exchange the booster. Sneak with an empty hand to remove it. Iron starts at ZPM with one percentage point per nanite. Eternity reaches 1.6 points per nanite at OpV. A successful roll keeps the required nanites and suppresses their contaminated output.

Use gold, orichalcum or enderium nanites on the PCB Factory for tiers one through three. Higher tiers need the corresponding nested extension. Tier two starts at 30,720 EU/t and tier three at 491,520 EU/t. The Nano Forge uses carbon, amprosium and draconium. The lower of structure and nanite tier controls parallel processing. Each tier above the recipe requirement doubles the swarm's parallel limit and enables perfect overclocking.

The Component Assembly Line checks casing tier and uses the installed parallel hatch. It includes the [16-part LV–IV and 64-part MAX batches](recipe-parity.md). The Advanced Assembly Line accepts three to fifteen intermediate layers, a terminal output bus and one optical receiver. GregTech's ordered input settings apply. The port uses GregTech item buses, standard parallel and overclock rules.

Computer casings use a static GregTech computer texture in place of the upstream layered renderer. Wireless units use tier-matched hulls. Transfer units have a high-power top face. Their item forms inherit the block models.

### Wireless energy

GT EU follows the connected AE2 grid. Use ME cable or adjacent ME ports. A Quantum Network Bridge can extend the same network across dimensions. Separate subnets have separate EU even for the same owner. Connecting two networks shares their accessible storage, so use a separate subnet when power must stay private. Wireless computation and data hatches still use their own team channels.

#### Migrating an existing factory

Existing block IDs and the controller's saved EU remain in place. Attach ME cable to each storage controller, dynamo hatch, energy hatch and Eye of Harmony. Each machine node requests a channel. The [pack defaults](CONFIGURATION.md) allow unlimited channels and set ME hatch idle draw to 1 AE/t. The receiver cover draws through the exposed AE node on the adjacent block facing the cover. Standalone GT cables attach to the front of an interface. The former dimension repeater is now an ME Energy Monitor. Its old link settings have no effect. Replace interdimensional links with an AE2 bridge.

1. Power the ME network with conventional AE power or put an ME Grid Power Supply on a network with a charged array. Each supply delivers up to 1,024 AE per tick, drawing 1,024 EU/t at pack defaults. Each EU yields GregTech’s `euToFeRatio` times AE2’s `forgeEnergy` in AE, which defaults to 1 AE in this pack. It can draw from a channelled array while the grid boots. Fractional AE stays in its saved buffer. An empty network still needs external startup power.
2. Feed a generator into an ME EU Input Interface or install an ME Dynamo Hatch on a multiblock. The input interface accepts up to 16 A at MAX voltage. The previous interface loss has been removed.
3. Use an ME Energy Hatch on a consuming multiblock or an LV through MAX ME EU Output Interface for GT cables. Choose an output voltage safe for the cable and machine. Outputs can emit 16 A. The staged ingredient audit reaches LV through UEV. The four higher tiers still depend on late-game hatches outside the baseline. Assemble a tier's 2 A ME Energy Hatch with an Engineering Processor to make its output interface.
4. Aim at an owned ME machine for `/gto_grid` or `/gto_grid map`. Empty-hand use of a formed monitor opens the same screen. All three views require a live node, machine ownership or team membership, and permission from every wireless access controller on the grid. The map groups arrays by dimension. A cross marks your position in your dimension. Hover a row to highlight an array and use **Pin** to mark its coordinates in Xaero. Refresh for updated controller balances and total EU transferred into and out of the network over the last 20 ticks. Set port order with `/gto_grid priority <0–4>`. Higher numbers run first, with rotation among equals.

#### Energy storage and dispatch

The **ME Energy Storage Array** is the former wireless EU tower. It buffers EU on its attached ME network. It has no transmission range and does not link grids. In test output, “tower reconnect” means the storage controller rejoining its ME grid after a chunk reload.

For example, one LV storage unit holds 9,216,000 EU and contributes 128 EU/t. One LV transfer unit adds 2,048 EU/t. With suitable glass the pair provides 2,176 EU/t of storage throughput at up to MV. Direct transfers between compatible ports have their own limits.

Build a rectangular tower with an odd width of 3–11 blocks, a depth of 3–11 and a height of 3–20. Put the controller at the centre of the bottom front edge, use tower frames for all other edges and tiered glass for the faces. Fill the interior with storage units, transfer units or air. The lowest glass tier limits which units contribute. Each ordinary storage unit adds capacity and 4 A of throughput at its voltage. Transfer units add throughput. Super units multiply storage or transfer. A tower supplies one tier above its highest effective ordinary unit, up to MAX.

Each tick the ports offer energy from their local buffers. Consumers first take compatible offers, then withdraw any shortfall from storage. Unused offers go into available storage. If storage is full or disconnected, the unaccepted portion stays in the source. A powered pair of interfaces can operate without a storage array. The Eye prepays from storage directly.

Arrays pool storage and throughput by supply tier. Deposits prefer higher tiers. Draws start at the lowest sufficient tier. Each controller retains separate input and output budgets across grid changes within a tick. Charge stays on the controller through an unload, split or invalidation. **Empty the array before breaking its controller.** Neither the dropped controller nor the storage units carry its EU.

`gto_wireless_energy` checks formation, glass limits, charge persistence, active ME nodes, network splits, reconnection and receiver covers. `gto_me_power` checks cold start, lossless direct transfers, metering and priority with adjacent nodes. The dedicated server reopens the same world and checks the array's saved charge with an AE power cell.

## Language files

The texts written for GTOCEuM are YAML files in [`localization/`](../localization/README.md). `scripts/core-port/translations.py` reads them and writes the quest texts and the changed lines of the machine tooltips. `gen_lang.py` merges the others with GTOCore's texts into `localization/gtoceum_core/en_us.json` and `zh_cn.json`, which core's build packs as `assets/gtoceum_core/lang/`. A text in the YAML replaces the one from GTOCore. Run `./dev.ps1 port-lang` after editing the YAML. GTOCore supplies these base texts:
- material names: English from the registry path, as GregTech names its own materials, or the explicit name, and Chinese from the builder call;
- prefix names, fluid key names and tooltips, from GTOCore's `addCNEN` calls;
- item, block, fluid, effect and recipe type names, summary tooltips, death messages and the other keys the core uses, from GTOCore's generated language files.

Rerun it after porting anything with names. GTO's built language file names 76 materials by hand, and the community GTO-Translations repository corrects 317 English names. GTO-Translations is CC BY-NC-SA 4.0; using it would need its own file and attribution.

### Machine tooltips

GTOCore writes its machine tooltips in both languages inside its Java files. `scripts/core-port/port_machines.py` ports the calls, and `port_tooltips.py` moves the wording to `localization/gtoceum_tooltips/`, which core's build packs as `assets/gtoceum_tooltips/lang/`. [Both licenses](../localization/README.md#texts-from-gtocore) apply to it.

- `localization/gto/en_us/tooltips.yaml` and `zh_cn/tooltips.yaml` list each line that this port words differently because its machine works differently. A key without a text leaves the line out. When a ported machine changes, update its lines there and run `./dev.ps1 port-lang`. If you leave out a line or remove an entry, run `./dev.ps1 port-machines` instead. That converter stops when an entry names a line GTOCore no longer has.
- The layout and most general lines, such as laser support, are the core's own MIT code and texts (`api.tooltip`, `gtoceum_core.tip.*`). The two lines on parallels by coil and by glass keep GTOCore's wording and licenses.
- Difficulty settings use the values of this port's machines (`VALUES` in `port_tooltips.py`).
- The space machines are written by hand. They show GTOCore's stories and only the tips that hold for them. The arcade, trading, magic, thermal reactor and ME machines keep texts of their own.

`verify-core gto_machine_tooltips` checks that every line has a text with the right number of values in both languages.

## Verification

Run `.\dev.ps1 build` to publish the local forks to `local/maven` and build core. See [the build workflow](DEVELOPMENT.md#build-the-workspace). Staging skips sources and Javadoc JARs. See [AE2 gameplay and tests](core-ae.md). Gradle extracts the compile-only AE2WTLib API from the staged download cache or fetches the pinned parent JAR from CurseMaven. It verifies the pack hash before extracting the API. Standalone runs retain the native AE2 terminal.

The pack smoke test (`scripts/stage-pack.ps1 -BuildLocalMods` with `JAVA_HOME` set to JDK 25, then `dev.ps1 runGameTestServer "-Pgame_run_root=<runRoot>"` in `core/`) runs the core's GameTests in the full pack. Each step adds GameTests for what it ports. `gtoceum_core:gto_materials` checks that every declared material registers, and checks Desh's properties, element, ingot item and Chinese name. `gtoceum_core:gto_tag_prefixes` checks a catalyst's durability, component parts, copper's curved plate and both language files. `gtoceum_core:gto_material_edits` checks the edits to GregTech's materials.
