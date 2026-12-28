# Items, blocks and fluids

Core registers the pack's items and blocks under `gtoceum_core`. It uses [Chemistry](../../mods/gregtech-chemistry/README.md) definitions for 37 casings and glass blocks and 14 components, retaining the pack's models and progression. The converters are `port-items`, `port-blocks` and `port-fluids`. The relevant tests are `gto_items`, `gto_blocks`, `gto_fluids`, `gto_utility_covers` and `gto_equipment_storage`.

## Converted content

**Items.** `CoreItems` stands in for GTOLib's item helpers and registers circuits, discs, algae, coins and parts. Names, tooltips, models and GTOCore's own tags come from GTOCore's generated resources. GregTech's tags follow GregTech Modern 8's paths, for example `gtceu:crafting_tools/file`. GTOLib's animated text colors are fixed colors here, except for the full-color tier, which cycles its hue.

**Blocks.** `CoreBlocks` registers about 430 blocks: casings, glass, heating coils, ULV and UEV to OpV hermetic casings, stones, wood, the twelve grades of Star Stone, tower units for ME energy storage and the law filter casing for the [third cleanroom level](machines.md#cleanrooms). `BlockMap` keeps GTOCore's tier maps for multiblock structures. Every block drops itself. Casings use GregTech's `gtceu:mineable/pickaxe_or_wrench` tag. Blocks for which GTOCore has a hand-made model get one of core's panel textures or a vanilla parent.

**Fluids** use GT material registrations. Core's `GTOFluids` covers XP Juice, Dew of the Void, Vapor of Levity and Liquid Sunshine. XP Juice keeps the `c:experience` tag. [Chemistry](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/material/ChemicalMaterials.java) supplies the eight industrial liquids, including Cryo Fuel, Gelid Cryotheum and Blazing Pyrotheum. The two thermal liquids still slow mobs and deal freezing or heat damage. GT8 builds their buckets and fluid tags.

Stellaris uses GregTech oxygen, hydrogen, oil, diesel and rocket fuel plus Chemistry's Blue Liquid and Astrum Liquidus. Extra Botany's liquefier uses `gregtech_chemistry:fluided_mana` at 1,000 mana per mB. It cannot exchange this directly for the pack's industrial liquid mana. Water, lava and milk retain their native implementations.

**Effects and damage types.** `GTOEffects` has the two Machine God effects and `GTODamageTypes` GTOCore's damage sources with their death messages.

The headers of `GTOItems` and `GTOBlocks` list what the converters leave out. Most of it exists elsewhere, because an item with behavior of its own has a hand-written class, and some features live in a fork.

## Field tools and covers

| Item | How to get and use it | What it does |
| --- | --- | --- |
| Grass Harvester | Three flint and two sticks. Use it on grass, ferns or seagrass. | One of 128 uses per harvest. Gives wheat seeds (90%), beetroot seeds (10%) and melon seeds, pumpkin seeds, potatoes and carrots (0.5% each). If a harvest is blocked, plant and tool stay as they are. |
| Cover Inspector | Sneak-use it on a machine or GregTech pipe. | Lists the covers by face, with the temperature of a Heat Interface. |
| Air Vent | Place it on an open face of a fluid input. | Collects 200 mB of local air per second. It stops if the face is blocked or the dimension has no gas for the gas collector. |
| Steam Pump | Place it between fluid handlers. | Moves up to 1,000,000 mB/t of GregTech's steam, with the controls and filter of GregTech's pumps. |
| Heat Interface | Two steel plates with circuit 17. Attach it to a machine and connect its face to the heat network. | The machine gets the contact temperature for heat conditions. It loses heat while idle and keeps it on disk. The basic heat hatch needs one too. |
| Heat Detector | Two steel plates and red alloy dust with circuit 18. Place it on a thermal machine, heat hatch or machine with an interface. | Gives a signal of 0 to 15. A screwdriver inverts it. A disabled detector gives none. |

Charger covers, permanent upgrades and power amplifiers are on the [machine page](machines.md#utilities).

## Equipment

**Insulation.** Surround a piece of chainmail with four brown wool, a dust of asbestos and three stone plates. Each piece takes away 25% of GregTech's heat damage and 15% of a machine's heat wave, and wears with use.

**Armor.** The Equipment Foundry makes batteries, movement and flight. A Stellaris oxygen helmet works with NanoMuscle and QuarkTech armor. The Saturn Ring and Solar Surface drain the chestplate. Warden armor needs Deeper and Darker, which the pack does not have. Unlimited phasing and access to the Otherside are left out. [Transportation](../pack/transportation.md) and [space](space.md#life-support) say more.

**Storage.** The five MAX batteries and the ultimate drone battery use GregTech's electric items. The charger looks at the ME grid of the machine. [ME arrays](power.md) store surplus EU. GTOCore's tower parts do not make a wireless network.

**Research media.** Scanner, crystal upload and template handlers keep their data on the item. A blank dimension record does not start a void rig.

## Not in core

| Feature | Reason |
| --- | --- |
| Monitor displays | GTOCore's screens for machines and networks. The [monitor system is All Rights Reserved](../LICENSING.md#sources). A replacement needs a design, code, texts and art of its own, or GregTech Odyssey's permission. |
| GTMThings items | The wireless terminal, transfer covers, virtual providers and the virtual supply machine. The pack has no GTMThings. The [ME power network](power.md) and AE2 carry energy and items without wires. |
| Organs and implants | [Described here](organs.md). The pack uses other items in their recipes. |
| Warden armor, area destruction tools, nuke | They need a missing mod or a tool type of the private GTOLib. |
