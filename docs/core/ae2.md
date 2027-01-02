# AE2 in core

Core adds GTOCore's AE2 progression, machines and the Pelara Mirror on top of the [AE2 fork](../forks/applied-energistics-2.md). Its machines are in core's creative tab. [AE2 add-ons](../pack/ae-addons.md) covers ExtendedAE, the wireless terminals and ME Requester, and [portable cells](portable-cells.md) the personal storage. Tests: `ae_*`, `gto_craft_hatch`, `gto_molecular_factory`, `gto_me_vault`, `gto_me_connector`.

## Pelara Mirror

The Mirror is a copy of Pelara's land inside an ME network. It has the same hills, coasts and rivers, under a yellow sky and without any creature. A [standard issue spatial cell](portable-cells.md#standard-issue) leads there and back:

- On Pelara, hold it for three seconds to arrive on the surface at the same X and Z.
- In the Mirror, hold it for three seconds to get back to where you stood. If someone has built there, you arrive on top.

[PelaraMirror](../../core/src/main/java/dev/gtoceum/core/ae/PelaraMirror.java) remembers that spot with the player, not in the cell, and generates the other side while the player holds it. A block of Pulsating Alloy with steel plates in the corners and gold plates on the sides makes a new cell. Without one, dying leads home, unless the bed is in the Mirror.

