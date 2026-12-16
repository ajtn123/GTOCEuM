# GreyTech™ standard issue equipment

## Decision and current state

Use AE2 portable cells for personal storage. The pack has removed Sophisticated Backpacks and Sophisticated Core. Sophisticated Storage was already absent. Ordinary AE2 portable cells retain their existing recipes and behavior. **The quest rewards, special cells, extra upgrade cards and automatic building support below are planned.** Until the early quests and their rewards ship, players have no equivalent free starter storage.

Upstream [Stone Age progression](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/data/quest/chapter/StoneageChapter.java#L191) grants a personal backpack after the workbench and four leather. The [backpack chapter](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/data/quest/chapter/BackpackChapter.java) emphasizes carrying construction materials. Preserve those benefits through equipment issued to each player. The GreyTech™ name follows the corporate theme of the upstream [Palm-Sized Bank](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/common/data/translation/GTOItemTooltips.java#L145).

## Proposed early quests

Give each player one reward per milestone, even on a team. The proposed total is four portable item cells and one portable fluid cell before electrical progression.

| Milestone | Personal reward |
| --- | --- |
| First workbench | Standard issue portable item cell |
| Collect four leather | Standard issue portable item cell |
| First bronze | Standard issue portable item cell |
| First steam machine | Standard issue portable fluid cell |
| First multiblock | Standard issue portable item cell |

Use a distinct grey casing with orange accents. Suggested English and Chinese names are **GreyTech™ Standard Issue Portable Storage Cell** and **格雷科技™ 标准配发便携式存储元件**.

> Property of Grey Technology Interstellar Industrial Division. Issued to newly recruited planetary development personnel. Internal power supply included. Unauthorized disassembly voids your employment contract.

## Standard issue cells

- Start with the 1K portable item cell format and 54 distinct item types. Set the fluid capacity after testing early steam logistics.
- Reuse the AE2 storage screen, search and hotkey. Keep the cells self-contained with no external charging, no upgrade slots and no wireless ME access.
- Issue them through quests only. Exclude them from crafting and disassembly routes that could yield an ME Chest, Energy Cell, housing or storage component before AE2 progression.
- Provide a one-way conversion into a normal powered cell after the player supplies the required technology. Preserve contents and filters. Refuse conversion if anything would be lost.
- Decide how players replace lost equipment and how to handle cell selection when several are carried.

## Powered progression to evaluate

The current [AE2 item definitions](../mods/applied-energistics-2/src/main/java/appeng/core/definitions/AEItems.java) reduce the item-type limit as tiers increase. [PortableCellItem](../mods/applied-energistics-2/src/main/java/appeng/items/tools/powered/PortableCellItem.java) allocates half the nominal bytes. Test both byte limits and distinct-type counts with realistic multiblock inventories. The proposed caps below increase variety as factories grow.

| Target stage | Powered item cell | Proposed types | Proposed upgrade slots |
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

1. Implement cell behavior in the AE2 GTO fork. Keep shared recipes and personal rewards in core and the quest data. Test independent copies, opening with no charge infrastructure, saving, relogging and both disassembly paths.
2. Extend the [GregTech automatic builder](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/multiblock/util/AutobuildHelper.java) in its GTO fork. Count and consume player inventory first, carried cells second and permitted ME storage last when enabled. Show combined availability before placement. See upstream [PlayerSupply](https://github.com/GregTech-Odyssey/GregTech-Modern/blob/024293f73/src/main/java/com/gregtechceu/gtceu/api/machine/multiblockpro/PlayerSupply.java).
3. Verify that a cancelled or failed placement neither duplicates nor loses items. Check disconnected grids, denied ME access, multiple cells, depleted powered cells and a full inventory. Confirm upgrades retain contents, filters and compatible cards.
4. Run focused GameTests, full pack reload and two-client survival checks. Check quest rewards with teammates and verify the first multiblock can be built using only earlier rewards.

Other possible issue items include a survey compass, field terminal, personal accounting terminal and emergency rations. These remain optional ideas.
