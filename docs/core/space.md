# Space

Core connects GTOCore's space progression to [Stellaris](../forks/stellaris.md) and Far Orbits: 15 worlds and 12 orbits with tiers, surveys, fuels and hazards. Tests: `gto_space_progression`, `gto_satellite_center`, `gto_elevator`, `gto_dyson`, `gto_harmony`, `gto_harmony_bulk`, `gto_platform_deployment`. `verify-space` checks fresh worlds and `verify-flight` a real flight to Lunea.

## Star chart

The [pack translations](../../localization/README.md#planet-names) use the names below on the star
map, survey chips, machines and quest pages. The star systems, Lumen and Viridia have the same names
in code, commands and saved dimensions. The other worlds keep the IDs of Stellaris and Far Orbits there.
For example, `/gto_space gas io` queries Pyren. Pelara is `minecraft:overworld`.

| System | 中文 | Star | System ID |
| --- | --- | --- | --- |
| Lumen System | 流明星系 | Lumen · 流明 | `lumen` |
| Isen System | 凝辉星系 | Isen · 凝辉 | `isen` |
| Sylven System | 风栖星系 | Sylven · 风栖 | `sylven` |

| System | Destination | 中文 | Body ID | Drive | Orbit |
| --- | --- | --- | --- | --- | --- |
| Lumen | Pelara | 云汐星 | `earth` | Home | Yes |
| Lumen | Lunea | 汐月 | `moon` | 1 | — |
| Lumen | Ravia | 赤原星 | `mars` | 2 | — |
| Lumen | Vespera | 烟霞星 | `venus` | 3 | Yes |
| Lumen | Ardis | 灼岩星 | `mercury` | 3 | Yes |
| Lumen | Lithen | 岩屿星 | `ceres` | 4 | Yes |
| Lumen | Pyren | 熔潮 | `io` | 5 | Yes |
| Lumen | Neris | 冰澜 | `ganymede` | 5 | Yes |
| Lumen | Nivelle | 雪泉 | `enceladus` | 6 | Yes |
| Lumen | Ambrin | 雾珀 | `titan` | 6 | Yes |
| Lumen | Noxara | 暮雪星 | `pluto` | 6 | Yes |
| Lumen | Rings of Velis | 绫光星环 | `saturn_ring` | 6 | — |
| Lumen | Lumen | 流明 | `lumen` | 7 | Lumen Orbit · 流明轨道 |
| Isen | Glacio | 霜原星 | `glacio` | 7 | Yes |
| Sylven | Viridia | 翠微星 | `viridia` | 8 | Yes |

Pyren and Neris orbit Orvane (岚海星, Jupiter). Nivelle and Ambrin orbit Velis (绫光星, Saturn).
The rings have their own destination. The gas giants have no landing sites. Caelis (苍岚星, Uranus)
and Nerion (深蓝星, Neptune) appear in paintings.

## Pelara

The normal world preset aims for 70% ocean biomes with Terralith and Lithostitched. Sea
level stays at Y=63. In [`scripts/port/space.py`](../../scripts/port/space.py),
`pelara_continents(0.20, -0.28)` places the shoreline and the edge of the continental shelf.
Both numbers are coordinates in the original continentalness noise. Run `port-space` after
editing the curve. The installed mods supply the biome list and all other terrain settings.

At startup [PelaraTerrain](../../core/src/main/java/dev/gtoceum/core/api/space/PelaraTerrain.java)
walks the normal Overworld noise router. It makes local copies only of the branches that
depend on continentalness. The biome sampler, preliminary surface, aquifers and terrain all
use the same coastline. Other planets still use the original density functions. Ore and
structure settings stay the same, though new terrain changes where deposits are exposed.
Existing chunks keep their terrain. Use a new world to see uninterrupted coastlines.

The 70% curve averaged 69.9% ocean across 16 seeds. Four detailed samples used seeds 271828,
1234, 7919 and 987654321. Each sampled a 14,336-block square centred on the origin every
32 blocks at surface climate depth. River and lake water does not count towards ocean area.
With four-way adjacency, the largest sea averaged 90.9% of the ocean samples. Ocean biomes
spanned both axes in all four maps. Sea ice and small islands may still block a boat.

## Viridia

Far Orbits generates Viridia, GTOCore's Barnarda C, with breathable air, stone and eight local biomes
under `stellaris_far_orbits:viridia/`. It reads the biome and tree definitions from the
installed game and Terralith at startup. Both clients and servers need Terralith 2.6.2 or
later and Lithostitched 1.8.1 or later. The climate bands and surface rules come from
[`scripts/viridia.py`](../../mods/stellaris-far-orbits/scripts/viridia.py) in Far Orbits.
Use its `port_gto_worlds.py` to rebuild the dimension and noise settings.

| Habitats | Source | Base water output |
| --- | --- | --- |
| Yosemite Lowlands, Blooming Valley, Cloud Forest | Terralith | 25% |
| Orchid Swamp | Terralith | 80% |
| Warm River | Terralith | 100% |
| Beach, Lukewarm Ocean, Deep Lukewarm Ocean | Minecraft | 100% |

Core's three `gtceu:water_pump/` biome tags assign these yields without enabling structures.
Run `port-space` after editing the pump groups in [space.py](../../scripts/port/space.py).
Precipitation still gives the usual 50% bonus. The planet omits vanilla ores and ore veins,
geodes, fossils, monster rooms, Apotheosis boss dungeons and rogue spawners. Mineralogy
still places [eight veins](../../mods/gregtech-mineralogy/src/main/resources/veins/viridia)
in ordinary stone.

Only the standing oak and large oak in the lowlands grow Viridia logs and leaves. Birch,
spruce, fallen logs and the trees of other habitats keep their original blocks. Pelara uses
the original Terralith trees. Harvest a sapling from the leaves to regrow the local species
or use shears to collect the leaves. Each log yields four planks. Far Orbits supplies the
log, leaves, sapling and planks. Core adds the 23 building blocks, including the mosaic,
stripped wood, shelves and both signs. The two incubator recipes still require 64 logs each.

## Reaching a world

1. **Drive:** build the drive of the world's tier and a planet scan satellite. Tiers 1 to 6 use the assembler, tier 7 the assembly line and tier 8 the assembler module of the Space Elevator.
2. **Survey:** put satellite, blank planet data chip, drive and 16,000 mB of fuel into the Satellite Control Center and choose the world's circuit. For Lunea that is circuit 1, a tier 1 drive and Rocket Fuel. After 6,000 ticks the chip has the data. The drive stays for the rocket.
3. **Unlock:** a team member's GregTech scanner reads the chip in 600 ticks at 120 EU/t. That unlocks the world and its orbit for the team and returns a blank chip.
4. **Fly:** install the drive at the engineering station. A drive also covers lower tiers. Bring a debris deflector to the Rings of Velis and a thermal and radiation shield to Lumen or its orbit. Flights back to Pelara need no drive, and creative players skip all checks.

Make a Quantum Eye in the zero gravity of Pelara Orbit. The control center needs it in its HV field generator.

**Commands:** `/gto_starmap`, or **Star map** in the rocket's screen, shows each world with its requirements and the next missing survey. `/gto_space` lists tiers, circuits and discoveries, `/gto_space gas io` the gases of an orbit, and `/gto_space mining 1 14` or `drilling 1 1` the results for a drone tier and circuit. Operators have `/gto_space unlock <player> <body>`.

### Rocket fuel

The drive selects the fuel. A tank holds 3,000 mB and 1,000 mB more per drive tier. A launch costs 1,000 mB with tier 1 and 250 mB more per tier, whatever the distance.

| Drive | Fuel |
| --- | --- |
| 1 | Rocket Fuel |
| 2 | RP-1 |
| 3 | Dense Hydrazine Fuel Mixture |
| 4 | Rocket Fuel CN3H7O3 |
| 5 | Rocket Fuel H8N4C2O4 |
| 6 | Cryogenic Rocket Fuel |
| 7 and 8 | Stellar Energy Rocket Fuel |

### Life support

- **Oxygen** from a GregTech electrolyzer goes directly into the helmet module or a room distributor. A filled Stellaris helmet works with NanoMuscle and QuarkTech armor.
- **Temperature:** above 60 °C or below −50 °C, an open suit takes 2 damage a second. A sealed suit or a pressurized room protects.
- **Rings of Velis:** NanoMuscle or QuarkTech with a charged battery in the chestplate, at 25.6 EU/t. Without it, radiation does 2 damage a second.
- **Lumen and its orbit:** QuarkTech at 102.4 EU/t, else 4 damage a second.

A pressurized room with a solid roof protects from radiation too. Passengers of a rocket are safe on the way, but its shields do not help after landing.

### The first flight

The satellite is made at HV: two sensors, four cadmium batteries, two emitters, two advanced power thrusters, two solar panel covers, a robot arm, four stainless steel rods, 16 plates and 1,152 mB of PVC. The tier 1 drive takes a sensor, an emitter, four thrusters, eight small steel fluid pipes, 12 tier 1 heavy-duty plates and 2,304 mB of aluminium.

Craft the suit and its tier 1 oxygen module, and fill the helmet. The rocket needs an engineering station, eight titanium ingots, a nose cone, four fins, an engine and tanks, and a launch pad of titanium plating. Take Rocket Fuel for the survey and both flights.

## Stations

Build in an orbit that has a [world](#reaching-a-world). A Space Station controller with HV power, a docking module and an environmental maintenance module must touch each other in a chain, all of one team and loaded. Use any module to inspect the station.

- A standard core supports four blocks with itself, a large one 16. Each extension adds four, up to 32. Two cores in one station block each other.
- The core uses 32 EU/t and 12 EU/t per block. A station energy converter with UXV power halves processing times.
- Environmental maintenance is for machines. Players still need life support.

**Orbital machines** need a dock beside their controller, and power and hatches of their own: Planetary Gas Collector, Space Drone Dock, Orbital Smelting Facility, Orbital Fine Materials Factory, Orbital Nanoprecision Processing Chamber, Space Bio Research Module and Space 3D Printer. Work pauses without the station and goes on when it is back. The smelter only takes zero-gravity recipes.

**3D printers** need a cleanroom, the material and a Data Disc. Make the first part from bent plates in the Laser Welder and scan it with a blank disc, which uses both up. The printer keeps the disc. The six shapes are the housings of motors, pumps, pistons, emitters, sensors and field generators.

## Solar power

A ground station takes a hull (HV, IV or ZPM) and four panels, and the sail controller for orbits two station control casings more. Nine panels need a free roof.

Energetic, pulsating and vibrant arrays multiply the world's solar value by 1, 4 and 16. A ground array gives 15 times that in EU/t in full daylight. A sail gives 16 times that and uses a quarter of the value in mB of distilled water per second. An energetic sail in Pelara Orbit gives 512 EU/t for 8 mB.

| Place | Value | Energetic array |
| --- | ---: | --- |
| Rings of Velis | 14 | Up to 210 EU/t by daylight |
| Lumen | 256 | 3,840 EU/t, always |
| Lumen Orbit | 512 | 8,192 EU/t with a sail and 128 mB of water |

These three values are choices of the pack. With 64 Daybloom Motifs in a bus and a Mana Pool two blocks below the controller, the array makes mana instead, one per EU.

## Space Elevator

Elevator, assembler and resource module are 3×3×3. A module's controller stands three blocks beside the elevator's, at the same height and facing the same way, and each has its own power.

- **Elevator:** runs at UV on a world with an orbit and keeps 256 nanotube spools in its bus. Its power module limits the modules' recipes. Upgrades II to V need research.
- **Assembler:** makes the three space probes and other late parts. The interstellar drive (tier 8) takes a tier 7 drive, a wetware mainframe, Glacio air and UV parts, and leads to Viridia.
- The **Resource Module** takes 16 reusable drones, a circuit and rocket fuel. MK I drones on drilling circuit 1 can return 1,000,000 mB of hydrogen for 10,000 mB of Rocket Fuel. Ore deliveries follow the team limit below.
- **Interstellar Engineering Module:** stands opposite a working module. With a data crystal in the team's data holder, 18 units of work at UV give a point, twice as many with a powered connector in orbit above the elevator.
- **Road of Heaven** is the large elevator with 1,024 spools. It supports the mega assembler, mega resource module and mega assembly line. The eightfold parallel bonus for each additional module tier applies to assembly and fluid jobs.

**Ore deliveries** share one team allowance across all dimensions, including mega modules. One shipment
can arrive every 6,000 game ticks (five minutes at 20 TPS). The module reserves the slot when it spends
fuel. The timer starts on delivery. An abandoned reservation expires after 6,000 ticks. A paid job
that resumes after another delivery waits for the next opening. Mining disables batching and parallels.

| Circuit | Minimum drone | Cargo | Blocks |
| ---: | --- | --- | ---: |
| 14 | MK I | Alien Algae | 20 |
| 26 | MK III | Uruium | 60 |
| 27 | MK III | Bloodstone | 64 |
| 31 | MK V | Vibranium | 64 |
| 32 | MK VI | Starmetal | 60 |

**Travel:** put an elevator connector into a powered station at the same X and Z, with two free blocks above. Sneak-use either end with an empty hand. Both ends must be loaded. It takes no fuel.

A shield hatch with a laser input also gives a workspace in orbit to machines that accept it.

## Dyson sphere

The Launch Silo stands on a world. A launch takes 64 Dyson Swarm Modules, 512 CWU/t and 31,457,280 EU/t for 50 ticks per unit of distance: 200 ticks from Pelara, 7,900 from Noxara. All teams of a galaxy share its sphere of up to 100,000 launches. `/gto_space dyson` shows it.

The Receiving Station takes a computation hatch on top, one fluid input and up to eight outputs. For N launches it needs:

- floor(√N) mB of Gelid Cryotheum per second
- max(1, floor(N × distance / 10)) CWU/t

Each launch gives one MAX voltage of power. The distance is in quarters of an astronomical unit from the star, at least one, with [JPL's orbits](https://ssd.jpl.nasa.gov/planets/approx_pos.html) and [NASA's for Ceres](https://science.nasa.gov/dwarf-planets/ceres/facts/). Glacio counts as 1 AU and Viridia as 0.3 AU.

Running it damages the sphere. Above 60% damage the power falls and the station gives a redstone signal. The next launch repairs instead of adding. At 100% a launch is lost. Only one station or boosted probe can use a sphere at a time.

The silo's recipe takes GregTech's energy clusters for the Extremely MAX Battery.

## Gas, ore and probes

- [Mineralogy’s collection table](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Atmospheres.java) covers three GT8 atmospheres, four planetary surface recipes, six remote recipes and 13 circuit choices for the Planetary Gas Collector.
- **Debris:** the Space Drone Dock has recipes for six drone tiers in each of three galaxies.
- **Space Probe Receiver:** in orbit with 9×9 free blocks above. Circuit 1 gives Heavy Lepton Mixture, 2 Starlight and 3 Cosmic Element, for better probes each. A free sphere of at least 200 launches multiplies the result by its full hundreds.
- The **Planetary Mining Network** manages 24 [physical sites](mining.md) and runs up to four heads. It checks Dimension Data for remote destinations and pauses excavation while an ME Output Bus still has items to transfer.

### Ores and deposits

Mineralogy's [Stellaris pack](ores.md#planetary-pack) adds 79 veins across 12 other worlds and
one titanium vein on Pelara. Eleven planetary stones have their own ore prefixes. Viridia
uses normal stone. Glacio also accepts deepslate and has no bedrock fluid deposit. The
[Noxara vug](../../mods/gregtech-mineralogy/src/main/resources/veins/pluto/violet.json)
contains Certus Quartz. Mineralogy supplies [20 planetary reservoirs](../../mods/gregtech-mineralogy/src/main/resources/reservoirs) alongside eight GT8 base reservoirs. GT8 tracks their depletion.

Pelara titanium gets its own draw. On Lunea, desh, iron and titanium share a separate draw.
A [satellite survey](mining.md) forecasts large deposits. Physical excavation recovers whatever is
actually present. The Eye of Harmony's industrial reward list excludes specimens, biome-only veins
and explicit blocks such as native Stellaris ores. Edible cheese has no dust or industrial processing chain.

Far Orbits supplies both layers of the [Rings of Velis](../../mods/stellaris-far-orbits/src/main/resources/data/stellaris_far_orbits/worldgen/noise_settings/saturn_ring.json).
The surface yields `stellaris_far_orbits:saturn_ring_grunt` directly. The underlying
`stellaris_far_orbits:saturn_ring_stone` macerates into four of the same fragments.
The chemical bath consumes one fragment and 100 mB of sulfuric acid for one Asteroid Fragment Dust
and 100 mB of titanyl sulfate. The bath takes 400 ticks at 1,920 EU/t.

- The Pelara Mirror has the Anima Tree Leyline, Pelara two crystal dikes and Alfheim seven livingrock veins.
- **Lunea Cheese** competes with the other pack minerals on Lunea at Y 84 to 94. Its dike can replace both stone and sand. GT8 generates the Lunea cheese ore, which drops edible cheese. Silk Touch keeps the ore. The dike also places one storage block per four ore blocks on average. Nine pieces of cheese craft into one block and back.
- **Tartarite** lies below the lava of the surface of Lumen. Mining circuit 31 carries Vibranium. Circuit 32 carries Starmetal, whose plasma comes from the stellar forge first.

## Eye of Harmony

After Universe Simulation, the Eye simulates a dimension. It takes a record of the World Data Scanner, a circuit from 1 to 4, 1,024,000 mB of cosmic element and 1,024,000,000 mB each of hydrogen and helium. The ME network pays the EU in advance, over as many ticks as it needs. Each circuit step doubles the speed at eight times the energy.

The machine rises a tier after 17 plus four times its tier runs of that tier. Start with Pelara, then Lunea, then the End or Ravia. Viridia is tier 9. The last tier takes 64 quantum chromodynamic charges instead of a record. Products follow the deposits of the world. From tier 3 there are 65,536 mB of raw star matter plasma per tier, from tier 6 also 16 mB of spacetime per tier.

**Late materials**

| Material | Source |
| --- | --- |
| Aether | 2,000 mB from 121,000 mB of liquid Glacio air. Cracking gives back 999 mB per bucket, so it needs a first supply. |
| Salamander | 3,000 mB from 121,000 mB of liquid Orvane air. With Botania's blaze quartz, the arc generator makes sanguinite. |
| Abyssal Alloy | Alloy blast smelter at 10,800 K with Viridia air and radon, for cosmic diodes |
| Legendarium plasma | Soul crystals, through celenegil |
| BlazeCube plasma | Apotheosis gem dust and sculk catalysts in the stellar forge |
| Dragon breath | Extracted from Apothic Enchanting's infused breath |
| Viridia logs | The incubator consumes 64 Far Orbits logs directly in each of the two variation wood recipes. |
