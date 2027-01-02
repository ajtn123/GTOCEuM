# Survival route

The audits read the recipes, drops and machines that the staged pack loads and look for a way from an empty inventory to every goal. Run `.\dev.ps1 verify-pack` once to export them. After that the audits need no game.

Nobody has played the whole route in one run yet.

## First crafting table

1. Break gravel for three flint and leaves for two sticks. Gravel can be placed and broken again.
2. Stack one flint over one stick in the inventory grid for the Farmer's Delight knife. Cut short grass with it for plant fiber. If a cut gives wheat seeds, try again. Shears keep the grass.
3. Place two flint across the top row, then plant fiber and a stick below, for the GregTech flint axe.
4. Fell a tree, turn the logs into four planks and fill the inventory grid. Normal difficulty uses vanilla's crafting table recipe.

`.\dev.ps1 verify-space --reuse --start-only` checks these steps in a fresh world. It collects real drops near spawn and crafts with each result. It does not check walking, harvest time or monsters.

GregTech prepares its loot tables before Minecraft loads the loot registry. If they come with the recipes instead, ores drop nothing until the first `/reload`. `gto_recipes` checks ore drops before a reload.

## Stages

A full `verify-pack` checks 19 builds, from a workbench to the Eye of Harmony. `.\dev.ps1 audit-survival --check` repeats that on the last export.

