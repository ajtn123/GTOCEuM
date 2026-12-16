# AE2 add-ons on NeoForge 26.1.2

Keep the three upstream JARs. Core now supplies the provider capability, assembler checks, wireless page integration and card job isolation. Each add-on's mixins load through a separate NeoForge `requiredMods` entry. Recheck the method and field names in these mixins when upgrading the pinned add-ons.

The comparison uses [ExtendedAE GTO Edition 83fb205](https://github.com/GregTech-Odyssey/ExtendedAE-GTO-Edition/blob/83fb2057d7ab210dc52b65f181f5dbbdd2e118a5/GTO_CHANGES.md), [AE2 GTO Edition 44532b3](https://github.com/GregTech-Odyssey/Applied-Energistics-2-gto/tree/44532b35bf5542d9c95d0c9d40fa5080bee24f9d/src/main/java) with its bundled terminal and card code, and [GTOCore a5edd56](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5edd56b539405cb840797ec9fd636bc71886342/src/main/java/com/gtocore/data/recipe/ae2/Ae2wtlibRecipes.java). The pack uses ExtendedAE 26.1-1.1.1, AE2WTLib 26.1.3-beta, AE2 Import Export Card 26.1.2-2.3.1 and ME Requester 26.1.2-1.5.2.

## Observed in the pack

Upstream ExtendedAE exposed only `GENERIC_INTERNAL_INV` on the tested faces. [ExtendedProviders](../core/src/main/java/dev/gtoceum/core/ae/ExtendedProviders.java) also exposes `AECapabilities.ME_STORAGE` on the provider block and part. Both capabilities use the same return buffer. [The provider test](../core/src/gameTest/java/dev/gtoceum/core/ae/ProviderReturnTest.java) pushed a locked job, returned eight planks through the block and 1,000 mB of water through the part, and verified that extraction was blocked. With no disk capacity the provider remained locked. Adding a storage component released the lock and delivered both resources exactly once.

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
| Core Wireless Facility Management | 0 | 0 | 1 |

GTO registered the two transfer cards on the ordinary, crafting and Universal terminals. The extra Pattern Encoding support is acceptable. With AE2WTLib installed, the Facility terminal can also install a Quantum Bridge Card. Without it the item uses the native AE2 wireless host.

## ExtendedAE code comparison

| Area | Finding in 26.1-1.1.1 | Decision |
| --- | --- | --- |
| Precise Export Bus | The non-pulse path simulates extraction and destination capacity and rounds down to whole batches within the operation budget. Redstone pulses request one batch. | Keep the upstream behavior. Check delayed ticks and partial destinations during factory testing. |
| Tag Storage Bus | Importing settings calls the filter setter, which requests an inventory refresh. | Keep upstream. |
| Extended Molecular Assembler | The staged add-on accepted four stone for a pattern requiring four planks. A sleeping thread can keep the inputs indefinitely. | [Core](../core/src/main/java/dev/gtoceum/core/mixin/ExtendedAssemblerMixin.java) simulates the pattern on a detached crafting grid before accepting inputs. On reload it resets mismatched plans through the assembler's own return mechanism. [Tests](../core/src/gameTest/java/dev/gtoceum/core/ae/AssemblerTest.java) cover rejection, the next valid push, valid reload and mismatched inputs reaching the output slot. |
| Large quantities | `ContainerExInterface.openSetAmountMenu` narrows the configured amount to an integer. Dedicated water and cobblestone infinity cells report the integer maximum times their resource unit. GTO uses 2⁶¹ − 1 resource units. | Tier II interfaces store 262,144 planks or 16,384,000 mB of water per slot. Higher tiers support larger amounts. The AE2 GTO fork extends the amount editor and checks each long stock request against the bound server menu. Handle further infinity resources as pack content. |
| Speed and accounting | GTO ties assembler, inscriber and active formation plane speed to its AE2 tuning and tracks mod and tag bus throughput. Upstream uses its own tuning. | Measure throughput and power before changing balance. |
| Wireless connectors | The target has disconnect and ready callbacks. GTO also refreshes the other end after a one-sided unload and limits event listener lifetime. | The [dedicated test](../core/src/gameTest/java/dev/gtoceum/core/ae/ConnectorTest.java) transfers 4,096 items per tick across 80 blocks for 20 ticks in each of three runs. The drive disappears after its AE node unloads. Contents survive both reloads. This measures a working transfer rate, not a maximum. Use Quantum Bridges between dimensions. |
| Terminals and display | Extended pattern access is available. The old extended crafting terminal IDs have no direct match. GTO also changed connector previews, tag browsing, slot layouts and EMI integration. | Use native JEI and current terminal screens. Check missing crafting workflows before adding another terminal. |

## Terminals and cable parts

| Feature | How to use it |
| --- | --- |
| [GreyTech™ crafting terminal](portable-cells.md#standard-issue-crafting-terminal) | The workbench milestone grants a portable terminal with a persistent crafting grid. Five removable portable cells supply its storage. |
| Exchange Storage Monitor | Craft an AE2 Storage Monitor between two MV circuits. Set the displayed key, sneak-use to lock, then use with an empty hand to cycle between the last second, minute and hour. Green means a net gain and red means a net loss. The history starts over on load or a key change. |
| Pattern Content Access Terminal | Build at HV. Each of the 32 rows has nine ghost slots. Pick up an item and click a slot to copy its key. Right-click with a filled container to copy its fluid. Click with an empty cursor to clear. The first key in each row replaces other keys of the same type in that row. |
| Tier II–V interface parts | Craft each interface block into a cable part or back. Both forms have 36 slots and [the same stock limits](core-ae.md). These replace ExtendedAE’s Extended and Oversize interfaces and the upgrade item. The Vacuum Interface now takes a tier II block. |

The survival graph finds routes to the monitor, pattern terminal, tier II–IV parts and Vacuum Interface. Tier V still needs a UEV circuit. The graph reaches it with the deferred magic inputs supplied.

The pattern terminal changes the inputs advertised by AE2 pattern providers and GregTech pattern buffers on the same active grid. It leaves the encoded items intact. A crafting substitution must match the original recipe and output. For processing patterns, choose interchangeable inputs yourself. The terminal cannot verify what an external machine accepts. Remove the rule or disconnect the terminal to restore the original inputs.

Keep [Better P2P](forks/better-p2p.md) in its optional test profile. The default pack uses infinite channels and its core transfer routes work without the tunnel management card. Revisit default inclusion if multiplayer testing shows a need for the extra linking and renaming tools.

## Linked networks

[QuantumRouteTest](../core/src/gameTest/java/dev/gtoceum/core/ae/QuantumRouteTest.java) runs in the disposable dedicated world. It supplies the construction materials and charges ordinary dense energy cells. The test processes 256,000 cobblestone in a Matter Condenser, runs AE2's explosion transformation with an Ender Pearl and puts one result in each of two physical bridges. A remote ME input supplies the full 32,768 EU for an Overworld–Nether trip. Changing access on the Nether side cancels the selected trip. Removing and replacing a singularity splits and rejoins the grid. The route must also reconnect after a server restart.

[ME teleportation](transportation.md#me-teleportation) checks all wireless access controllers on the joined grid as well as endpoint team ownership. Revocation during charging cancels the trip and leaves any stored EU at the source.

## Wireless terminal integration

Install both Pattern Encoding and Pattern Access in a Universal Terminal to get the 2-in-1 controls. The encoder supports provider selection, delivery, batch delivery and deficit orders. Use ⇄ to move between pages. This reuses the native wireless pages and their saved pattern data. The wired 2-in-1 remains available. ME Requester and ExtendedAE already supply their own wireless pages.

[WirelessPages](../core/src/main/java/dev/gtoceum/core/ae/WirelessPages.java) registers Facility Management with AE2WTLib. Upgrade an existing Universal Terminal or combine the Facility terminal with Crafting, Pattern Encoding, Pattern Access, Extended Pattern Access or Requester. The six [recipes](../core/src/main/resources/ae_progression/data/gtoceum_core/recipe/wireless) check their add-on dependencies. The frozen view belongs to the stack. Use ⇄ in Facility Management to cycle to another installed page.

AE2WTLib resolves quantum bridges separately from normal access points. [Core](../core/src/main/java/dev/gtoceum/core/mixin/WirelessPageMixin.java) checks the quantum grid against AE2's wireless access event and resolves retained storage references through the current connection. [The quantum test](../core/src/gameTest/java/dev/gtoceum/core/ae/WirelessPageTest.java) uses an actual powered bridge, an entangled pair, a disk and an owner controller with no access point. It verifies a deposit, denial after ownership changes, blocked extraction through a previously obtained storage reference, and recovery after ownership is restored. Curios-equipped terminals and solar storms still need separate checks.

## Import and export cards

Map `ae2insertexportcard:insert_card` to `ae2importexportcard:import_card` and move `export_card` to the same new namespace. The current add-on supports item and fluid movement, exact and fuzzy matching, inversion and a block picker. [TerminalTransferTest](../core/src/gameTest/java/dev/gtoceum/core/ae/TerminalTransferTest.java) uses the installed card and the wireless terminal inventory tick. It imports eight iron ingots and 1,000 mB of water into separate cells, leaves an empty bucket and ignores gold. Denying access blocks automatic restocking. Restoring access returns all eight ingots and fills the bucket without leaving duplicate resources on disk. The filter checks cover exact and fuzzy matching, inversion and the empty inverted filter. Export slots refer to specific filter positions.

The staged add-on kept one pending crafting calculation on the shared terminal item. [CardCraftingTest](../core/src/gameTest/java/dev/gtoceum/core/ae/CardCraftingTest.java) called its actual request method with controlled grid services and futures. Grid A finished an iron plan between ticks. When grid B requested gold, the unmodified code submitted the iron plan to grid B. This reproduced wrong-grid submission. The test did not simulate real CPU execution or establish item loss.

[ExportCardMixin](../core/src/main/java/dev/gtoceum/core/mixin/ExportCardMixin.java) redirects pending-job reads and writes to [CardJobs](../core/src/main/java/dev/gtoceum/core/ae/CardJobs.java). Each server tick binds the terminal stack, owner and grid. Each resource has its own pending request. Changes to quantity, owner or grid invalidate stale work. Logout and server shutdown clear pending jobs. Unused requests expire after 600 ticks, checked every 100 ticks. Tests cover two grids, multiple keys, two terminals on one grid, relinking through the add-on's tick method and logout cleanup. A live two-player factory is still useful for testing latency and disconnects.
