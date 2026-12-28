# Ars Meteorites

`mods/ars-meteorites` ports Ars Meteorites 1.2.0 (`9e8daee4`) to Minecraft 26.1.2. The Conjure Meteorites tablet grows a mineable body of blocks above an Ars Nouveau Ritual Brazier. One tablet and Source pay for one cast. The four pylons, attunement and survey record are reusable.

## Running a ritual

1. Supply a **Ritual Brazier** with Source. Leave the area above the target clear. Use a **regular compass** on the brazier for setup, even before inserting a tablet.
2. For [ordinary stone](../../core/src/main/resources/data/gtoceum_core/meteorite_recipes/stone.json), leave the adjacent pedestals empty. For any other mix, look up its attunement in JEI. Craft it once using its selector, binding ingredient, four Source Gems, two gold ingots and an amethyst shard. Put the attunement on an **Arcane Pedestal** touching a face of the brazier. Only one attunement can be present.
3. Space recipes also require **Dimension Data** from a World Data Scanner on that body. Place it on a second pedestal touching the brazier. Both Moon attunements take a lunar record. Leave the pedestals in place while the cast runs.
4. For larger sizes place four more Arcane Pedestals at the brazier's height, **three blocks** north, east, south and west. Put one GregTech field generator on each. These are the pylons. The weakest generator sets the maximum size and speed. A missing pylon gives basic capacity.
5. Choose a size in the compass screen. Set the horizontal offsets from the brazier in blocks, up to 32 in either direction. The screen previews the target, required height and Source range. **Save setup** binds the current mix, size and offsets to this brazier.
6. Insert a Conjure Meteorites tablet and choose **Save and start**, or start with an empty hand. Watch progress with the compass. Mine the result normally.

For example, an HV setup with the EV Robot Arm attunement and Moon record can summon Very Small, Small or Medium lunar meteorites. The EV Robot Arm and EV Field Generator go into crafting the attunement. Each of the four HV Field Generators stays on its own pedestal.

## Automation

Point a dispenser holding tablets into an empty, configured brazier. A pulse loads one tablet and starts a cast once the saved attunement, record and equipment are present. A busy or mismatched array leaves the tablet in the dispenser. For a preloaded brazier a direct redstone pulse also works. Holding the brazier powered pauses it, so release the signal.

Clear the previous meteorite before triggering the next cast. Occupied and protected positions still cost Source. Changing the mix requires saving again. The server checks the recipe and equipment and saves the shape, radius, orientation, mineral sequence, payment and construction cursor. Restore missing equipment to resume a stalled cast. A change to the active recipe's composition or price pauses it until the original recipe is restored.

## Size and throughput

| Weakest generator | Largest size | Radius of that size | Source/t | Positions/t |
| --- | --- | ---: | ---: | ---: |
| No complete array | Very Small | 4–7 | 250 | 4 |
| LV | Small | 8–10 | 500 | 8 |
| MV | Small | 8–10 | 1,000 | 12 |
| HV | Medium | 11–15 | 2,500 | 16 |
| EV | Large | 16–20 | 5,000 | 24 |
| IV | Large | 16–20 | 10,000 | 32 |
| LuV | Very Large | 21–26 | 25,000 | 48 |
| ZPM and above | Colossal | 27–32 | 50,000 | 64 |

All smaller sizes remain available. Radius is drawn once at startup. The middle of the range is more likely. For Medium the probabilities from 11 through 15 are 10%, 20%, 40%, 20% and 10%. The five shapes are round (40%), irregular (30%), elongated (15%), flattened (10%) and fragmented (5%).

The centre is two blocks plus the rolled radius above the brazier. No position extends beyond the selected size's maximum radius horizontally. For Colossal, reserve a **65 × 65** footprint from two to 66 blocks above the brazier. Flatter shapes may leave more clearance below. The maximum round body contains 137,065 positions.

## Yield and cost

Source is charged per position in the actual shape. A larger array buys capacity and throughput at the same price per expected ore for each mix. Industrial recipes allocate the nearest whole number to 256 weighted positions per 515 blocks. The centre stays plain rock. The weighted region grows from the inside, spreading any partial layer over the boundary. A round radius-five body has 256 weighted positions, and radius six has 460. Utility recipes keep their own distributions.