No animal spawns there, but chickens hatch from thrown eggs. The first chick bred in the Mirror earns the hidden advancement **Now with Birds**, which the last quest of Tech XV asks for. The [quests](../pack/quests.md#story) also tell how the Mirror came to be.

**Certus Quartz** lies between Quartzite and Barite in deposits centred at Y 20 to 120. Suspicious Sky Stone can occur in all three layers. Brushing it yields one of seven equally likely items. Four are the Logic, Calculation, Engineering and Silicon Presses. The other three are a Fluix Upgrade Template, a Certus Quartz Crystal and a Fluix Crystal. Larger masses of Sky Stone occur separately.

As in GTO, AE2's meteorites do not appear on Pelara. The [Ars Meteorites ritual](../forks/ars-meteorites.md) calls them. The data is in [`ae_progression`](../../core/src/main/resources/ae_progression) and only loads with the AE2 fork.

The dimension uses the Overworld's terrain settings, which [PelaraTerrain](../../core/src/main/java/dev/gtoceum/core/api/space/PelaraTerrain.java) gives Pelara's coasts, and one biome. Core supplies the dimension and native AE2 blocks to [Mineralogy](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/MirrorDeposit.java), which registers and places both features. Each chunk has a 1 in 2 chance of a Certus attempt and a 1 in 4 chance of a Sky Stone attempt. Each selected position in the Certus deposit has a 1 in 12 chance to hold Suspicious Sky Stone. GTOCore's original dimension generator is private and its ruins are not ported.

### Growing Certus Quartz

| Location | Attempt rate | Damaged | Chipped | Flawed | Flawless |
| --- | --- | ---: | ---: | ---: | ---: |
| [Pelara Mirror](../../mods/gregtech-mineralogy/src/main/resources/deposits/mirror_certus/configured.json) | 1 in 4 successful deposits | 70% | 25% | 5% | 0% |
| [Noxara](../../mods/gregtech-mineralogy/src/main/resources/veins/pluto/violet.json) | 1 in 3 opened violet vugs | 20% | 59% | 20% | 1% |

Each successful attempt places at most one budding block. In the Pelara Mirror it needs an exposed Certus face with two air blocks in front. On Noxara it occupies a cell at the edge of the cavity. AE2 handles bud growth and wear. Flawless blocks keep growing crystals indefinitely. The Nether retains its bed of Certus and Barite.

## Materials

[AEMaterials](../../core/src/main/java/dev/gtoceum/core/ae/AEMaterials.java) defines Fluix and connects the crystal, dust and storage forms of Fluix and Certus Quartz to AE2. GT's Ender Pearl dust uses AE2 Ender Dust.

GregTech supplies silicon dust, ingots, blocks and plates. The AE2 fork uses `gtceu:silicon_ingot`
for its silicon definition, common tag and researcher trade. It omits the Certus dust furnace
shortcuts. [AEMaterials](../../core/src/main/java/dev/gtoceum/core/ae/AEMaterials.java) binds
ExtendedAE's storage block to `gtceu:silicon_block` and excludes the blend recipes and redundant
storage conversions from ExtendedAE's own data. The recycler yields dust. A laser engraver and
the Silicon Press turn a GT plate into AE2 Printed Silicon. The [ownership table](materials.md#shared-materials)
also covers Stellaris.

## Recipes

The MV assembler makes AE2's ten-slot ME Drive. Core removes ExtendedAE's crystal assembler
recipe for the twenty-slot ME Extended Drive and the crafting recipe and unlock for its Drive Upgrade.
Both ExtendedAE items stay registered.

`port-ae` converts 91 recipes of the normal preset. Nine need ExtendedAE and one ME Requester. [`AEProgression`](../../core/src/main/java/dev/gtoceum/core/ae/AEProgression.java) adds the access controller, Pattern Wildcard and pattern buffers. They cover processors, components from 1K to 256M, storage and crafting cores, terminals, the computer, disks and the Tesseract. AE2's processor shortcuts are removed once the replacement has loaded. Converting parts and blocks and copying presses still work.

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
| ME Configurable Storage Access Hatch | Limits or reserves up to 81 resources. |
| ME Energy Substation, Access Hatch | Turns the substation's EU into AE. Each glass tier adds 30%. The extension doubles it and allows laser hatches. |
| ME Void Box | Destroys marked resources, or all while none is marked. It can make matter balls or singularities of them. |

GTOCore's virtual item supply machine is deprecated and needs GTMThings. Its access hatch for algae is replaced by normal buses.

## Moving water through an ME network

For multiblocks that accept ME hatches, use the HV ME Output Hatch on the producer and an EV ME Stocking Input Hatch on each consumer. The output hatch tries to insert the entire buffered amount every 40 ticks by default. It can buffer up to 2,147,483,647 mB of each fluid. A full network leaves the excess in the hatch. The stocking hatch refreshes its view every 40 ticks by default and extracts from the network when a recipe runs. An ordinary ME Input Hatch instead refills a configured local stock.

Allow space for the whole delivery between updates. At 20 ticks per second, a source producing 64 buckets per second sends batches of 128 buckets. The pack uses unlimited channels, but the network still needs power and free storage.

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
- **Solar storms:** while it rains on the server, links between Lumen and other places pause. Local ones go on.

## Quest detector

The ME Quest Detector (needs FTB Quests) checks the items and fluids that the owner's team still needs every five seconds. Its recipe is an ME Interface with four Level Emitters in the corners, two LV circuits and two Logic Processors. Click the spyglass to check at once.

It only looks at the stock unless you allow it to spend it. The two buttons do that for normal and repeatable quests. It hands in a task only in full, follows the rules of the quest book and never claims rewards. If something changes in between, the stock goes back, or onto a recovery disk for the owner.

For [Mineralogy](../pack/quests.md#natural-history), the detector checks the same
specimen tags as the quest book. Several matching stacks can satisfy one
request. For example, different ore hosts can count toward the same mineral.
Crafting-only tasks and tasks that require the quest screen still need a player.

## Reasons

- The server works out patterns, providers and amounts from the open menu and never trusts the client's.
- The assembler hatch delivers after AE2 has recorded what it expects. Returning a product while the pattern is still being handed over can leave the CPU waiting forever.
- [`gto_craft_hatch`](../../core/src/gameTest/java/dev/gtoceum/core/ae/CraftingLoadTest.java) and `verify-logins` cover many jobs at once: 32 calculations, eight parallel CPU jobs, and two players.
