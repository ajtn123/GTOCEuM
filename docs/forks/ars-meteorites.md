# Ars Meteorites

`mods/ars-meteorites` ports Ars Meteorites 1.2.0 (`9e8daee4`) to Minecraft 26.1.2. The Conjure Meteorites tablet builds a sphere of real, mineable blocks above an Ars Nouveau Ritual Brazier.

## Running a ritual

1. Supply Source and leave room above the brazier. The bottom of the sphere sits two blocks above the brazier and the top sits 12 to 22 blocks above it. The default mode fills air only. Obstructions reduce the yield and still cost Source.
2. Insert the tablet. For the [default stone mix](../../core/src/main/resources/data/gtoceum_core/meteorite_recipes/stone.json), skip the selector. For another mix, add one selector from JEI. The ritual consumes it.
3. For a space destination, run a World Data Scanner **on that body**. Put its Dimension Data on an Arcane Pedestal touching any face of the brazier. The server checks the exact record at startup and leaves it on the pedestal for reuse. A lunar record works for both Moon recipes and neither Mars recipe.
4. Optionally add the recipe's size ingredient. Each adds one block of radius, from 5 up to 10. Stone takes Source Gems. The [EV Robot Arm recipe](../../core/src/main/resources/data/gtoceum_core/meteorite_recipes/ev_robot_arm.json) takes EV Field Generators. Fruit pods can shift the center horizontally.
5. Start by hand or with redstone. Keep the destination chunks loaded. A shortage of Source or an unloaded target pauses construction. Mine the result normally.

## Yield and cost

Industrial mixes surround a weighted core with plain host rock. The core has radius `floor(4 × radius / 5)` and a stone center. At radius 5, 256 of the 515 positions roll for ore. At radius 10, 2,108 of 4,169 do. These are averages for clear space, before any mining bonuses.

| Selector | Destination | Source per position | Source at radius 5 | Expected ore blocks at radius 5 |
| --- | --- | ---: | ---: | ---: |
| None | Overworld | 1 | 515 | 3.7 |
| Iron Ingot | Overworld | 12 | 6,180 | 42.4 |
| Steel Ingot | Overworld | 29 | 14,935 | 85.7 |
| EV Robot Arm | Moon | 47 | 24,205 | 59.5 |
| EV Fluid Regulator | Moon | 165 | 84,975 | 130.7 |
| Tritanium Ingot | Pluto | 624 | 321,360 | 89.2 |

The brazier pays for each shell before placing it. Each active ritual can draw up to 2,500 Source and visit up to 64 positions per tick, testing at most 512 coordinates. The brazier saves the remaining payment and placement cursor even when a relay supplies Source. Optional Dark Rift mode can replace ordinary stone and soil inside the paid sphere. It skips block entities and protected or unbreakable blocks.

## Palette sources

[Pack settings](../pack/configuration.md#ars-meteorites) disable built-in recipes. Core supplies 34 industrial and 14 utility palettes. The fork supplies one obsidian recipe. Of these 49 recipes, 21 require a survey, covering two mixes for each of ten space bodies plus Saturn Ring stone. Overworld and Nether mixes need no survey. [Core](../../core/src/main/java/dev/gtoceum/core/api/mining/MeteoriteSurveys.java) connects the ritual and JEI to the scanner's exact item components. Core checks the world border, spawn protection and claims at the destination before starting and at each block during construction. Redstone can build in unclaimed space and within the brazier owner's claim. Hand-started rituals retain the initiator through a restart.

[The converter](../../scripts/port/meteorites.py) keeps GTOCore's selectors, size ingredients and utility recipes. Its `DEPOSITS` table chooses [Mineralogy veins](../../mods/gregtech-mineralogy/src/main/resources/veins) and sets richness and target Source per expected ore block. It combines vein weights, densities and mineral shares, then rounds the price per position up at radius 5. Each mix has a single native host. Main and band ores qualify. Specimens, trace entries, pockets and biome or region exclusives stay out. Ancient Debris uses its native Nether seam.

Mineralogy's [Saturn Ring feature](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/MeteoriteFeature.java) draws from the same loaded palettes through [Core](../../core/src/main/java/dev/gtoceum/core/api/space/SpaceDeposits.java). The survey requirement applies to summoning. Naturally generated meteorites can be mined on arrival.

## Building and checking

Run `.\dev.ps1 port-meteorites` with the original GTOCore sources and Mineralogy checked out after changing selected deposits. This reads the vein files directly. The [palette tests](../../scripts/tests/test_meteorites.py) check reproducibility, ore eligibility, Source prices and survey links. `.\dev.ps1 audit-meteorites` checks for progression shortcuts without flights.

`.\dev.ps1 build` builds the fork after Ars Nouveau. Alone, `.\gradlew.bat build` finds the JAR of the neighboring fork or takes another with `-Pars_nouveau_jar=<path>`.
