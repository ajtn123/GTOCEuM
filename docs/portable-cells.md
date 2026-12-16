# GreyTech™ standard issue equipment

## Decision and current state

The pack uses AE2 portable cells for personal storage. Five personal advancements issue starter equipment. The built-in AE2 data pack contains the [advancements](../core/src/main/resources/ae_progression/data/gtoceum_core/advancement/issue) and their loot tables. The [GreyTech chapter](../pack/config/ftbquests/quests/chapters/greytech.json5) follows these advancements. The chapter has no item rewards of its own, so each player receives one copy per milestone.

Upstream [Stone Age progression](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/data/quest/chapter/StoneageChapter.java#L191) grants a personal backpack after the workbench and four leather. The [backpack chapter](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/data/quest/chapter/BackpackChapter.java) emphasizes carrying construction materials. Preserve those benefits through equipment issued to each player. The GreyTech™ name follows the corporate theme of the upstream [Palm-Sized Bank](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/common/data/translation/GTOItemTooltips.java#L145).

## Personal rewards

Each player earns a crafting terminal, four portable item cells and one portable fluid cell independently. Obtaining the item triggers the reward. The advancement tree shows the workbench first. The other milestones can be earned in any order.

| Milestone | Personal reward |
| --- | --- |
| First workbench | Standard issue crafting terminal and one portable item cell |
| Hold four leather in one stack | Standard issue portable item cell |
| First bronze ingot | Standard issue portable item cell |
| First low-pressure steam machine or boiler | Standard issue portable fluid cell |
| Brick kiln or primitive blast furnace controller | Standard issue portable item cell |

## Standard issue crafting terminal

Open the terminal and put up to five portable cells in the slots on the right. The terminal combines their inventories and saves the 3×3 crafting grid separately. Remove a cell to carry its contents away. Empty slots provide no storage. The terminal also works as a crafting table with no cells installed.

Installing a non-issued portable item or fluid cell earns **Warranty Void**. The joke has no effect on the terminal or its cells.

Both issued and powered portable item and fluid cells fit. Powered transfers draw from the cell being used. A discharged cell stays removable. The terminal has no wireless link. Mounted item cells can supply the GregTech builder and use their own installed automation cards.

## Standard issue cells

The two GreyTech™ models use AE2’s 1K housing with an orange screen. Both have 512 usable bytes with an overhead of 8 bytes per type. The item cell stores up to 54 distinct types. The fluid cell stores up to 18. The internal supply powers only the local terminal and transfers. These cells have no upgrade slots, no registered charging capability and no disassembly recipe.

Use the cell in hand or bind AE2’s portable item and fluid hotkeys. The cells also use AE2’s Curios tag. Each shortcut tries registered cell types from highest tier down to standard issue. For matching cells of the same type the first equipped Curios stack takes precedence, then the first inventory stack. There is no lost-equipment reissue policy yet.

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

## Portable item cell cards

Craft a Basic Card with the GregTech part below. Install each card at most once per powered item cell. The cards use AE2 power, match exact item components and work from player inventory or Curios. Standard issue and fluid cells take none of these cards.

| Card | LV part | Behavior |
| --- | --- | --- |
| Pickup | Item Collector | Routes eligible pickups through cell filters. Leftovers remain on the ground for the next pickup attempt. |
| Magnet | Item Magnet | Pulls visible drops within six blocks toward the player if the cell can accept them. Respects pickup delay, ownership, nearby players and remote movement restrictions. |
| Restock | Robot Arm | Tops up partially filled hotbar stacks, leaving empty slots alone. |
| Deposit | Conveyor Module | Bind **Deposit matching items into portable cells** in AE2 controls. It moves stacks from the main inventory into cells already holding that exact item. The hotbar stays untouched. |

Sneak to pause magnet and restock. The two run every ten ticks. The magnet costs one AE per pull before the configured power multiplier. Normal transfers use AE2’s powered storage operations. Installing a void card opts into AE2’s normal overflow deletion behavior.

## Automatic construction

The [GregTech terminal](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/multiblock/util/AutobuildHelper.java) previews the available materials for up to 32 replaceable positions per pass. It consumes plain stacks in the main inventory first, then portable item cells in inventory and Curios, then the linked ME network. Named or otherwise customized blocks stay in storage. Starter cells need no charging. Powered cells need energy.

Link the terminal to a wireless access point to use network stock. The network needs power and an active access point within range. Core checks wireless permissions and solar storms. A placement listener can cancel the block or revoke access before payment. If the final withdrawal fails the builder restores the original block.

## Verification

Run `verify-core ae_interfaces` for the five slots, combined storage, powered transfers, saved crafting grid and removable cells. Run `verify-core gto_portable_cells` for cell limits, conversion and personal rewards. Run `verify-core ae_supply` for material order, cancellation, network access, pickup, attraction, restock and deposit. The mounted-cell checks exercise pickup, deposit, attraction and refill during crafting, then reload the terminal and check its contents. The disassembly checks sneak-use both in the air and on a block. An empty issued cell stays intact. The equivalent powered cell returns its registered components. The builder loads a primitive blast furnace through the terminal, then forms it with five loose firebricks, nine from the issued cell, seven from the powered cell and eleven from linked ME storage. In the pack the powered cell is equipped in Curios.

The two-client *verify-logins* fixture binds the portable shortcuts to F22 and F23 in temporary client options. It sends clicks through Minecraft’s key mappings, opens the two screens, checks the actual server menu locators and verifies equipped contents after a live datapack reload and reconnect. Curios 15 leaves its replacement slot maps empty on reload. Core populates the empty maps before Curios synchronizes them. One client wears two matching item cells and also carries one. The other wears a fluid cell and carries a matching spare. The fixture leaves pack bindings unchanged.