Examples below assume a clear, round radius-five body. Counts are averages before mining bonuses.

| Attunement ingredient | Destination | Source per position | Source at radius 5 | Expected ore blocks at radius 5 |
| --- | --- | ---: | ---: | ---: |
| None | Overworld | 1 | 515 | 3.7 |
| Iron Ingot | Overworld | 12 | 6,180 | 42.4 |
| Steel Ingot | Overworld | 29 | 14,935 | 85.7 |
| EV Robot Arm | Moon | 47 | 24,205 | 59.5 |
| EV Fluid Regulator | Moon | 165 | 84,975 | 130.7 |
| Tritanium Ingot | Pluto | 624 | 321,360 | 89.2 |

The brazier pays before placing each shell. For industrial mixes, it prepays at least the fraction of the total price corresponding to the ore rolls through that shell. Breaking the brazier just after the rich interior forms gives no discount. The remaining plain crust is already paid for. Utility mixes pay for the volume formed so far. The limits in the table are per cast. Across all worlds, [the server budget](../../mods/ars-meteorites/src/main/java/com/arsmeteorites/arsmeteorites/common/FormationBudget.java) allows up to 128 position visits, 2,048 column checks during placement and eight Source draw attempts per tick. A linked relay can supply Source. Shortages and unloaded target chunks pause construction. The default mode fills air. Optional Dark Rift mode can replace ordinary rock or soil, preserving protected and unbreakable blocks and block entities.

## Palette sources

[Pack settings](../pack/configuration.md#ars-meteorites) disable built-in recipes. Core supplies 34 industrial and 14 utility palettes. The fork supplies one obsidian recipe. Of these 49 recipes, 21 require a survey, covering two mixes for each of ten space bodies plus Saturn Ring stone. Overworld and Nether mixes need no survey. [Core](../../core/src/main/java/dev/gtoceum/core/api/mining/MeteoriteSurveys.java) connects the ritual and JEI to the scanner's exact item components. Core checks the world border, spawn protection and claims at the destination before starting and at each block during construction. Redstone can build in unclaimed space and within the brazier owner's claim. Hand-started rituals retain the initiator through a restart.

[The converter](../../scripts/port/meteorites.py) uses GTOCore's selectors and former size ingredients for the 48 [attunement recipes](../../core/src/main/resources/data/gtoceum_core/recipe/meteorite_attunement). It preserves the utility mixes. Its `DEPOSITS` table chooses [Mineralogy veins](../../mods/gregtech-mineralogy/src/main/resources/veins) and sets richness and target Source per expected ore block. It combines vein weights, densities and mineral shares, then rounds the price per position up at radius 5. Each mix has a single native host. Main and band ores qualify. Specimens, trace entries, pockets and biome or region exclusives stay out. Ancient Debris uses its native Nether seam.

Mineralogy's [Saturn Ring feature](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/MeteoriteFeature.java) draws from the same loaded palettes through [Core](../../core/src/main/java/dev/gtoceum/core/api/space/SpaceDeposits.java). The survey requirement applies to summoning. Naturally generated meteorites can be mined on arrival.

## Building and checking

Run `.\dev.ps1 port-meteorites` with the original GTOCore sources and the Mineralogy and Ars Meteorites submodules checked out after changing selected deposits. This reads the vein files directly. The [palette tests](../../scripts/tests/test_meteorites.py) check reproducibility, ore eligibility, Source prices, attunement components and survey links. The fork tests cover all 145 combinations of radius and shape, interrupted jobs and server budgets. The [array GameTest](../../core/src/gameTest/java/dev/gtoceum/core/MeteoriteArrayTest.java) checks the actual crafting results, physical arrangement, dispenser starts and brazier save data. `.\dev.ps1 audit-meteorites` checks for progression shortcuts without flights.

`.\dev.ps1 build` builds the fork after Ars Nouveau. Alone, `.\gradlew.bat build` finds the JAR of the neighboring fork or takes another with `-Pars_nouveau_jar=<path>`.
