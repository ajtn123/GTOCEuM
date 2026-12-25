# Ars Nouveau GTO Edition port

Rebuild the deliberate gameplay changes of Ars Nouveau GTO Edition against the standalone `26.1.2` branch. Keep the standalone port's Ars Nouveau 5.4.1 behavior by default. This follows the [GregTech Modern GTO Edition port approach](gregtech-modern-gto.md).

The packaged client merges Lucene service descriptors from the core and sandbox libraries. Both postings formats must survive shading or the guidebook index cannot open. The client now closes the previous reader and rebuilds the localized index in memory. From Ars Nouveau 5.14.0 it also takes the Chinese, Japanese and Korean search fields. Just Enough Characters 5 adds pinyin search to them and cannot load the guidebook without them. The two-client test checks the index on data reload and searches the guide again on reconnect. This change leaves Source and mana progression unchanged.

## References

| Revision | Use |
| --- | --- |
| [GTO Edition 4.12.33 at `93dce87b9`](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/tree/93dce87b9) | Current `1.20` behavior reference and GTOCore-Main dependency. |
| [GTO Edition 4.12.30 at `afc394de5`](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/tree/afc394de5) | Source of the fake player lifecycle fix. |
| GTO Edition 4.12.29 at `dd90ba32e38db01f43dbb24b045133ef5c090d72` | Previous reference on the `1.20` branch, verified against the Git remote on December 10, 2026. This is the original behavior reference. [Pinned commit](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/commit/dd90ba32e38db01f43dbb24b045133ef5c090d72) · [Gameplay notes](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/blob/dd90ba32e38db01f43dbb24b045133ef5c090d72/GTO_CHANGES.md) |
| Upstream Ars Nouveau 4.12.7 at `2c74064b` | GTO's branch point. Differences between this revision and standalone 5.4.1 can come from upstream. |
| Standalone `26.1.2` at `2ce779fce`, based on 5.4.1 at `9f77918` | Target APIs, recipes, behavior, and shared data generation. [Standalone port](ars-nouveau.md) |
| GTO Edition checkpoint at `f33a3c902027c8ece59b90b6dc1288f9774e827f` | Its Git tree matches the tested `88e09490b` revision byte for byte. [Published port commit](https://github.com/ajtn123/Ars-Nouveau/commit/f33a3c902027c8ece59b90b6dc1288f9774e827f) |
| Staged `26.1.2-gto` at `5aaa921eb` | Incorporates the fake player lifecycle fix from `afc394de5` using the local Ars profile and NeoForge lifecycle events. See the [sync record](../UPSTREAM.md). |

## Asset sources

| Assets | Provenance |
| --- | --- |
| Base Ars Nouveau art | Inherited from the standalone port, which uses the pre-license-change Ars Nouveau 5.4.1 revision `9f77918`. [Standalone asset notes](ars-nouveau.md#asset-terms) |
| Large Source jar | The [pack fork](../../mods/ars-nouveau/tools/large-source-jar.mjs) draws the compass lid, glass and fittings and builds the blockstate and models. The inventory and Laureril models share the same proportions. GregTech Odyssey supplied the gameplay reference. |
| AE2 Source devices | The port draws its own 17 PNGs for the ME jar, converters, cells, housing, and tunnels. The cable converter and P2P model definitions resolve shared geometry and textures through the installed AE2 mod's `ae2:` resources. Ars Énergistique supplied the gameplay reference. [Ars Énergistique](https://github.com/62832/ArsEnergistique) · [Pack's AE2 pin](../../pack/mods/applied-energistics-2.pw.toml) |

## Approach

- Compare the GTO commit with its parent and check the behavior against standalone 5.4.1. Carry over deliberate changes players can observe, including progression removals and documented changes in timing. Preserve upstream additions and fixes.
- Use Minecraft 26.1.2 and NeoForge's transfer, networking, and rendering APIs. Keep private scheduling, synchronization, and rendering libraries out of the dependency graph.
- Keep Ars-owned mechanics in Ars and pack progression and machine recipes in GTOCEuM core. Use small integration hooks where the core or an optional mod needs them.
- Record each decision with its source commit, its expected behavior, and the verification. Use one behavior per commit or short series. Verify recipes and registries as well as mechanics, since a removed item can still be referenced by data.

## Behavior decisions

| Area | Source | Decision and verification |
| --- | --- | --- |
| Sourcelink routing and cadence | `19d44fcd`, `7d01ce46` | Port nearest eligible Agronomic and Vitalic Sourcelinks and immediate registration. Volcanic fuel is taken every 80 ticks at the same Source yield per fuel. Implemented in `20ca9010f`. |
| Splitter and mining tags | `19d44fcd`, `6b768be5` | Split the transfer rate among outputs. Carry over the deliberate axe, pickaxe and machine tags, with the common Archwood log tag under `c` in 26.1. Implemented in `20ca9010f`. |
| Source transfer accounting | `7d01ce46` | Preserve 64-bit Source counts, debit the sender first, and refund unaccepted Source. The capability-based transfer was implemented in `e2956b550`. Recheck refunds and accurate acceptance when adding AE2 network-backed containers. |
| Large Source jars | `19d44fcd`, `a98ada97`, `7d01ce46` | Keep the 3×3×3 jar, its recipe and 1,080,000 Source per layer. Aligned layers share storage and fill from the bottom. Each column counts once in discovery and can output at most one layer's capacity per transfer. Breaking a middle layer preserves Source by height. Implemented in `24ebb0d79`. Fresh-world and restart checks covered placement, capacity, split storage, and conservation. Both jar blocks let a subclass set its capacity, which core uses for its [Laureril jars](../magic-progression.md#larger-pools-and-jars). |
| Ritual of Flight | `43f3bec8`, `0961f951a` | Kept as in Ars Nouveau 5.4.1. GTO removed the ritual and brought it back on December 21, 2026, and the fork followed both times. GTO also fixed its Flight effect, which stayed after milk. Here the effect is an attribute, so it ends with the effect. |
| Shared fake player | `0961f951a` | Turrets cast through one fake player. Place Block, Exchange, Interact, Cut and Break now empty its hand and inventory, also when a spell fails. Before that, the next spell could use or duplicate the items. |
| Portals | `b88bf1547` | A portal without a stored rotation keeps the direction the traveller looks in. A rider or a removed entity is not teleported. |
| Turret Break drops | `f8fe9f54` | `1ffbbcd53` groups component-identical item drops within stack limits at the central drop block. The game test confirms that three blocks drop one stack for a turret and separate stacks for an ordinary cast. Experience and custom item entities use their existing behavior. |
| Relay and consumer Source discovery | `19d44fcd`, `7d01ce46` | `eb540ccc5` uses the native sided Source capability and searches loaded block entities. Jars have priority, and all parts of a stacked column expose the same storage. Imbuement chambers can still be supplied through an explicit link. `dd1f0a32a` identifies ME Source storage by grid so a nearby search counts multiple jars on the same network once. |
| Ars Énergistique | `19d44fcd`, `7d01ce46`, `2e46749f` | `1f3ab4870` makes Scribes try ordinary inventories first, then the first reachable ME storage in their 13×5×13 search area. The golem uses `c:budding_blocks` and a conditional recipe for flawed budding Certus quartz. The AE2 GameTest verifies the tag and recipe, chest priority, and withdrawal of one item from a powered ME drive. A separate server run passed without AE2. |
| ME Source devices | `19d44fcd`, `7d01ce46`, `2e46749f` | `dd1f0a32a` adds the storage and portable cell tiers, creative cell, ME jars, block and cable Source-to-energy converters, interface access, import, export and storage buses, and both P2P tunnels. The cell layout keeps GTO's usable capacity and reserves a header byte for AE2. Converters default to 16 AE per Source and Source tunnel buffers to 1,000, configured in `ars_nouveau-ae2.toml`. Spell tunnels choose an active output in the cast's dimension. Buses settle the amount actually transferred and ignore same-grid ME jar loops. `f52b41288` emits optional pickaxe tags for the ME blocks. `a62ab9c9c` puts the installed tunnel models' sprites in the block atlas and fixes the duplicate English key. |
| Remote Interact | `dd90ba32` | `d216c87bd` keeps menus valid at loaded remote targets in the same dimension, preserves genuine impact positions, and sends a temporary chunk snapshot for an untracked block entity. Client tests used a chest and an ME terminal 640 blocks away, then verified that target removal closed the menu and released the snapshot. |
| Recipe mechanics and pack progression | `19d44fcd` through `dd90ba32` | The Imbuement and Apparatus classes' diff here changes identifier construction. Keep 5.4.1's mechanics. Port GTOCore's machine inputs and pack recipes with GTOCEuM core, using Ars's recipe and Source interfaces. |
| Paths of Starbuncles and Amethyst Golems | None, [license](ars-nouveau.md#asset-terms) | `493443bbc` replaces the MineColonies code with the game's own ground navigation. Trips take about as long. Summons now use roads beside their way, vines, drops of three blocks and long detours. A closed fence gate is a wall. Before, a Starbuncle passed through it after about 30 seconds. |
| Sync and particle refactors | `19d44fcd`, `f8fe9f54`, `43f3bec8` | Keep the standalone mana sync and particle settings. The mana correction jump, particles persisting after an action ends, and the transparency setting ceasing to apply are side effects of the old fork's optimization. The Sourcelink timing and routing listed above are gameplay rules and are carried over. |
| Save migration | `19d44fcd`, `43f3bec8` | Target fresh 26.1.2 worlds. Old Ars Énergistique IDs from 1.20.1 saves are outside the port. |

## Verification

Build with the installed JDK 25 and the shared Gradle cache. Run the packaged JAR on a fresh dedicated server. Run with and without AE2, using the [pack's exact AE2 pin](../../pack/mods/applied-energistics-2.pw.toml) for integration checks. The development pack stages the GTO Edition JAR through the [local build list](../../scripts/local-mods.json).

The `a62ab9c9c` checkpoint was tested with AE2 `26.1.14-beta` and GuideME `26.1.17-beta`. GameTests checked a powered ME drive, storage capacity and simulation, deduplicated ME jars, Source-to-AE conversion, actual acceptance on bus transfers, and linked Source and spell P2P endpoints. The client opened an untracked ME terminal containing Source. [GuideME pin](../../pack/mods/guideme.pw.toml)

`f33a3c902` keeps the large Source jar recipe, mining tag, and English strings reproducible through Ars's data generator. The machine tag is authored alongside the other checked-in AE2 data.

`.\gradlew.bat runGameTestServer` in the fork sends Starbuncles and Amethyst Golems through 20 courses in about half a minute, without the game's client.

The port implements the documented gameplay covered here for fresh worlds. The dedicated server, data generator, automated AE2 gameplay checks, and fresh full-pack client world passed. The checks cover representative mechanics and integrations. The pack-wide diagnostics are tracked in the [integration notes](../mod-integration.md#open-integration-checks).
