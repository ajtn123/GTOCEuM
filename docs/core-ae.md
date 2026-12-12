# Applied Energistics in GTOCEuM Core

Build the [AE2 fork](forks/applied-energistics-2.md) and the GregTech fork before building core. The integration uses the regular ExtendedAE JAR. Core registers the new machines, parts and items when the AE2 fork is present. They are available from the core machine creative tab. Survival recipes, quest mappings and Ancient World archaeology belong to the progression pass.

## Player workflows

| Feature | How to use it |
| --- | --- |
| ME 2-in-1 Terminal | Place the part on an ME cable. Use ⇄ to switch between encoding and pattern access. Both screens use the same part. Use › to cycle visible providers, → to deliver to one, or ⇉ to send a copy to each. Supply blank patterns first. A rejected pattern stays in the output. |
| Wireless ME Facility Management Terminal | Charge the item, link it like an AE2 wireless terminal and use it in access point range. The frozen list of facility addresses travels with the item. Opening a remote device keeps checking the terminal's access and power. |
| Temporary material orders | Press + in the encoder to subtract available stock from draft inputs. In crafting confirmation, + uses the plan's existing deficits. Each craftable deficit enters AE2's confirmation queue with its own quantity. The server reports unavailable materials and quantities over the native signed 32-bit request limit. |
| Catalyst and wildcard pattern buffers | Use the IV hatches as GT item and fluid inputs. The catalyst hatch reserves its shared item slots for non-consumable ingredients. In the wildcard hatch, use one Pattern Wildcard as the entire input or output side of a processing pattern. The active GT recipe type supplies the other side's matches. |
| ME Super Computer | Put one Crafting CPU Interface, tiered glass and a face-connected bank of 1–481 crafting storage cores against the controller. Connect the interface to AE2. Use it to inspect available capacity. An optional adjacent GT parallel hatch scales operations per step. |
| Advanced Tesseract | Use a Target Marker on a block entity's face to add or remove it. Install the marker on the Tesseract and connect a provider or item/fluid pipe. Sneak-use with an empty hand to remove it. Up to 20 faces can be stored. Unloaded targets are skipped. |
| Wireless access and solar storms | A Wireless Access Control block limits the network to its owner. Sneak-use to share with the owner's scoreboard team. Every controller must allow the user. Rain in a dimension named `solar_surface` suspends links crossing its boundary, including native wireless access and Tesseract transfers. |
| ME storage | Standard AE2 item and fluid cells through 256K have doubled capacity. Insert up to 64 matching storage components into an ME Disk Box. The box uses twice their combined byte capacity. Core adds 1M through 256M components. Sneak-use with an empty hand to eject the components and any nonempty disk. The disk carries a reference to this world's saved contents. |
| JEI transfer | Use AE2's regular recipe transfer into the encoder. Check the draft before sending it to a provider or requesting inputs. Item counts and fluid quantities retain their native units. |

## Implementation choices

For higher capacity, place an ME Storage Access Hatch, a hermetic casing and one or more GregTech item input buses against the ME Disk Storage controller. Connect the hatch to AE2. The controller checks the components in the buses once per second and multiplies their combined bytes by the highest adjacent hermetic casing tier plus one. An HV casing gives four times the component capacity. Each bus counts toward only one controller. The hatch holds the disk, so removing capacity stops new inserts while preserving extraction. Both the hatch and the standalone box draw 96 AE/t.

Core uses AE2's menus and crafting queue. The server derives patterns, providers and amounts from the current menu and grid. The [AE2 menu changes](https://github.com/ajtn123/Applied-Energistics-2/commit/f351fef3ed3cfe631a75af0b6982f380af0d01db) support shared terminal settings, separate order quantities, wireless rechecks and recovery of buffered resources. [Interdimensional links](https://github.com/ajtn123/Applied-Energistics-2/commit/38562e6e4aae055911c39bbd24b82e21b4f6a19d) keep their original handles during suspension. Core owns the weather policy.

The [GregTech extension](https://github.com/ajtn123/GregTech-Modern/commit/6322f5cc5d4f17bd8b722a2a51d781ae11dd40fe) lets a buffer specialize its shared inventory and associate concrete recipes with an installed template for dispatch and refunds. Core uses the first representative of each GT ingredient, omits catalysts and random products from encoded stacks, and skips chance-based inputs and patterns that exceed AE2 slot limits. Recheck recipes after changing the attached machine's mode.

The computer uses a connected bank in place of the old fixed structure. T1 through T5 cores contribute 256 MiB, 1 GiB, 4 GiB, 16 GiB and 64 GiB per job. A full bank of 481 T5 cores uses AE2's maximum signed 64-bit capacity. The highest glass tier sets the thread count to two raised to the tier, capped at 256. Existing jobs keep their assigned CPUs when the structure changes. Dismantling the interface sends stranded resources to a recovery disk.

## Verification and limits

Run `runGameTestServer` in core, then repeat with `-Pgame_run_root=<staged root> -Ppack_smoke_reload=true`. The five `ae_*` tests in [NetworkTest](../core/src/gameTest/java/dev/gtoceum/core/ae/NetworkTest.java) exercise large item and fluid transfers, disk movement, array capacity loss, stock subtraction, CPU limits, wireless revocation and reconnection, saved views, template conversion, catalyst protection, target removal and transactional pipe extraction.

A disposable client with JEI 29.54.0.123 passed a synthetic processing layout through AE2's JEI transfer handler, delivered the encoded pattern to a provider and switched views both ways. The provider had 13 stone and 750 mB of water as inputs and two diamonds as output. This checks transfer quantities independently of GT's JEI recipe displays.

The solar dimension is pending. AE2 tests simulate a policy change between two existing levels. Wireless add-ons with independent access logic still need separate checks. A live multiplayer factory, restart during a running machine job, and large wildcard recipe sets remain integration tests.
