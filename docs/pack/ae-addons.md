# AE2 add-ons

The pack uses the published ExtendedAE, AE2WTLib, AE2 Import Export Card and ME Requester. Core adds what GTO changed in its own fork of ExtendedAE. Its mixins for each add-on only load with that mod. **Check their method and field names when you update a pin.** Tests: `ae_addons`, `ae_restock`, `ae_quantum`, `ae_assembler`, `ae_routing`. The main [AE2 page](../core/ae2.md) covers core's own machines.

## What core changes

| Area | Behavior |
| --- | --- |
| Pattern providers | [ExtendedProviders](../../core/src/main/java/dev/gtoceum/core/ae/ExtendedProviders.java) lets machines return products of any kind to ExtendedAE's providers. A full network keeps the provider locked until there is room. |
| Extended Molecular Assembler | It accepted wrong ingredients and could keep them forever. [ExtendedAssemblerMixin](../../core/src/main/java/dev/gtoceum/core/mixin/ExtendedAssemblerMixin.java) checks the recipe first and returns what does not fit. |
| Export card | It kept one waiting craft per terminal, so a craft for one network could start in another. [ExportCardMixin](../../core/src/main/java/dev/gtoceum/core/mixin/ExportCardMixin.java) keeps the jobs apart by terminal, owner and network and does not order twice while a machine waits. |
| Wireless pages | [WirelessPageMixin](../../core/src/main/java/dev/gtoceum/core/mixin/WirelessPageMixin.java) checks permission and solar storms on links through a quantum bridge too. |
| Amounts | Tier II to V interfaces accept larger amounts than ExtendedAE's integers. An I/O port skips resources with endless supply and moves the others. |
| Tag buses | The **#** button lists all item and fluid tags. Clicking adds one with OR, Shift-click replaces the rule and Ctrl-click copies the name. |

ExtendedAE's own speeds for assembler, inscriber and formation plane stay, and so do its buses. Its wireless connector moved 4,096 items per tick over 80 blocks in a test. Use Quantum Bridges between dimensions.

## Acceleration cards

Four Acceleration Cards around a circuit make the next tier. Sneak-use a card on a full machine to swap the slowest one.

| Card | Circuit | Speed |
| --- | --- | ---: |
| II | EV | 8× |
| III | LuV | 64× |
| IV | UV | 512× |
| V | UEV | 4,096× |

They work in import and export buses, I/O ports and ExtendedAE's buses. Different cards give the average of their factors. With redstone pulses a bus still moves one batch.

## Infinity cells

[Infinity cells](../../core/src/main/java/dev/gtoceum/core/ae/InfinityCells.java) give one resource without end. They are made in an EV assembler from a 1M component and four EV Rock Crushers:

- **Concrete** in 16 colors: four EV Macerators, four Infinite Water Covers and 9,216 mB of the dye
- **Factory Blocks:** 64 Iron Farms and six villagers of Easy Villagers

## Terminals and parts

| Feature | How to use it |
| --- | --- |
| Exchange Storage Monitor | A Storage Monitor between two MV circuits. Lock it by sneak-using it, then use it with an empty hand to switch between second, minute and hour. |
| Pattern Content Access Terminal | HV. Each of 32 rows names up to nine resources that replace each other in patterns. The first of a row wins. It changes what the network's providers offer, not the encoded patterns. Search works with `@mod`, `#tag`, `*id` and `$tooltip`. For processing patterns, make sure yourself that the machine accepts the replacement. |
| Tier II to V interfaces | Take the place of ExtendedAE's larger interfaces. |
| [Better P2P](../forks/better-p2p.md) | The Advanced Memory Card links and names tunnels. |

**Universal Terminal.** With Pattern Encoding and Pattern Access it has the controls of the ME 2-in-1 Terminal. Core adds the page for Facility Management. ⇄ goes to the next page.

**Cards.** The import and export cards of AE2 Import Export Card fit into the wireless, crafting, pattern encoding and Universal Terminal, and the Quantum Bridge Card into all but AE2's plain wireless terminal. GTO's `ae2insertexportcard:insert_card` is `ae2importexportcard:import_card` here.
