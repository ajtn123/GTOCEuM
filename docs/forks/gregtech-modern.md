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

The `26.1.2` branch compiles, generates its data, and runs. 71 commits sit on top of `d49b4309`, from `c4fff042` (build targets) to `91e8efce`. The last two port upstream `1.21` fixes made after the base (`7b16bf3a`, `7cc39c93`). Access transformers are validated again.

| Check | Result |
| --- | --- |
| Data generation | `runData` runs, and the generated resources are committed. |
| Dedicated server | Starts and loads a world with all 39,965 recipes. The circuit tags for UEV to MAX are generated empty, because 26.1 rejects a recipe that names a missing tag. GT has no circuits for those tiers, so their recipes load but cannot be crafted, as before 26.1. |
| Client | Opens a world. Machines, their ModularUI screens, the schema page, covers, pipes, and machine items render, also under Sodium 0.9.2. |
| Bloom | Screenshots match upstream at `d49b4309` (1.21.1), for both bloom types, with and without Sodium. They differ by about 2 levels on average. |
| GameTests | `runGameTestServer` passes all 178 required tests. |

| Integration | State |
| --- | --- |
| JEI, Jade, AE2, Curios, KubeJS 8, CC: Tweaked | Ported. The JEI multiblock preview renders, parts list included. |
| Xaero's Minimap and World Map | Ported. Ore veins show as map icons with tooltips. |
| ModernFix | Ported. |
| FTB Library, Teams, and Quests | Compiled against 26.1.2. |
| EMI and Embeddium | Removed. They are not in the pack. |
| Create, Sable, JourneyMap, FTB Chunks, Argonauts, Heracles | Excluded from compilation in `build.gradle`, so they can be re-enabled later. None is in the pack. |
| Sodium and Iris | Bloom faces are copied from Sodium's chunk meshing. GT's custom chunk passes are excluded: after the bloom port they only served the Sodium face layer pass. Normal machine and pipe rendering matches vanilla under Sodium. Machine overlays render without z-fighting under Sodium, near and at 16 blocks. Bloom is off while an Iris shader pack is in use, as before 26.1. GT's pipelines are assigned to Iris programs through its API, so Iris logs no missing programs for them. |

## 26.1 behavior notes

- Bloom draws GT's own per-section meshes of the faces with bloom. They are collected while sections compile, from vanilla's `SectionCompiler` or Sodium's chunk meshing, because 26.1 has a fixed set of chunk layers. The `client.bloom.safe_mode` option is removed.
- With Sodium, bloom faces keep their transparent texels, as GT's old Sodium chunk pass did. Without Sodium they are discarded, as the old safe mode did. Bordered lamps glow more with Sodium, as before.
- `BloomPostChain` runs the old `bloom_unity` and `bloom_unreal` passes as 1.21.1 ran them: unblended, each output cleared first. The unity down-sampling passes draw nothing, because their program never set `ProjMat`. That is kept so unity bloom looks the same.
- 26.1 no longer passes the changed neighbor's position to `neighborChanged`. `NeighborUpdateSource` records it, so pipes recheck only the changed side.
- GT saved data moved to `data/gtceu/<name>.dat` in each dimension folder. Data from an upgraded world is read from its old path and saved at the new one.
- Vanilla containers expose copies of their stacks through NeoForge's resource handlers. Spoilage wraps them as modifiable handlers, so items in chests still spoil.
- The GameTests keep their pre-26.1 positions, one block below the structure. The registration in `gametest/framework` replaces NeoForge's removed `@GameTestHolder` support. The 26.1 test area is enclosed in barriers, floor included.
- KubeJS 8 has no recipe stages, and 26.1 has no mipped-cutout layer.

## Remaining work

| Work | Scope |
| --- | --- |
| GTO changes | Rebuild the GTO edition's gameplay on `26.1.2-gto`. [Port plan](gregtech-modern-gto.md) |

## Local build

Use JDK 25. Gradle 9.2.1, ModDevGradle 2.0.149, and Lombok 1.18.42 come from the build. `mavenLocal()` resolves first, so publish ModularUI before compiling. Registrate `MC26.1-1.5.7` comes from Registrate's own Maven, `maven.gegy.dev/releases`; it is built from `26.1/dev` at `dcc30fa`. [Registrate source](https://github.com/tterrag1098/Registrate/tree/dcc30fa)

1. ModularUI: run `gradlew.bat publishToMavenLocal` in `mods/modularui`. [ModularUI port](modularui.md)
2. GregTech Modern: run `gradlew.bat compileJava` in `mods/gregtech-modern`. `runGameTestServer` runs the GameTests, and `runData` regenerates `src/generated/resources`.
3. Pack: `scripts/stage-pack.ps1 -BuildLocalMods` builds the GregTech Modern JAR and stages it with the pinned mods. LDLib2 and Configuration come from the pack. [Pack smoke test](../../README.md#pack-smoke-test)

## License and asset terms

GregTech Modern uses LGPLv3. Registrate uses MPL-2.0 and is embedded through jarJar, so distributed JARs keep its license notice. Some textures come from Gregtech: Refreshed, ZedTech, GregTech: New Horizons, IMPACT, TecTech, GregTech++, and Crops++. Check their terms before distributing builds. Upstream's `fix-asset-license` branch (`77a1b9e0`, October 2024) is already contained in the base and adds no notices. [Credited works](https://github.com/GregTechCEu/GregTech-Modern/blob/d49b4309aeb87ff006339cc473d517c5c2b0ceb8/README.md#credited-works) · [Registrate license](https://github.com/tterrag1098/Registrate/blob/dcc30fa/LICENSE)
