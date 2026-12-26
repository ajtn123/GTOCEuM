# AE2 in core

Core adds GTOCore's AE2 progression, machines and the Ancient World on top of the [AE2 fork](../forks/applied-energistics-2.md). Its machines are in core's creative tab. [AE2 add-ons](../pack/ae-addons.md) covers ExtendedAE, the wireless terminals and ME Requester, and [portable cells](portable-cells.md) the personal storage. Tests: `ae_*`, `gto_craft_hatch`, `gto_molecular_factory`, `gto_me_vault`, `gto_me_connector`.

## Ancient World

Craft the Ancient Reactor Core from a block of Pulsating Alloy, steel plates in the corners and gold plates on the sides. In the Overworld, put it in the middle of a flat 3×3 with diamond blocks in the corners and steel blocks on the sides, and use it with an empty hand. The Return Anchor on the other side leads back above the reactor, or to a safe place if it is gone.

**Certus quartz** lies between Y 20 and 120. Between its quartzite and barite layers is suspicious Sky Stone. Brushing it gives one of seven things with equal chances: a Logic, Calculation, Engineering or Silicon Press, a Fluix Upgrade Template, a Certus Quartz Crystal or a Fluix Crystal. Larger lumps of Sky Stone are separate.

As in GTO, AE2's meteorites do not appear in the Overworld. The [Ars Meteorites ritual](../forks/ars-meteorites.md) calls them. The data is in [`ae_progression`](../../core/src/main/resources/ae_progression) and only loads with the AE2 fork.

GTOCore's generator for the dimension is private. Core uses the Overworld's terrain with one biome and puts a return block on the surface at the same X and Z. The frequency is a choice of the port: a certus deposit in every second chunk, Sky Stone in every fourth, and one in twelve certus blocks to brush. GTOCore's ruins are not ported.

## Recipes

`port-ae` converts 94 recipes of the normal preset. 11 need ExtendedAE and one ME Requester. [`AEProgression`](../../core/src/main/java/dev/gtoceum/core/ae/AEProgression.java) adds the access controller, Pattern Wildcard and pattern buffers. They cover processors, components from 1K to 256M, storage and crafting cores, terminals, the computer, disks and the Tesseract. AE2's own shortcuts are removed once the replacement has loaded. Converting parts and blocks and copying presses still work.

- GTOCore's coordinate card is a Memory Card here, its matrix parts are molecular assemblers and speed cards, and the first interface tier is AE2's own.
- Matrix paint takes Matter Balls, which a 1k component makes from 256 cobblestone each.

## Terminals and patterns

| Feature | How to use it |
| --- | --- |
| ME 2-in-1 Terminal | ⇄ switches between encoding and pattern access. › goes through the providers, → sends a pattern to one, ⇉ to all visible ones. Put in blank patterns first. A refused pattern stays in the output. |
| Wireless ME Facility Management Terminal | Charge and link it like AE2's wireless terminal. In a Universal Terminal it adds a page. The machine it opens keeps checking access and power. |
| Material orders | + in the encoder takes the stock off the draft. In the crafting confirmation, + orders what is missing, one entry each. |
| Pattern Wildcard | Use one as the whole input or output side of a processing pattern. The GregTech recipe type of the machine fills in the rest. With example items after it, it stands for all materials of a family. |
| JEI | AE2's normal transfer into the encoder |

**Wildcard limits.** The first form of each ingredient counts. Catalysts, chances and random products are left out. Sneak-use the hatch with a material to exclude it, or with an empty hand to see the list. Check the recipes after changing the machine's mode.

**ME Interfaces II to V** have 36 slots in four pages and 4,096, 262,144, 16,777,216 or 1,073,741,824 times the capacity. Crafting turns them from block to part and back. Sneak-use turns the page. A broken interface with more than single stacks leaves a recovery disk.

## Crafting

**ME Super Computer.** Put a Crafting CPU Interface, tiered glass and a connected bank of up to 481 crafting storage cores against the controller. Cores hold 256 MiB, 1 GiB, 4 GiB, 16 GiB and 64 GiB per job. The best glass sets the threads: 2^tier, up to 256. A Parallel Hatch speeds up each step. Jobs keep their share when the structure changes.

**Super Molecular Assembler.** It takes crafting patterns through its ME hatch for one EU per item. Ten slots hold products while the network is full, and new requests wait.

