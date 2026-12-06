# GregTech Modern source port

Target Minecraft 26.1.2, NeoForge 26.1.2.130, and Java 25. The submodule in `mods/gregtech-modern` tracks the fork's `26.1.2` branch, which starts from upstream `1.21` at `d49b4309` (GregTech Modern 8.0.0, Minecraft 1.21.1). GTO's changes are replayed afterwards on a separate `26.1.2-gto` branch. None of this work goes back upstream. [Fork branch](https://github.com/ajtn123/GregTech-Modern/tree/26.1.2) · [Upstream base](https://github.com/GregTechCEu/GregTech-Modern/tree/d49b4309aeb87ff006339cc473d517c5c2b0ceb8)

## Base decision

| Option | Finding |
| --- | --- |
| Port the GTO fork directly | The GTO fork (`gto`, 26.11.29) branched from upstream at `5c18ed93` (GregTech Modern 1.7.0, July 2025) and carries 581 commits. It depends on LDLib1, GTO's DataSyncLib (410 imports), and `com.gto.registrate` (257 imports). Upstream has also changed 1,555 of the 1,769 files GTO modified or deleted. |
| Port upstream 8.0 (chosen) | GregTech Modern 8.0 replaced LDLib with ModularUI, which is already ported. [ModularUI port](modularui.md) |
| Upstream `26.1` branch | Misnamed. It is still Minecraft 1.21.1 at `9bd36746` (April 2026). |

GTOCore needs a rewrite against GregTech Modern 8. Of its files, 1,224 import GTO's GregTech Modern API, 278 use LDLib1, and 967 use the non-public GTOLib.

## Status

The `26.1.2` branch builds its dependencies, and the mechanical renames are done. It does not compile yet.

| Commit | Change |
| --- | --- |
| `c4fff042` | Targets 26.1.2 with JEI 29.54.0.123, AE2 26.1.14-beta, KubeJS 26.1.2-8.0.8 with Rhino 2101.2.8-build.91, Curios 15.0.0+26.1.2, Jade 26.1.12, FTB Library, Teams, Quests, and Chunks, Xaero's maps, and CC: Tweaked 1.120.0. Configuration is no longer embedded because the pack ships it. |
| `3b788157` | Renames `ResourceLocation` to `Identifier`, `GuiGraphics` to `GuiGraphicsExtractor`, `ClickType` to `ContainerInput`, moves the `RenderType` package and `Util`, and switches the vanilla nullness annotations to JSpecify `@NullMarked`. |

Integrations without a 26.1.2 release are excluded from compilation in `build.gradle` rather than deleted, so they can be re-enabled later. They are Create, Sable, Embeddium, ModernFix, Sodium, EMI, and JourneyMap, plus their mixins, `ArgonautsOwner`, and `HeraclesQuestCondition`. The pack ships Sodium 0.9.2, and GregTech Modern declared Sodium below 0.9. Access transformer validation is off until the targets removed in 26.1 are fixed.

## Port order

| Work | Scope |
| --- | --- |
| Small API moves | `InteractionResult`, `ValueInput` and `ValueOutput` persistence, client and loader accessors, registry tag lookups, recipe access through `ServerLevel.recipeAccess()`, game rules, and block and item property IDs. |
| Recipes and KubeJS | `api/recipe`, `data/recipe`, and `integration/kjs`. |
| Items and armor | The equipment and armor material rework. |
| Machines, covers, and screens | The sync system and the ModularUI screens. |
| Datagen | Vanilla 26.1 model generators and Registrate 26.1 providers replace the NeoForge model builders. |
| Client models and rendering | Machine, pipe, and facade models move to `BlockStateModel` and quad collections. Also bloom and particles. This is the largest and riskiest part. |
| Integrations | Jade, AE2, maps, JEI, and CC: Tweaked. |
| Tests and load checks | `gradlew test` boots the mod in NeoForge, then `runGameTestServer`. |

## Local build

Use JDK 25. Gradle 9.2.1, ModDevGradle 2.0.149, and Lombok 1.18.42 come from the build. `mavenLocal()` resolves first, so publish the two source-built dependencies before compiling:

1. Registrate: no 26.1 artifact is published. Clone `tterrag1098/Registrate`, check out `26.1/dev` at `dcc30fa`, and run `gradlew.bat publishToMavenLocal`. The version comes from `git describe`, so set `registrate` in `gradle/forge.versions.toml` to the version that appears under `~/.m2/repository/com/tterrag/registrate/Registrate/`. [Registrate source](https://github.com/tterrag1098/Registrate/tree/dcc30fa)
2. ModularUI: run `gradlew.bat publishToMavenLocal` in `mods/modularui`. [ModularUI port](modularui.md)
3. GregTech Modern: run `gradlew.bat compileJava` in `mods/gregtech-modern`.

## License and asset terms

GregTech Modern uses LGPLv3. Registrate uses MPL-2.0 and is embedded through jarJar, so distributed JARs keep its license notice. Some textures come from Gregtech: Refreshed, ZedTech, GregTech: New Horizons, IMPACT, TecTech, GregTech++, and Crops++. Check their terms before distributing builds. Upstream's `fix-asset-license` branch (`77a1b9e0`, October 2024) is already contained in the base and adds no notices. [Credited works](https://github.com/GregTechCEu/GregTech-Modern/blob/d49b4309aeb87ff006339cc473d517c5c2b0ceb8/README.md#credited-works) · [Registrate license](https://github.com/tterrag1098/Registrate/blob/dcc30fa/LICENSE)
