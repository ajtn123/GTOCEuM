# GTOCore port

GTOCEuM Core (`core/`, mod ID `gtoceum_core`) rebuilds GTOCore's gameplay on GregTech Modern 8 for NeoForge 26.1.2. It is a GregTech addon: it registers its content through its own `GTRegistrate` and depends on the GregTech Modern GTO Edition fork. [GregTech GTO port plan](forks/gregtech-modern-gto.md)

## References

| Source | Revision | License | Use |
| --- | --- | --- | --- |
| GTOCore-Main | `a5edd56b` (2026-12-02) | Code: PolyForm Noncommercial 1.0.0 since `be76b59c` (2026-10-20), LGPLv3 before | The behavior reference. `original/GTOCore-Main` |
| GTOCore | `3121e23` (2026-08-04) | LGPLv3 | Older public repository. Only for history. `original/GTOCore` |
| GTOLib | Private submodule of GTOCore-Main | Unavailable | GTOCore's own API layer: machine, recipe, quest, wireless, data and annotation APIs, and the material builder. 979 of GTOCore-Main's 1,819 source files import it. Its behavior is rebuilt from how GTOCore uses it, on GregTech Modern 8's APIs. |
| GregTech Odyssey pack | `45d9454` (2026-11-17) | See below | Bundles `gtocore-forge-1.20.1-26.10.5`. |

GTO's license statement: original textures are CC BY-NC-SA 4.0, and quest texts are All Rights Reserved.

## Decisions

- **Licensing:** each file in `core/` states its license in an SPDX header. Files ported from GTOCore-Main keep PolyForm Noncommercial 1.0.0 with GTO's Required Notice, name their source file and revision, and list what was changed. GTOCEuM's own code stays MIT. GTO textures will keep CC BY-NC-SA 4.0 when they are added; none are shipped while the question to GTO is open. The core jar carries `LICENSES/` and `NOTICE-GTO.md`. The pack stays free and open source, as the noncommercial terms require.
- **Namespace:** content registers under `gtoceum_core`, not `gtocore`. GTOCEuM targets fresh worlds.
- **GTOLib:** nothing from it is available. Each GTOLib type GTOCore uses is replaced by GregTech Modern 8's equivalent where one exists, or by a small GTOCEuM type written from GTOCore's usage.
- **Quests:** deferred, decision open. GTO's quest texts cannot be copied without permission.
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
| Rendering | `client/renderer` (halo and cosmic items need Render Blender), shaders, planet renderers | Later, cosmetic |
| Quests | `data/quest`, `common/quest` | Deferred |

## Port order

1. **Foundation.** Done. The core compiles against the GregTech fork from Maven Local, registers as a GregTech addon (`CoreGTAddon`, `CoreRegistration.REGISTRATE`), and carries the licenses. In pack runs GregTech comes from the staged mods folder; standalone runs take it from Maven Local.
2. **Materials.** Mostly done; see [Materials](#materials).
3. **Tag prefixes** behind GTO's flags.
4. **Items and blocks.**
5. **Recipe types and recipes.**
6. **Machines,** by area, each with GameTests.
7. **Worldgen and dimensions.**

## Materials

`scripts/core-port/port_materials.py` converts GTOCore's element, flag and material files into `core/`, and each output file lists the conversions it went through. Rerun it to pick up a newer GTOCore revision, then compare the diff. `CoreMaterialBuilder` replaces GTOLib's `GTOMaterialBuilder` and works on GregTech Modern 8's `MaterialBuilder`. GTOCore's `material(name, cn)...buildAndRegister()` chains become `material(name, cn, b -> b...)`, which GregTech runs when the material registers, as it does for its own materials. Tool types and other registry content in a chain cannot load during mod construction. `scripts/core-port/gen_material_builder.py` regenerates its delegates from GregTech's builder.

Ported:

- All 74 elements, as registrate entries.
- The material flags, plus `NO_ORE_SIFTING` from GTO's GregTech fork.
- The 25 icon sets, without their custom renderers.
- The `LEGEND` and `COSMIC` rarities, as NeoForge enum extensions.
- The three extra fluid storage keys.
- 1,418 materials from `MagicMaterial`, `MaterialA`, `MaterialB`, `MaterialC`, `MaterialSpaceEra` and `MaterialComposite`, under `gtoceum_core`. None share a name with GregTech Modern 8's 657 materials.

Changes from GTOCore:

- GTOLib builder options without a GregTech counterpart are kept in `MaterialExtras`: the Chinese name, temperature, item rarity and glow. Later steps apply them.
- GTOCore's five-argument fluid pipe properties are acid proof, because GTO's GregTech fork has no acid proofing.
- Materials that use GTOLib's vajra tool types make no tools until those tools are ported.

Not ported yet:

| Part | What it does | When |
| --- | --- | --- |
| `GTMaterialExtend` | 357 edits to GregTech's own materials. It also replaces GregTech's Neutronium with Amprosium, so GTOCore's references to Neutronium, such as Hyper Fuel 3's components, mean Amprosium. | With a GregTech fork hook for material edits. Until then, those references use GregTech's Neutronium. |
| `MaterialIgnored` | Item forms that GTOCore leaves out for some materials | Step 3 |
| `MaterialPostInit` | Layered block icon sets, fiber extrusion temperatures and wire voltages | With the recipes that use them |
| `MaterialType` | GTOCore's material classification, from its recipe generator | Step 5 |
| Language files | English names come from the registry path or an explicit name. The Chinese names wait in `MaterialExtras` for data generation. | Before the first playable build |
| Textures and renderers | GTO's icon set textures, halo and cosmic renderers, and shader models | When GTO answers about textures, and with Render Blender |

## Verification

Before building the core, run `publishToMavenLocal` in `mods/gregtech-modern`. Then delete the sources jar it leaves in `build/libs/`, because `scripts/stage-pack.ps1` expects one GregTech jar there.

The pack smoke test (`scripts/stage-pack.ps1 -BuildLocalMods` with `JAVA_HOME` set to JDK 25, then `dev.ps1 runGameTestServer "-Pgame_run_root=<runRoot>"` in `core/`) runs the core's GameTests in the full pack. Each step adds GameTests for what it ports. `gtoceum_core:gto_materials` checks that every declared material registers, and checks Desh's properties, element, ingot item and Chinese name.
