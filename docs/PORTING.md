# Porting

GTOCEuM Core (`gtoceum_core`) rebuilds GTOCore's gameplay on GregTech Modern 8. The [core pages](README.md#core) describe the result, this page how it is made.

## Decisions

- **Licenses:** ported files keep GTOCore's license, and everything else is MIT. [Licensing](LICENSING.md#adding-a-file)
- **Namespaces** follow the registration owner. Core uses `gtoceum_core`. Materials and their generated forms can also belong to `gtceu`, `gregtech_chemistry` or `gregtech_mineralogy`.
- **World saves.** Until the first public release, develop Core and the mods against the current save format only. Do not add migrations from earlier builds, aliases for removed registry IDs or readers for obsolete files and tags. Use a fresh development world after an incompatible change. Keep normal saving, reloading, chunk unloading and interrupted machine recovery working. Preserve compatibility with current dependencies and data packs.
- **GTOLib** is private. Use GregTech Modern 8's equivalent, or write a small type from how GTOCore uses it.
- **GregTech** changes only through hooks in [the fork](forks/gregtech-modern.md#rules).
- **Preset:** only GTO's normal difficulty.
- **Quests** are our own, because GTO reserves all rights to its quests. So are any monitor displays, if we ever make some. The [catalogs](pack/quests.md#catalogs) reword texts of GTOCore's tooltips, none of its quests.
- **Art:** none of GTO's textures. Core draws its own.
- **Viewer:** JEI in place of EMI.
- **Convert or write:** use a converter when it saves work, and write the rest by hand.

## References

`scripts/references.toml` lists GTO's projects with the commits that the port follows. Clone each to `local/original/` under its name there. `.\dev.ps1 refs` compares them offline. GTOCore-Main is the reference for behavior. GTO's forks are the reference for changes inside other mods.

| Other source | Followed up to |
| --- | --- |
| GregTech Modern `1.21` | [`cf314e5c0`](https://github.com/GregTechCEu/GregTech-Modern/commit/cf314e5c0) |
| ModularUI `1.21.1` | [`5b2a6c8`](https://github.com/brachy84/ModularUI-Modern/tree/5b2a6c8) |
| Applied Energistics 2 `26.1` | [`4ea851c22`](https://github.com/AppliedEnergistics/Applied-Energistics-2/commit/4ea851c22), 26.1.16-beta |
| Ars Nouveau | [`9f77918`](https://github.com/baileyholl/Ars-Nouveau/tree/9f77918), the [last one with a free license](forks/ars-nouveau.md#asset-terms) |
| Ars Meteorites `1.21.1` | [`9e8daee4`](https://github.com/wanggugu197/Ars-Meteorites/tree/9e8daee4) |
| Better P2P `1.21` | [`c19a420`](https://github.com/LasmGratel/BetterP2P/tree/c19a420) |
| Stellaris | Release 2.0.12 |

## Syncing

1. Fetch the clones in `local/original/` and read the commits since the pinned ones. GTO's commits often have no message, so go by their changes.
2. Sort each change: port it, already right here, does not apply, or not wanted. A change of screens alone is usually not wanted. Unmerged branches of GTO are not followed.
3. Move GTOCore-Main to the new commit, run the converters and read the difference. `.\dev.ps1 port-diff` shows the counts.
4. Port changes inside other mods to our forks.
5. Look for new versions of the pinned mods.
6. Update `references.toml`, the table above and the pages of what changed. Put the list of changes into the commit message.

These differences are intended, so do not undo them in a sync:

- The primordial reconstructor allows ten enchantments and eight sockets. GTOCore's changelog says five and seven, but its code says ten and eight.
- The Analysis and Research Center and its two holders stay. They do something here.
- GregTech Modern 8's World Accelerators, Research Station and Object Holder stay.
- ME Requester, wireless terminals and card add-ons are mods of their own. GTO's AE2 contains them.
- Ars Nouveau and AE2 keep separate fake players.
- Steam hatches hold 128 buckets, but core's large ones keep their size.
- GTO's screens for tag filters, favorites, wireless statistics and machine windows are not ported.
- The Void Transporter, its void and flat worlds and the recipes that only run there are left out.
- The Nether Reactor Core is left out. GTOCore needs it because it stops Nether portals. The pack does not.
- The Ancient Reactor Core is left out. An [issued cell](core/ae2.md#pelara-mirror) leads to the Pelara Mirror. The Boss Summoner has a block of Pulsating Alloy in its place.
- **Sodium** stays at 0.9.2, and **Sodium Extra** at 0.9.5 with it, until Iris has a version for 26.1.2 that newer ones accept.

## Converters

Core's converters read `local/original/GTOCore-Main` and write into `core/` and `localization/`.
The separate [`port-mineralogy`](../scripts/port/mineralogy.py) command reads the LGPL revision
`4c4e354d` directly from the checkout's Git history. It writes only the 36 material declarations in
[OreMaterial.java](../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/OreMaterial.java).
Use `--check` to compare those declarations in memory. Edit the [distribution](core/ores.md) and
[host inventory](../mods/gregtech-mineralogy/src/main/catalog/hosts.json) in Mineralogy itself.
Gradle assembles the four built-in packs and derives the ore block inventory.
This command runs separately from `port-all` so a Core sync leaves the public addon untouched.

Edit chemical materials, equipment and recipe groups in [GregTech Chemistry](../mods/gregtech-chemistry).
[The Chemistry bindings](../scripts/port/chemistry.py) read the addon's declarations, preserve
Core's field names and place the calls in the original progression loader order. The converters
reject renamed or unbound fields, changed machine modes and unmatched recipes in mixed loaders.
Supply pack-only ingredients through [CoreReagents](../core/src/main/java/dev/gtoceum/core/common/recipe/CoreReagents.java)
and progression conditions through [CoreChemistry](../core/src/main/java/dev/gtoceum/core/common/recipe/CoreChemistry.java).
Edit plant layouts and port rules in Chemistry. [CorePlants](../core/src/main/java/dev/gtoceum/core/common/chemistry/CorePlants.java)
connects the pack's controller factories, hardware and licensed structure files. Edit the pack's
[controller costs](../scripts/port/chemical_equipment.py) in the recipe converter. Its ordered item
lists include any reusable controller in the final slot. Keep the process fluids and research in the
source loader. Check the [craft fixture](../core/src/gameTest/java/dev/gtoceum/core/ChemistryCraftTest.java)
when adding a craft. The standalone GT8
recipe fallback stays in the GregTech fork.

In Mineralogy, edit [reservoirs](../mods/gregtech-mineralogy/src/main/resources/reservoirs)
and [lakes](../mods/gregtech-mineralogy/src/main/resources/lakes) directly. A normal port leaves
both addons' catalogs alone.

| Command | Converts |
| --- | --- |
| `port-materials`, `port-items`, `port-blocks`, `port-fluids`, `port-recipe-types` | The definitions of that name |
| `port-space` | Metadata for the Core pack containing the Stellaris planet record |
| `port-machines` | Machine definitions, tooltips, structures and models. It runs core's data generation, so it needs Java. |
| `port-recipes` | Recipes and research |
| `port-ae` | AE2 recipes and research |
| `port-names` | GTOCore's names of the ported content into `localization/gto/<language>/names.json`, then the same as `port-lang` |
| `port-all` | All of these in order |
| `port-lang` | The [YAML texts](../localization/README.md) into language files. It needs no GTOCore checkout. |
| `port-meteorites` | Meteorites, after a full `verify-pack`, because it needs the pack's registries |

- **Never edit a converted file.** Its header names the converter in `scripts/port/`. Rules for single recipes are in `recipe_rewrites.py`.
- What the port does without is left out for a reason in `left_out.py`, and the lists of [machines](generated/left-out-machines.md) and [recipes](generated/left-out-recipes.md) show it. What does not compile is left out too, and the next run tries it again. If it has no reason yet, `check-tools` asks for one: **Missing** if the pack should get it, **Done another way** or **Left out on purpose** if not. It also finds reasons that are no longer needed.
- The same input must give the same output. `scripts/port/outputs/` lists the files that a converter owns, so it can remove old ones.
- `java.py` reads Java source, `javac.py` asks the compiler what is missing. Look there before writing another parser.
- After a run, read `git diff --stat`, then run `check-tools` and the tests of what changed.

### Language files

Texts come from the YAML in `localization/` and from GTOCore's names, which `port-names` and every converter above it save: materials from their builders, prefixes and tooltips from `addCNEN` calls, the rest from its generated language files. A text in the YAML wins. GTO-Translations corrects 317 English names but is not used. It would need a folder of its own.

Machine tooltips are written inside GTOCore's Java files. `port-machines` moves them to `localization/gtoceum_tooltips/`, but only the lines that `BRIEF` in `tooltips.py` lists. GTOCore's stories and details are in the [Machine Catalog](pack/quests.md#catalogs), reworded. When GTOCore changes one of these, update the catalog by hand. `localization/gto/<language>/tooltips.yaml` holds each line that GTOCEuM words differently. After changing a text, `port-lang` is enough. After changing `BRIEF` or removing an entry from the YAML, run `port-machines`. `verify-core gto_machine_tooltips` checks them all.

## Common equivalents

| GTOCore | Here | Example |
| --- | --- | --- |
| GTOLib's `RecipeBuilder` | `GTRecipeBuilder` with `CoreRecipes.id(…)`, saved with `CoreRecipes.output()` | [ComponentRecipes](../core/src/main/java/dev/gtoceum/core/data/recipe/misc/ComponentRecipes.java) |
| A recipe type | `GTRecipeTypeEntry` | [GTORecipeTypes](../core/src/main/java/dev/gtoceum/core/common/data/GTORecipeTypes.java) |
| GTO's machine builder | [`GTOMachineBuilder`](../core/src/main/java/dev/gtoceum/core/api/registry/GTOMachineBuilder.java), [`MultiblockBuilder`](../core/src/main/java/dev/gtoceum/core/api/registry/MultiblockBuilder.java) | [GTOMachines](../core/src/main/java/dev/gtoceum/core/common/data/GTOMachines.java) |
| `MetaMachineBlockEntity` in a constructor | `BlockEntityCreationInfo` | [PatternHatches](../core/src/main/java/dev/gtoceum/core/ae/PatternHatches.java) |
| `@SaveToDisk` | `@SaveField` | [DataCenter](../core/src/main/java/dev/gtoceum/core/common/machine/multiblock/electric/research/DataCenter.java) |
| `getPos()` | `getBlockPos()` | [DiskBay](../core/src/main/java/dev/gtoceum/core/ae/DiskBay.java) |
| A part with an inventory | `ItemPartMachine` | [ItemPartMachine](../core/src/main/java/dev/gtoceum/core/api/machine/part/ItemPartMachine.java) |
| An item or fluid port | NeoForge `ResourceHandler<ItemResource>` or `ResourceHandler<FluidResource>` | [Machine access hatch](../core/src/main/java/dev/gtoceum/core/common/machine/multiblock/part/MachineAccessInterfacePartMachine.java), [steam pump cover](../core/src/main/java/dev/gtoceum/core/common/cover/SteamPumpCover.java) |
| A research requirement | `ResearchNode.require("id")` | [AssemblyLine](../core/src/main/java/dev/gtoceum/core/data/recipe/classified/AssemblyLine.java) |
| An assembly line template | The node's condition. GregTech finds the recipe by its ID. | [ResearchTemplate](../core/src/main/java/dev/gtoceum/core/api/research/ResearchTemplate.java) |
| The inputs of a machine | `getCapabilitiesFlat(…)` | [CrystalScanner](../core/src/main/java/dev/gtoceum/core/api/research/scanning/CrystalScanner.java) |
| Taking from import hatches | `RecipeHelper.matchContents`, then `handleRecipeIO` with `IO.IN`. Draining from outside fails on input tanks. | [DataCenter](../core/src/main/java/dev/gtoceum/core/common/machine/multiblock/electric/research/DataCenter.java) |

Keep a recipe's time, EU/t, chances, conditions and outputs. Look up registry entries only when they are ready. Add a [GameTest](../core/src/gameTest/java/dev/gtoceum/core/) for new behavior.

### Moving items and fluids

Pass the caller’s transaction through every step of a transfer. A simulation closes its transaction without committing.
For a fixed batch, commit only when both ends accepted the full amount. If multiple ports share a stack, keep the
journal on its owner and notify the machine on the outer commit. [ArrayTest](../core/src/gameTest/java/dev/gtoceum/core/ArrayTest.java)
checks that cancelling the outer transaction also undoes a committed inner change.

Use the sided block capability for automation. For ModularUI, give the slot its writable storage or an explicit
`IndexModifier` for menu updates. [ItemPartMachine](../core/src/main/java/dev/gtoceum/core/api/machine/part/ItemPartMachine.java)
uses the underlying inventory so players can take ingredients back from an input port.
