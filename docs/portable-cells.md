# GreyTech™ standard issue equipment

## Decision and current state

The pack uses AE2 portable cells for personal storage. Five personal advancements issue starter equipment. The built-in AE2 data pack contains the [advancements](../core/src/main/resources/ae_progression/data/gtoceum_core/advancement/issue) and their loot tables. When the FTB quest book is ready, link these milestones from it and keep a single reward source.

Upstream [Stone Age progression](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/data/quest/chapter/StoneageChapter.java#L191) grants a personal backpack after the workbench and four leather. The [backpack chapter](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/data/quest/chapter/BackpackChapter.java) emphasizes carrying construction materials. Preserve those benefits through equipment issued to each player. The GreyTech™ name follows the corporate theme of the upstream [Palm-Sized Bank](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/common/data/translation/GTOItemTooltips.java#L145).

## Personal rewards

Each player earns four portable item cells and one portable fluid cell independently. Obtaining the item triggers the reward. The advancement tree shows the workbench first. The other milestones can be earned in any order.

| Milestone | Personal reward |
| --- | --- |
| First workbench | Standard issue portable item cell |
| Hold four leather in one stack | Standard issue portable item cell |
| First bronze ingot | Standard issue portable item cell |
| First low-pressure steam machine or boiler | Standard issue portable fluid cell |
| Brick kiln or primitive blast furnace controller | Standard issue portable item cell |

## Standard issue cells

The two GreyTech™ models use AE2’s 1K housing with an orange screen. Both have 512 usable bytes with an overhead of 8 bytes per type. The item cell stores up to 54 distinct types. The fluid cell stores up to 18. The internal supply powers only the local terminal and transfers. These cells have no upgrade slots, no registered charging capability and no disassembly recipe.

Use the cell in hand or bind AE2’s portable item and fluid hotkeys. The cells also use AE2’s Curios tag. Check selection with multiple equipped cells in a client. There is no lost-equipment reissue policy yet.

Craft an issued cell with a pristine matching 1K portable cell to move its contents and filters into a normal powered cell. The recipe consumes both inputs. A used, charged, named, filtered or upgraded destination is rejected if its components differ from a new stack. The new cell needs charging. Craft a powered 256K item cell with a core 1M component, then a 1M cell with a 4M component for the last two tiers. Each upgrade returns the previous component.

## Powered progression

The stage labels are balance targets. Powered item cells use half the nominal storage bytes. Above 1K, type overhead uses at most half the available bytes when all types are occupied. The workbench retains 63 filter slots regardless of the storage type limit.

| Target stage | Powered item cell | Types | Upgrade slots |
| --- | --- | ---: | ---: |
| LV | 1K | 54 | 2 |
| MV | 4K | 90 | 3 |
| HV | 16K | 126 | 4 |
| EV | 64K | 180 | 5 |
| IV | 256K | 256 | 6 |
| LuV | 1M | 512 | 7 |
| ZPM | 4M | 1,024 | 8 |

Reuse GT-integrated storage components. Keep portable cells usable away from a network. Wireless terminals remain the remote network interface. Retain AE2 filtering, void and energy cards. Evaluate pickup with an LV Item Collector, attraction with LV/HV magnets, restocking with an LV robot arm, deposit with an LV conveyor and compression with an LV piston. Also evaluate crafting access, GT and ME charging, a Curios slot and a configurable B shortcut. Omit nested storage and automatic food, furnace and entertainment features.

## Construction and verification

1. Run `verify-core gto_portable_cells` to check local power, independent copies, serialization, conversion, type limits, powered upgrades and personal rewards. Check relogging, both disassembly gestures and Curios in a client.
2. Extend the [GregTech automatic builder](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/multiblock/util/AutobuildHelper.java) in its GTO fork. Count and consume player inventory first, carried cells second and permitted ME storage last when enabled. Show combined availability before placement. See upstream [PlayerSupply](https://github.com/GregTech-Odyssey/GregTech-Modern/blob/024293f73/src/main/java/com/gregtechceu/gtceu/api/machine/multiblockpro/PlayerSupply.java).
3. Verify that a cancelled or failed placement neither duplicates nor loses items. Check disconnected grids, denied ME access, multiple cells, depleted powered cells and a full inventory. Confirm upgrades retain contents, filters and compatible cards.
4. Run focused GameTests, full pack reload and two-client survival checks. Check quest rewards with teammates and verify the first multiblock can be built using only earlier rewards.

Other possible issue items include a survey compass, field terminal, personal accounting terminal and emergency rations. These remain optional ideas.