Both checks fit each rated reactor charge into the [factory's fluid hatches](factory.md#lining-the-large-chemical-reactor).
Each feed and product gets a separate tank. If a charge overflows, the error gives its
recipe ID, the amounts and the available tanks. The JSON report lists both layouts
under `reactors`.

The chemistry checks also remove alternate suppliers to prove the LV salt and nitrogen
lines, the HV route to PTFE and the first 17,690 K coils. Six charges use Amprosium
before any Neutronium can be recovered. The audit withholds all Neutronium dust,
tiny dust, plates, ingots and melt for this last check.

The Blacklight needs a europium spring. The Reaction Furnace can make europium
dust by EV, but the pack sets its [blast temperature](../../core/src/main/java/dev/gtoceum/core/common/data/material/GTMaterialExtend.java)
to 9,602 K. At LuV, fuse neodymium and hydrogen, cast the europium into an ingot
and make a long rod for the Bender. The [field test](../core/ores.md#field-clues)
in the Mineralogy chapter uses this same item.

Keep the Blacklight for benzyl chloride, krypton difluoride, TEMPO and
polyacrylamide. Benzylamine needs the benzyl chloride. The all-vanadium
anode and hydrogen-vanadium cathode both need TEMPO.

The [LuV check](../../scripts/audit/survival.py) disables both recyclers for
the sturdy machine casing. Its frame is tungsten. The check requires the
fusion and casting steps, the Blacklight craft, all seven jobs and the two
large reactor copies. It keeps the first supply independent of casing scrap.

Electroplating and flow-cell charging require two compatible electrodes. The export
asks the controller's pairing code for the scaled inputs, joint products, voltage and
duration of each valid membrane choice. A half recipe can satisfy a milestone only
when that pair runs. The audit checks every registered electrode and discharge
even when another source supplies the same product. It reports distinct pairs
separately from their usable membrane grades. Rotor coatings also require an assembler that produces the
undamaged base accepted by the coating recipe. A generic rotor cannot substitute.

Flow-cell discharge needs a charged electrolyte, a membrane hatch with a usable
membrane and an output hatch rated for the full EU/t. The graph checks access to
these parts. The machine tests cover separate input banks, component matching,
blocked outlets and parallel wear. Refresh older exports with `verify-pack` before
checking these routes.

The mining report reads ore drops from the installed veins, rare pockets and deposit
bands in the Pelara Mirror, Rings of Velis and Lumen. Silk Touch is a separate
route. The Integrated Ore Processor also offers recipes for forms that have no natural
source. Indium, tellurium, rubidium, enriched naquadah, adamantine compounds and
rare earth metal must still have a route to their dust. The audit lists the unused
ore variants separately and fails on a new missing ore or a missing machine.

| Stage | What to make | What the check requires |
| --- | --- | --- |
| Stone | Knife, axe, workbench, stone pick, furnace | Real drops up to the workbench, then loaded recipes |
| Bronze | Copper, tin and bronze, a boiler, alloy smelter, macerator, Primitive Blast Furnace | Water, fuel and the low-pressure machines |
| ULV | Brick Kiln and hatch, the six ULV components, the first LV turbine and electronic circuit | Steam only. It can run nominal LV recipes for glass and steel. |
| LV | A turbine, hull, assembler and storage | A basic circuit, a motor, the ULV Super Chest and Tank |
| MV | Electric Blast Furnace, Dark Steel | A hull, motor, scanner, Precision Steam Mechanism and the [issued spatial cell](../core/portable-cells.md#standard-issue) |
| HV and AE2 | [Pelara Mirror](../core/ae2.md#pelara-mirror) and suspicious Sky Stone | A whole ME network with autocrafting, wireless terminals and two [teleportation endpoints](../pack/transportation.md#me-teleportation) with a Quantum Bridge |
| ME expansion | Faster processing and pattern editing | A tier III speed card and interface and the Pattern Content Access Terminal |
| EV and Lunea | Pelara Orbit, the Quantum Eye, Satellite Control Center, survey of Lunea | The flight equipment and fuel without landing on any planet |
| IV | Recording assembly templates | Motor, scanner, Recipe Exporter, MK I crystal, Rocket Assembler |
| LuV | Better chemistry and assembly | Motor and Chemical Plant |
| ZPM | HPCA, optical link, data center | Motor, computing and cooling parts, both hatches, MK II crystal, sampling station |
| UV | A UV scanner for wetware, a tier 6 drive, a station in Pelara Orbit | Motor, elevator controller, Orbital Fine Materials Factory, also without anything the elevator gives |
| First elevator | Controller, 18 mechanical casings, four supports, module base, power module, two hatches | A UHV motor, HV input bus, UV energy hatch and 256 spools, which stay in the bus |
| UHV | A UHV scanner from two UV scanners | Scanner, MK III crystal, UHV fusion, Stellar Forge |
| UEV to OpV | A motor per tier and more computation. Two UXV energy hatches on each multiblock make the [first OpV cable](../core/materials.md#parts-of-uev-to-max-machines). | The motors, MK IV at UIV, MK V at OpV, UEV fusion, Gravity Bending Device |
| Cosmic | Hatches for high current, both assembly lines | MAX motor, Eye of Harmony, Hyperdimensional Drone |

With no grants the audit reaches all assembly recipes, research nodes, scan targets and destinations. It also requires the twelve relics and the mead for [Alfheim](../core/magic.md#entering-alfheim), and it fails if Gaia Spirits have a source without the Guardian.

## Power for the last catalysts

A single OpV hatch can supply enough EU/t and still leave the machine at OpV.
Fit a second OpV energy hatch to reach the MAX recipe tier. Keep both hatches at
the same voltage under the pack's [dual chamber setting](../pack/configuration.md#gregtech).
The current ratings can differ.

| Product | Machine | Hatches | Base EU/t | Ticks |
| --- | --- | --- | ---: | ---: |
| Spacetime Catalyst | Large Crystallization Chamber | 16 A OpV and standard OpV | 8,053,063,680 | 1,200 |
| Infinity Singularity | Quantum Force Transformer | 64 A OpV ME and standard OpV | 32,212,254,720 | 200 |
| Eternity Catalyst | Large Chemical Bath | 16 A OpV and standard OpV | 8,053,063,680 | 1,600 |

For the Spacetime Catalyst, look for GT8's `gtceu:large_autoclave` in JEI.
Core's `gtoceum_core:large_crystallization_chamber` is the Precision Cooling
Section, a fitting for growing crystals.

The [machine test](../../core/src/gameTest/java/dev/gtoceum/core/CatalystPowerTest.java)
checks the two sockets and the energy drawn by each charge. Supply the ME hatch
from an [ME power network](../core/power.md). The test fills the buffers directly.

The [tier audit](routes.md#reading-a-missing-tier) stops at 2,147,483,648 EU/t
when you ask for MAX. A high-current machine can run larger charges. The Spacetime
Catalyst, Transcendent Metal and Hypogen Coil need up to 8,053,063,680 EU/t in
their supply chains. The first Eternity Catalyst also needs an Infinity Singularity,
so budget for the transformer's higher draw even though the bath itself costs less.

## The first Lunea flight

Pelara Orbit is open before any survey. Its zero gravity makes the Quantum Eye for the Satellite Control Center. The survey uses up the satellite and 16,000 mB of fuel.

Pack 2,000 mB of Rocket Fuel for the round trip, separate from the survey.
Put 1,000 mB in each of two cells. Load one cell on Pelara and keep the
other for the return launch. Fill the helmet's first oxygen module with
1,200 mB of oxygen from a water electrolyzer.

On both descents, hold **Jump** (Space by default) to brake as soon as
you board the lander. Keep holding it until touchdown.

`.\dev.ps1 verify-flight` flies the round trip in a client, and `verify-space` checks the oxygen and mines Lunea ore on a server. The [test descriptions](../DEVELOPMENT.md#tests) say what each supplies for free.

## Coins

Treasure chests in dungeons, igloos and shipwrecks can hold copper coins: one to twelve in dungeons, one to eight in the others. Eight coins make one of the next kind and back again, from copper over cupronickel, silver, gold, osmium, naquadah, amprosium, adamantine and infinity to neutron. The optional scan for Virtual Coin Currency takes a gold coin, so 512 copper coins.

## Jobs without a route

The survival audit lists 59 Core jobs outside the building catalog with no route. It fails on an unclassified gap.

| Jobs | Reason |
| ---: | --- |
| 1 | The Magebloom mesh, whose carbon fiber has no source in GTOCore either. Nothing uses the mesh. |
| 36 | Three Integrated Ore Processor programs each for the block and raw forms of the six process materials listed above |
| 15 | Three programs each for raw Alien Algae, Bloodstone, Starmetal, Uruium and Vibranium |
| 7 | Items made from command blocks |

The `building base block` group lists one-way [building recipes](../ARCHITECTURE.md#building-blocks)
whose only missing input is the registered source block in the catalog. The building GameTest checks
the output and quantity using that block at the crafting table or stonecutter. The survival graph still
requires a route to the source before counting the recipe as reachable.

The [chemistry route comparison](routes.md#compare-two-runs) also checks feeds outside
Core. It finds the same 34 historical jobs without a first supply up to MAX in both packs.

| Jobs | What is missing |
| ---: | --- |
| 24 | Four ore grades for each of the six process materials. These jobs are separate from the Integrated Ore Processor programs above. |
| 2 | Tuff dust and gallium sulfide dust for the two splits below |
| 1 | Hot Uelibrium for cooling. All 62 jobs that yield Uelibrium already require it in some form. |
| 7 | More power somewhere in the chain. The [two catalysts](#power-for-the-last-catalysts) and the hot ingots of Hypogen, Chaos Infinity Alloy, Eternity, Hexaphase Copper and Shirabon become available when the audit allows higher rates. |

The first 27 jobs still lack an initial input with the power limit lifted. Mineralogy does
not generate tuff-host ores, and the quest takes a block of tuff. The pack's waste
tower yields trinium sulfide where GT8 alone can recover gallium sulfide. Neither
split gates progression. By EV, sphalerite electrolysis supplies gallium, crushing
deepslate cobaltite supplies sulfur, primitive steel production supplies ash, and
stone dust separation supplies potassium feldspar.

Some routes that are easy to miss:

- Hydrogen deuterium comes from mixing 1,000 mB each of hydrogen and deuterium. Separating it gives the same back, so it is no first source of deuterium.
- A crystallizer at 5,200 K grows semiconductor-grade diamond from an exquisite diamond, a diamond seed, hydrogen and helium. A tiny dust of boron, phosphorus or silicon gives the doped gems. An autoclave turns each of the four exquisite gems into seeds.
- The villager egg for the biochemical reaction drops through Apothic Spawners' Capturing enchantment.
- Scrap boxes in the Recycler can give Zero Point Module fragments. 64 make a module.

## Using the audits

| Command | Use |
| --- | --- |
| `.\dev.ps1 audit-survival --check` | The 19 builds and the jobs without a route. `--json` lists amounts, times and recipes. |
| `.\dev.ps1 audit-survival --tier EV moon_data_chip` | The route to an item up to a voltage |
| `.\dev.ps1 audit-survival --bill 256 nanotube_spool` | The material for a number of items |
| `.\dev.ps1 audit-progression --check` | A stricter look at core's own recipes. It assumes that other mods supply their items. |
| `.\dev.ps1 audit-progression --bill 1 rocket_drive_1` | Amounts for one batch. `--expected` plans with average yields, `--exclude-machine` leaves a machine out. |
| `.\dev.ps1 audit-supply --baseline cosmic_mainframe` | What is missing directly before an item. `--sources` names inputs that would open the route. |
| `.\dev.ps1 audit-routes --check` | [Compare active GT recipes](routes.md) across a reload or review a migration. |
| `.\dev.ps1 audit-cycles` | [Loops that make material](balance.md#material-loops) |

Items may leave out the namespace. Fluids start with `fluid/`.

**What counts as a route:** every ingredient has a source, a machine that can run the recipe exists, its power, dimension and conditions are within reach, the research is unlocked and its template can be recorded. A loop cannot supply its own first item.

**What a bill does:** it rounds up whole operations, shares side products and counts tools once. It takes the first route it finds, which is not the cheapest, and shows machine time without overclocks.

**What no audit sees:** item components, space for machines, walking, fights, tool wear and the real throughput of a factory. The [factory plan](factory.md) comes closer, because it carries stock from stage to stage.
