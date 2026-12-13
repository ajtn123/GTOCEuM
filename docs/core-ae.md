# Applied Energistics in GTOCEuM Core

Build the [AE2 fork](forks/applied-energistics-2.md) and the GregTech fork before building core. The integration uses the regular ExtendedAE JAR. Core registers the new machines, parts and items when the AE2 fork is present. They are available from the core machine creative tab. Core loads the Ancient World and the normal progression recipes alongside these blocks. Quest mappings remain open. See the [add-on comparison](ae-addons.md) for ExtendedAE, wireless terminal and card support.

## Ancient World and meteorites

Craft the Ancient Reactor Core with a Pulsating Alloy block in the center, steel plates in the corners and gold plates on the four sides. Place the core in the center of a horizontal 3×3 layer in the Overworld. Put diamond blocks in the corners and steel blocks on the four sides. Use the core with an empty hand. The Return Anchor at the destination takes you back to a clear space above the reactor in that column, or to a safe surface if the reactor is gone.

Search for Certus Quartz between Y 20 and 120 in the Ancient World. Look between the quartzite and barite layers for suspicious Sky Stone. Brush it to get one of seven equally weighted rewards. The four presses are Logic, Calculation, Engineering and Silicon. The other rewards are the Fluix Upgrade Smithing Template, a Certus Quartz Crystal and a Fluix Crystal. Larger Sky Stone deposits form separately.

The [built-in data pack](../core/src/main/resources/ae_progression) loads only with the AE2 fork. GTO sets ordinary meteorite structure frequency to zero. The [AE quest](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5edd56b539405cb840797ec9fd636bc71886342/src/main/java/com/gtocore/data/quest/chapter/AeChapter.java) directs players to the [Ancient World veins](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5edd56b539405cb840797ec9fd636bc71886342/src/main/java/com/gtocore/common/data/GTOOres.java). The Ars Meteorites summoning recipe is separate. Its Singularity and Fluix Pearl formula already matches GTO's model, cost and eleven layers.

[AncientWorld](../core/src/main/java/dev/gtoceum/core/ae/AncientWorld.java) uses Overworld terrain with a single custom biome. It keeps the reactor's X and Z coordinates and places a return block above the terrain instead of building a bunker at a fixed destination. The original deposit generator wasn't available. Certus deposits attempt placement every two chunks on average, Sky Stone every four. One in twelve selected Certus vein blocks becomes brushable. These are tuning choices. Other Ancient World ores, ruins, quest triggers and later dimensions remain separate work.

## Survival recipes

The [generator](../scripts/core-port/port_ae.py) converts 60 normal-preset recipes plus 10 with ExtendedAE and one with ME Requester. [AEProgression](../core/src/main/java/dev/gtoceum/core/ae/AEProgression.java) adds the wireless access controller, Pattern Wildcard and both specialized pattern buffers. The wired Facility terminal already comes from the general Vanilla loader. Including that recipe gives 65 in core alone and 76 in the staged pack. The cable gates also use three existing GregTech assembler and loom recipes. Replacements remove the corresponding shortcut only when core saved the new recipe. Block and part conversions and press duplication remain available.

The progression covers processors, 1K–256M components, storage and crafting cores, both terminal workflows, the computer, disk systems and Tesseract. It uses the ordinary interface for the first tier, Quantum Rings in the advanced Tesseract and a Memory Card in place of the coordinate card. The two buffers upgrade a GregTech ME Pattern Buffer. The 2-in-1 part uses ExtendedAE's pattern access part when present and AE2's part otherwise.

The scope excludes expert and mana variants, the quest detector, higher-tier interfaces and acceleration cards, Universal Terminal page combinations and custom infinity cells. Research gates still need a pack-wide implementation. Recipe registration tests do not prove that every ingredient is reachable in a survival playthrough.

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

Run `runGameTestServer` in core, then repeat with `-Pgame_run_root=<staged root> -Ppack_smoke_reload=true`. The original five `ae_*` tests in [NetworkTest](../core/src/gameTest/java/dev/gtoceum/core/ae/NetworkTest.java) exercise large item and fluid transfers, disk movement, array capacity loss, stock subtraction, CPU limits, wireless revocation and reconnection, saved views, template conversion, catalyst protection, target removal and transactional pipe extraction.

Three additional [progression tests](../core/src/gameTest/java/dev/gtoceum/core/ae/ProgressionTest.java) check the seven rewards over 256 seeds, brush completion, disabled crater placement, recipe gates and ingredients, and installed add-on capabilities. In a separate fresh client world, a reactor round trip succeeded. An 81-chunk sample contained 40 suspicious blocks, 196 Certus ore and 2,270 Sky Stone. Brushing a generated block produced a Silicon Press.

A disposable client with JEI 29.54.0.123 passed a synthetic processing layout through AE2's JEI transfer handler, delivered the encoded pattern to a provider and switched views both ways. The provider had 13 stone and 750 mB of water as inputs and two diamonds as output. This checks transfer quantities independently of GT's JEI recipe displays.

The solar dimension is pending. AE2 tests simulate a policy change between two existing levels. Wireless add-ons with independent access logic still need separate permission checks. A live multiplayer factory, restart during a running machine job, and large wildcard recipe sets remain integration tests.
