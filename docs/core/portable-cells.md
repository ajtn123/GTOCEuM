# Portable cells

AE2's portable cells are the pack's backpacks. GTO gives backpacks as quest rewards. Here every player gets **GregTech™ standard issue** equipment from advancements, so each player receives it once, and the [GregTech chapter](../pack/quests.md) of the quest book only follows them. Tests: `gto_portable_cells`, `ae_interfaces`, `ae_supply`.

## Standard issue

| Advancement | Reward |
| --- | --- |
| First workbench | Crafting terminal and an item cell |
| Four leather in one stack | Item cell |
| First bronze ingot | Item cell |
| First low-pressure steam machine or boiler | Fluid cell |
| Brick kiln or primitive blast furnace controller | Item cell |
| First MV electric motor | Spatial cell |

**Terminal.** It takes up to five portable cells and shows them as one inventory with its own crafting grid. Without cells it is a crafting table. It has no wireless link. Putting in a cell that was not issued earns the advancement **Warranty Void**, a joke without effect.

**Cells.** They hold 512 bytes, with 8 bytes per type: up to 54 types of items or 18 fluids. They need no charge, take no cards and cannot be taken apart. Craft one with a new portable 1K cell to move everything into it.

**Spatial cell.** It holds no items. It leads to the [Pelara Mirror](ae2.md#pelara-mirror) and back.

Lost equipment is not replaced. Only the spatial cell has a recipe.

AE2's hotkeys open them, also from a Curios slot: the highest tier first, then the worn one.

## Powered cells

Powered item cells use half of their nominal bytes. Each upgrade returns the old component. Core's 1M and 4M components make the last two.

| Meant for | Cell | Types | Card slots |
| --- | --- | ---: | ---: |
| LV | 1K | 54 | 2 |
| MV | 4K | 90 | 3 |
| HV | 16K | 126 | 4 |
| EV | 64K | 180 | 5 |
| IV | 256K | 256 | 6 |
| LuV | 1M | 512 | 7 |
| ZPM | 4M | 1,024 | 8 |

**Cards** are a Basic Card with an LV part. One of each fits into a powered item cell, in the inventory, a Curios slot or the terminal.

| Card | Part | What it does |
| --- | --- | --- |
| Pickup | Item Collector | Picked up items go into the cell if its filter allows them. |
| Magnet | Item Magnet | Pulls items from six blocks for one AE each. |
| Restock | Robot Arm | Refills stacks in the hotbar. |
| Deposit | Conveyor Module | The key **Deposit matching items into portable cells** moves the inventory, without the hotbar, into cells that already have the item. |

Sneaking pauses magnet and restock. A void card deletes what does not fit, as in AE2.

## Building with GregTech's terminal

The [GregTech fork](../forks/gregtech-modern.md)'s terminal places up to 32 blocks per pass. It takes plain blocks from the inventory first, then from portable cells, then from the linked ME network, which needs power, range and permission. Named blocks stay. If a block cannot be paid for, the old one comes back.
