# Survival progression

## First crafting table

1. Break gravel for three flint and leaves for two sticks. Gravel can be placed and broken again.
2. Stack one flint over one stick in the inventory grid to craft the Farmer’s Delight knife. Cut short grass with it. A cut that produces wheat seeds can require another attempt for plant fiber. Shears preserve the grass instead.
3. Place two flint across the top row, then plant fiber and a stick below, to make the GregTech flint axe.
4. Harvest a tree, turn logs into four planks and fill the inventory crafting grid. Normal difficulty uses the vanilla crafting table recipe.

Run `./dev.ps1 verify-space --reuse --start-only` after staging. The dedicated test samples block loot from distinct generated locations within twelve chunks of spawn. It gathers flint and sticks first, checks the knife against empty hands and shears, and feeds each result into the live crafting manager. It tests drops and crafting in a fresh world. It does not check walking paths, harvest time or hostile encounters.

Stable and Stellaris development both passed with seeds 271828 and 314159. The first seed took 33 gravel and 177 leaf samples, the second took 25 and one. These counts describe the fixtures, not a fixed cost.

## Mining on the first load

GregTech prepares its dynamic loot tables before Minecraft loads the loot registry. Generating these tables with the recipes was too late for the first startup. A manual reload could mask the problem.

The recipe test checks raw tin, raw iron, Silk Touch tin ore and the LV macerator before a reload. The datapack reload test repeats those checks. Both dedicated profiles also check the guaranteed product of a naturally generated ore in each sampled destination, including the Solar Surface. Random host-stone dust is a bonus.

## Exploration and scanning

Dungeon, igloo and shipwreck treasure chests can contain copper coins. Dungeon rolls add one to twelve with weight six. Igloos and shipwrecks add one to eight with weight three. The remaining entries and number of rolls come from the chest. Eight coins upgrade to one coin of the next material. The reverse recipe returns all eight. A gold coin for the Virtual Coin Currency scan therefore costs 512 copper coins. The scan is optional.

| Tier | Denomination |
| ---: | --- |
| 0–3 | Copper, cupronickel, silver, gold |
| 4–6 | Osmium, naquadah, amprosium |
| 7–9 | Adamantine, infinity, neutron |
