# AE2 add-ons on NeoForge 26.1.2

Keep all three upstream for now. Start with a core adapter for ExtendedAE provider returns. Prioritize testing concurrent crafting on import/export cards before relying on them for multiplayer automation.

The comparison uses [ExtendedAE GTO Edition 83fb205](https://github.com/GregTech-Odyssey/ExtendedAE-GTO-Edition/blob/83fb2057d7ab210dc52b65f181f5dbbdd2e118a5/GTO_CHANGES.md), [AE2 GTO Edition 44532b3](https://github.com/GregTech-Odyssey/Applied-Energistics-2-gto/tree/44532b35bf5542d9c95d0c9d40fa5080bee24f9d/src/main/java) with its bundled terminal and card code, and [GTOCore a5edd56](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5edd56b539405cb840797ec9fd636bc71886342/src/main/java/com/gtocore/data/recipe/ae2/Ae2wtlibRecipes.java). The pack uses ExtendedAE 26.1-1.1.1, AE2WTLib 26.1.3-beta, AE2 Import Export Card 26.1.2-2.3.1 and ME Requester 26.1.2-1.5.2.

## Observed in the pack

[GameTest ae_addons](../core/src/gameTest/java/dev/gtoceum/core/ae/ProgressionTest.java) placed an Extended Pattern Provider block and a cable part. Both exposed `GENERIC_INTERNAL_INV` on their tested face. Neither exposed `AECapabilities.ME_STORAGE`. GTO machines that return products through ME storage need that capability. Try registering the existing `getLogic().getReturnInv()` on both provider types in core. Exposing the whole grid would bypass the return buffer. Test a locked pattern with a full grid, then free space and verify a single delivery and unlock.

The same test queried AE2's maximum upgrade counts. These counts describe installation eligibility. They do not establish that a transfer, permission check or quantum link succeeds.

| Terminal | Import | Export | Quantum Bridge |
| --- | ---: | ---: | ---: |
| AE2 Wireless | 1 | 1 | 0 |
| AE2 Wireless Crafting | 1 | 1 | 1 |
| Wireless Pattern Encoding | 1 | 1 | 1 |
| Wireless Pattern Access | 0 | 0 | 1 |
| Wireless Universal | 1 | 1 | 1 |
| ExtendedAE Wireless Extended Pattern Access | 0 | 0 | 1 |
| ME Requester Wireless Requester | 0 | 0 | 1 |
| Core Wireless Facility Management | 0 | 0 | 0 |

GTO registered the two transfer cards on the ordinary, crafting and Universal terminals. The extra Pattern Encoding support is acceptable. The Facility terminal currently uses AE2's native wireless power and access checks.

## ExtendedAE code comparison

| Area | Finding in 26.1-1.1.1 | Decision |
| --- | --- | --- |
| Precise Export Bus | The non-pulse path simulates extraction and destination capacity and rounds down to whole batches within the operation budget. Redstone pulses request one batch. | Keep the upstream behavior. Check delayed ticks and partial destinations during factory testing. |
| Tag Storage Bus | Importing settings calls the filter setter, which requests an inventory refresh. | Keep upstream. |
| Extended Molecular Assembler | `CraftingThread.acceptJob` fills the grid without proving the result can be crafted. Reload decodes the plan without GTO's explicit mismatch recovery. | Reproduce an invalid job and a saved plan with mismatched inputs. A confirmed stall or stranded inputs would justify a small upstream fix or fork. |
| Large quantities | `ContainerExInterface.openSetAmountMenu` narrows the configured amount to an integer. Dedicated water and cobblestone infinity cells report the integer maximum times their resource unit. GTO uses 2⁶¹ − 1 resource units. | Check editing above 2³¹ − 1. Preserve large values if the affected interface is needed. Handle further infinity resources as pack content. |
| Speed and accounting | GTO ties assembler, inscriber and active formation plane speed to its AE2 tuning and tracks mod and tag bus throughput. Upstream uses its own tuning. | Measure throughput and power before changing balance. |
| Wireless connectors | The target has disconnect and ready callbacks. GTO also refreshes the other end after a one-sided unload and limits event listener lifetime. | Test unload and reload on one end, power changes and dimension switches. |
| Terminals and display | Extended pattern access is available. The old extended crafting terminal IDs have no direct match. GTO also changed connector previews, tag browsing, slot layouts and EMI integration. | Use native JEI and current terminal screens. Check missing crafting workflows before adding another terminal. |

## Wireless terminal integration

GTOCore registered its own wireless 2-in-1, requester and facility pages and their Universal Terminal upgrade and combination recipes. The port has a wired 2-in-1, a standalone wireless Facility terminal and the upstream requester. Map pages through AE2WTLib's API in core, checking existing requester registration first. Avoid duplicating the old page IDs solely for save compatibility.

In the staged API, `WTMenuHost` calls the AE2 host for normal access points. It also tracks a separate quantum link and can return that node through `getActionableNode()`. GTO's old host and crafting restock handler checked wireless policy explicitly. Verify owner revocation, storms, reconnect, page switching, restock and card ticks with an active quantum bridge. These alternate paths need testing before concluding that access can be bypassed. Add a shared hook only if a path misses the policy.

## Import and export cards

Map `ae2insertexportcard:insert_card` to `ae2importexportcard:import_card` and move `export_card` to the same new namespace. The current add-on supports item and fluid movement, exact and fuzzy matching, inversion and a block picker. Check filled and empty containers with mixed item and fluid filters, especially an empty inverted filter. Verify linked-grid access after permission revocation.

The main multiplayer risk is pending craft ownership. GTO's `InsertExportCardTicker` keeps per-terminal state and separate jobs per resource key, with player cleanup. The current `WirelessTerminalItemMixin` stores one pending `Future<ICraftingPlan>` on the shared terminal item instance. A later tick can submit the completed plan using the grid from that tick. This is a code finding. No cross-player transfer or loss was observed.

To reproduce, use two players with the same terminal type on isolated grids. Request different missing craftable items while the first plan is pending. Repeat with two keys on one terminal, then disconnect one player before completion. Check the crafting CPUs, destinations and cancellation state on both grids. If jobs cross or stall, isolate pending work by terminal, grid and resource key and cancel stale plans on unlink or logout. Prefer an upstream fix, with a narrow fork if needed.
