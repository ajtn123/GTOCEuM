# Organs and implants

GTOCore lets players replace their body parts and install wings and implants with a handheld Organ Modifier. There are currently no plans to port this system or add genetic modifications for players. This page records what it does, which features the pack lacks without it and what to know before revisiting the decision.

The descriptions come from GTOCore's registry, recipes, quests and text at `7c444ff6`. The effects run in the private GTOLib. Ranges, damage, energy use and most of the split of effects between tiers are not in the public source.

## Upstream behavior

### Body organs

There are nine slots: eyes, lungs, heart, liver, spine, two arms and two legs. Players start with Sprout organs, and empty slots are refilled with them on respawn. Tiers I to IV are assembler recipes made from motors, robot arms, sensors and circuits. Tier I is an MV recipe. A set counts as complete when all nine organs are at that tier or higher.

- **Upgrades:** armor, toughness, maximum health, reach, movement speed, lower hunger, water breathing, poison and wither immunity, hazard immunity, unlimited carry weight, flight and flying through blocks. Speed needs both legs at the same tier.
- **Immunity:** a full tier IV set ignores all damage once the team has researched the Cybernetic Exoskeleton.
- **Missing organs:** each one lowers maximum health and adds its own penalty.

| Missing part | Penalty |
| --- | --- |
| Eyes | Blindness |
| Lungs | Suffocation |
| Heart | Instant death |
| Liver | Poison |
| Spine | Cannot move or jump |
| Arm | Four fewer hotbar slots |
| Leg | Hopping only with one missing, no movement with both missing |

On a planet above the set's tier, damage grows every second until the player dies. The quests name these destinations but give no organ tier for Mars:

| Full set | Destinations it adds |
| --- | --- |
| Tier I | The Moon |
| Tier II | Venus, Mercury and Ceres |
| Tier III | Io, Ganymede, Enceladus, Titan, Pluto and Glacio |
| Tier IV | All others |

### Wings

Four slots hold wings, which are used in slot order and only wear or drain in the air.

| Wing | Flight time |
| --- | --- |
| Manasteel | 15 minutes of durability |
| Fairy | 4 hours of durability |
| Mechanical | 32 hours on a full EV charge, recharged by the wireless energy network |

### Implants

There are 18 implant slots. All implants except the Mind and Drone Operation Implants run on a battery that the team's wireless energy network recharges.

| Implant | Recipe tier | Function |
| --- | --- | --- |
| Mind | MV | Shows monitor components on an editable HUD. Every player receives one on first joining. |
| Current Vision | MV | Shows the peak current of nearby cables, colored by load. |
| Team Marker | MV | Places a temporary marker that teammates see through walls without an implant. |
| Drone Operation | HV | Adds HUD panels while the player pilots a drone. Needs the Mind Implant. |
| Fault Vision | HV | Outlines nearby stopped machines through walls. A HUD list gives the reasons. |
| Stock Sense | HV | Shows the ME stock of the targeted block or dropped item on the HUD, and whether it can be crafted. |
| Tool | HV | Uses a wrench, screwdriver, crowbar, soft mallet, hammer or wire cutter with anything in hand. |
| Remote Touch | EV | Shows the targeted machine's status on the HUD and starts or stops it from a distance. |
| Restock | EV | Tops up partial inventory stacks from the ME network. |
| Beam | EV | Fires a continuous damaging beam. |
| Tether | EV | Drags a mob or player, then flings it. Bosses are immune. |
| Charge Cannon | IV | Fires a charged explosive shot that does not break blocks. |

Stock Sense and Restock need a linked wireless terminal in the inventory. The HUD parts of Fault Vision, Stock Sense and Remote Touch need the Mind Implant.

### Organ food

Sprout organs can be eaten raw, cooked or as a feast made from a whole body. Most give a short effect that suits the organ. They remember their original owner, and eating one announces it on the server. Players can feed organs to dogs, chip a tooth on a metal organ or reject an organ taken from someone else. Two statistics and three achievements track the habit.

## What the pack lacks

These features have no equivalent in the pack:

- organ slots with penalties for missing parts
- planet access by body tier
- the Tether, Beam and Charge Cannon
- the Tool, Remote Touch, Fault Vision, Current Vision and Stock Sense implants
- team markers visible through walls
- the Mind Implant's HUD, which also displays data from GTOCore's [monitors](items-and-blocks.md#not-in-core)
- immunity to all damage
- flying through blocks, which the pack [excludes](items-and-blocks.md#not-in-core)
- organ food

The drones in the pack only perform maintenance and orbital work. Players cannot pilot them, so the Drone Operation Implant would have nothing to control.

## What the pack uses instead

Costs, tiers and strength differ from the organs.

| Organ feature | In the pack |
| --- | --- |
| Flight | [Jetpacks from LV and creative-style flight at LuV](../pack/transportation.md#local-travel) |
| Reach and speed | Block reach, speed and movement speed modules from the Equipment Foundry |
| Armor and health | Energy shield and regeneration modules |
| Water breathing and night vision | Air supplier and night vision modules |
| Poison and wither immunity | Cleanse module, which removes harmful effects for EU |
| Hazard immunity | PPE module |
| Lower hunger | Auto-eat module |
| Planet protection | [Team surveys, sealed suits and oxygen](space.md#life-support) |
| Restock Implant | Restock on AE2 wireless terminals |
| Prototype heart in the exoskeleton scan | [Bioware processor](../progression/research.md) |

No survival production route depends on the organs. The [recipe report](../generated/left-out-recipes.md#package-gtoorganitems-does-not-exist) lists the skipped recipes.

## If this is revisited

- The factory implants fill the clearest gap: Fault Vision, Current Vision, Stock Sense, Remote Touch, Tool and Team Marker. They could be Equipment Foundry armor modules, which need neither organ slots nor the Organ Modifier.
- The Mind Implant's HUD shows GTOCore's monitor components. The monitor system is [All Rights Reserved](../LICENSING.md#sources), so a HUD needs components of its own design.
- A planet gate by body tier would sit on top of the existing survey, drive and suit requirements. Decide which of them it replaces first.
- Values from GTOLib have to be chosen again or observed in the original pack.
- The original quests ask for full organ sets in the Beyond the Stars chapter and offer wings and tier IV organs as flight options in the Tips chapter. Replace those tasks when writing the pack's versions.
