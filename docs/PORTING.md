# Porting lookup

The behavior reference is `local/original/GTOCore-Main`. GTOLib is private. See [the port plan](core-port.md) for versions and decisions.

## Common equivalents

| Source concept | Local equivalent | Example |
| --- | --- | --- |
| GTOLib `RecipeBuilder` | `GTRecipeBuilder`, `CoreRecipes.id(...)` and `save(CoreRecipes.output())` | [ComponentRecipes.java](../core/src/main/java/dev/gtoceum/core/data/recipe/misc/ComponentRecipes.java) |
| Registered recipe type | `GTRecipeTypeEntry` | [GTORecipeTypes.java](../core/src/main/java/dev/gtoceum/core/common/data/GTORecipeTypes.java) |
| GTO machine builder | `GTOMachineBuilder` | [GTOMachineBuilder.java](../core/src/main/java/dev/gtoceum/core/api/registry/GTOMachineBuilder.java) |
| Multiblock registration helpers | `MultiblockBuilder` | [MultiblockBuilder.java](../core/src/main/java/dev/gtoceum/core/api/registry/MultiblockBuilder.java) |
| `MetaMachineBlockEntity` constructor argument | `BlockEntityCreationInfo` | [PatternHatches.java](../core/src/main/java/dev/gtoceum/core/ae/PatternHatches.java) |
| `@SaveToDisk` | `@SaveField` | [DataCenter.java](../core/src/main/java/dev/gtoceum/core/common/machine/multiblock/electric/research/DataCenter.java) |
| Machine `getPos()` | `getBlockPos()` | [DiskBay.java](../core/src/main/java/dev/gtoceum/core/ae/DiskBay.java) |
| Filtered part inventory | `ItemPartMachine` | [ItemPartMachine.java](../core/src/main/java/dev/gtoceum/core/api/machine/part/ItemPartMachine.java) |
| Research dependency lookup | `ResearchNode.require("id")` | [AssemblyLine.java](../core/src/main/java/dev/gtoceum/core/data/recipe/classified/AssemblyLine.java) |
| Assembly line templates | Add the node condition and save through `CoreRecipes.output()`. GregTech indexes the full recipe ID on the tier's data carrier. | [ResearchTemplate.java](../core/src/main/java/dev/gtoceum/core/api/research/ResearchTemplate.java) |
| Recipe input capability enumeration | `getCapabilitiesFlat(...)` | [CrystalScanner.java](../core/src/main/java/dev/gtoceum/core/api/research/scanning/CrystalScanner.java) |
| Consume from import hatches | `RecipeHelper.matchContents` then `RecipeHelper.handleRecipeIO` with `IO.IN`. External drain fails on input-only tanks. | [DataCenter.refill](../core/src/main/java/dev/gtoceum/core/common/machine/multiblock/electric/research/DataCenter.java) |

## Porting notes

- Confirm signatures in the pinned GregTech Modern GTO fork and this checkout. APIs can be fork-specific.
- Keep recipe IDs, tags, models, language keys and tests in the `gtoceum_core` namespace. GregTech-generated material forms generally remain under `gtceu`.
- Preserve recipe duration, EU/t, chances, conditions and output behavior when switching builders.
- Use `BlockEntityCreationInfo` for machine construction inputs and `@SaveField` for machine state that must persist. Resolve registry entries at the lifecycle point where they are available.
- For input hatches, follow the established `RecipeHelper.matchContents` and `handleRecipeIO` flow. Check item and fluid capabilities with `getCapabilitiesFlat` where relevant.
- Add focused GameTests for gameplay behavior. Examples live in [core GameTests](../core/src/gameTest/java/dev/gtoceum/core/).

## Converter scripts

Scripts live in `scripts/core-port/`. Check `java_source.py`, `java_structure.py` and `mbs.py` before extending parsing. Keep output deterministic, document conversions and compare generated diffs with the pinned original. Keep hand-maintained behavior out of generated files. Run the structural checks after changing parser behavior.

## Licensing

GTOCore-Main code at the referenced revision is PolyForm Noncommercial 1.0.0. Ported files need source path and revision, GTO Required Notice, SPDX identifier and a brief change note. GTOCEuM-authored code remains MIT. GTOCore's texts and textures are CC BY-NC-SA 4.0. Its quest data and monitor system are All Rights Reserved and stay out of this repository. GTOCore's wording follows [both licenses](../localization/README.md#licensing) and belongs in `localization/gto/`. Update `core/NOTICE-GTO.md` and preserve license texts in the distributed jar. Keep code from distinct licenses in separate files, and do not copy PolyForm code into the LGPL forks, such as GregTech Modern. See [core port licensing](core-port.md#decisions) and [what replaces GTO's libraries](forks/gregtech-modern-gto.md#dependencies).