**Pattern buffers.** The catalyst buffer keeps shared items for ingredients that are not used up. Both are upgrades of GregTech's ME Pattern Buffer.

## Hatches and buffers

[MEHatches](../../core/src/main/java/dev/gtoceum/core/ae/MEHatches.java) registers the parts that connect GregTech's multiblocks and the disk array to a network.

| Part | What it does |
| --- | --- |
| Tag Filter Input Bus and Hatch | Keeps the most common items that fit a rule such as `c:ingots/* & !c:ingots/copper`. The stock versions use the network directly. |
| Requestable Input Bus and Hatch | Order what runs short. |
| Pattern-Configurable Input Buffer | Holds nine patterns and keeps the inputs for a number of crafts, each with its own circuit. A slot can wait until its product runs low or a job asks. |
| Export Buffer | Sends the products to the network. |
| Extend Pattern Buffer, Ultra | 108 and 324 slots. The upgraders swap a placed buffer and keep its contents. |
| ME Muffler Hatch | Takes a muffler hatch of LuV or higher, and 4 to 16 Integrated Control Cores for a higher chance. Above 100% it returns whole extra copies. Its front can be blocked. |
| Big Storage Access Hatch | More than 64 bits of one resource, for an array without a limit |
| ME IO Port Hatch | Moves the whole array into the network, or the other way, and stops. |
| Configurable Storage Access Hatch | Limits or reserves up to 81 resources. |
| ME Energy Substation, Access Hatch | Turns the substation's EU into AE. Each glass tier adds 30%. The extension doubles it and allows laser hatches. |
| ME Void Box | Destroys marked resources, or all while none is marked. It can make matter balls or singularities of them. |
| Infinite Resource Provider | Supplies the resources of 18 infinity cells. It needs ExtendedAE. |

GTOCore's virtual item supply machine is deprecated and needs GTMThings. Its access hatch for algae is replaced by normal buses.

## Storage

- **Cells** up to 256K hold twice as much as AE2's.
- **ME Disk Box:** takes up to 64 equal components and holds twice their bytes. Sneak-use takes them out with a used disk. The disk points to contents saved with the world.
- **Disk array:** put an access hatch, a hermetic casing and GregTech input buses with components against the ME Disk Storage controller. The highest casing tier plus one multiplies the bytes. A connected bank of up to 768 storage cores adds 256M × 4^(tier − 1) bytes each. From 1T bytes, 64 Infinite Cell Components remove the limit. If capacity goes away, everything can still be taken out.
- **ME vault:** a steel box of 3 to 15 blocks with the controller in the front, a vault hatch in the wall and hermetic casings inside. Each holds 800 × (lowest tier + 1) units of 24 items or 1,000 mB. Empty a controller before upgrading it.

Disk Box and access hatch draw 96 AE/t.

## Links

- **ME Wireless Connection Machine:** a real cable between two of them, see [utilities](machines.md#utilities).
- **Advanced Tesseract:** a Target Marker remembers up to 20 block faces. Put it into the Tesseract and connect a provider or pipe. Unloaded targets are skipped.
- **Wireless Access Control:** only the owner may use the network. Sneak-use shares it with their scoreboard team. All controllers must agree.
- **Solar storms:** while it rains on the server, links between the Solar Surface and other places pause. Local ones go on.

## Quest detector

The ME Quest Detector (needs FTB Quests) checks the items and fluids that the owner's team still needs every five seconds. Its recipe is an ME Interface with four Level Emitters in the corners, two LV circuits and two Logic Processors. Click the spyglass to check at once.

It only looks at the stock unless you allow it to spend it. The two buttons do that for normal and repeatable quests. It hands in a task only in full, follows the rules of the quest book and never claims rewards. If something changes in between, the stock goes back, or onto a recovery disk for the owner.

## Reasons

- The server works out patterns, providers and amounts from the open menu and never trusts the client's.
- The assembler hatch delivers after AE2 has recorded what it expects. Returning a product while the pattern is still being handed over can leave the CPU waiting forever.
- [`gto_craft_hatch`](../../core/src/gameTest/java/dev/gtoceum/core/ae/CraftingLoadTest.java) and `verify-logins` cover many jobs at once: 32 calculations, eight parallel CPU jobs, and two players.
