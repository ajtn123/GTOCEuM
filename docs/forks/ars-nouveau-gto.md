# Ars Nouveau GTO Edition port

Rebuild the deliberate gameplay changes of Ars Nouveau GTO Edition against the standalone `26.1.2` branch. Keep the standalone port's Ars Nouveau 5.4.1 behavior by default. This follows the [GregTech Modern GTO Edition port approach](gregtech-modern-gto.md).

## References

| Revision | Use |
| --- | --- |
| GTO Edition 4.12.29 at `dd90ba32`, `1.20` head checked December 10, 2026 | Behavior reference. Compare the [gameplay notes](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/blob/dd90ba32e38db01f43dbb24b045133ef5c090d72/GTO_CHANGES.md) with the commit that introduced each behavior. |
| Upstream Ars Nouveau 4.12.7 at `2c74064b` | GTO's branch point. Differences between this revision and standalone 5.4.1 can come from upstream. |
| Standalone `26.1.2` at `1fe77cd8f`, based on 5.4.1 at `9f77918` | Target APIs, recipes, and behavior. [Standalone port](ars-nouveau.md) |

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
| Large Source jars | `19d44fcd`, `a98ada97`, `7d01ce46` | Keep the 3×3×3 jar, its recipe and 1,080,000 Source per layer. Aligned layers share storage and fill from the bottom. Each column counts once in discovery and can output at most one layer's capacity per transfer. Breaking a middle layer preserves Source by height. Implemented in `24ebb0d79`. Fresh-world and restart checks covered placement, capacity, split storage, and conservation. |
| Flight ritual | `43f3bec8` | Removed the ritual, tablet, recipe, advancement, and guide entry in `e1d32dbef`. The standalone port's data-driven Shady Wizard trade for the tablet was also removed. The GameTest checks that the tablet and recipe are absent and the separate Flight effect still exists, as in GTO. |
| Turret Break drops | `f8fe9f54` | `1ffbbcd53` groups component-identical item drops within stack limits at the central drop block. The game test confirms that three blocks drop one stack for a turret and separate stacks for an ordinary cast. Experience and custom item entities use their existing behavior. |
| Relay and consumer Source discovery | `19d44fcd`, `7d01ce46` | `eb540ccc5` uses the native sided Source capability for links and searches loaded block entities for nearby sources and destinations. Jars have priority and a stacked column exposes the same storage through all its parts. Imbuement chambers can still be supplied through an explicit link. The game test covers a Sourcelink, an imbuement chamber, refunds, and a generic capability on one face of a block. ME network-backed storage still needs integration. |
| Ars Énergistique | `19d44fcd`, `7d01ce46`, `2e46749f` | `1f3ab4870` makes Scribes try ordinary inventories first, then the first reachable ME storage in their 13×5×13 search area. The golem uses `c:budding_blocks` and a conditional recipe for flawed budding Certus quartz. The AE2 GameTest verifies the tag and recipe, chest priority, and withdrawal of one item from a powered ME drive. A separate server run passed without AE2. |
| ME Source devices | `19d44fcd`, `7d01ce46`, `2e46749f` | Source cells, ME jars, Source-to-energy conversion, buses, and P2P remain pending. Preserve player-facing transfer behavior using the target AE2 API in place of GTO's `operationTime` signature. Test partial transfers and suppress same-network double-counting. Create original visuals for the cells where the reference uses separately licensed AE2-derived art. |
| Remote Interact | `dd90ba32` | `d216c87bd` keeps menus valid at loaded remote targets in the same dimension. It normalizes synthetic hits, checks the target against the original block and block entity, and sends the client a temporary chunk snapshot for an untracked block entity. A client test opened a chest 640 blocks away, clicked a slot through the normal packet path, and verified that removing the chest closed the menu and released the snapshot. AE2 terminal and camera-driven casts still need integration verification. |
| Recipe mechanics and pack progression | `19d44fcd` through `dd90ba32` | The Imbuement and Apparatus classes' diff here changes identifier construction. Keep 5.4.1's mechanics. Port GTOCore's machine inputs and pack recipes with GTOCEuM core, using Ars's recipe and Source interfaces. |
| Sync and particle refactors | `19d44fcd`, `f8fe9f54`, `43f3bec8` | Keep the standalone mana sync and particle settings. The mana correction jump, particles persisting after an action ends, and the transparency setting ceasing to apply are side effects of the old fork's optimization. The Sourcelink timing and routing listed above are gameplay rules and are carried over. |
| Save migration | `19d44fcd`, `43f3bec8` | Target fresh 26.1.2 worlds. Old Ars Énergistique IDs and removed Flight tablets from 1.20.1 saves are outside the port. |

## Verification

Build with the installed JDK 25 and the shared Gradle cache. Run the packaged JAR on a fresh dedicated server. Run with and without AE2, using the [pack's exact AE2 pin](../../pack/mods/applied-energistics-2.pw.toml) for integration checks. Run the pack smoke test after the branch is ready to replace Build A Spell.

The `1f3ab4870` checkpoint passed a packaged server smoke test and a powered ME drive GameTest with AE2 `26.1.14-beta` and its required GuideME `26.1.17-beta`. The pack submodule pin stays on the verified standalone branch during GTO Edition development. [GuideME pin](../../pack/mods/guideme.pw.toml)
