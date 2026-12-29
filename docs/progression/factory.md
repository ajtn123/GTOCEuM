# Factory plan

`.\dev.ps1 audit-factory` plays through the recipes of the staged pack on paper. It starts with nothing and carries its stock, machines and unlocks through 24 stages up to the MAX motor, Eye of Harmony and Hyperdimensional Drone. Nothing is given for free. Run `.\dev.ps1 verify-pack` first to export the recipes. The result is in `local/dev/factory.json`.

`--eu-per-tick 32` compares each operation with a fixed supply, `--output FILE` writes elsewhere.

## Stages

| Stages | Contents |
| --- | --- |
| Stone, Bronze, ULV | Tools, furnace, boiler, 32 primitive firebricks, a steam vacuum pump. Everything runs on steam. |
| LV, LV tooling, First cell | An LV motor, then the bender, wiremill and selectors, the four presses and a 1k cell |
| MV, HV / ME | The Electric Blast Furnace with its coils, casings and hatches, Dark Steel, the ME controls, a bridge pair and two teleportation endpoints |
| Earth orbit, ME expansion, Preflight, Moon | No surveyed world until the first landing. The Moon trip lives on what it carries. |
| IV, LuV | Rocket Assembler, assembly line, Chemical Plant, the trips for drives 2 to 5 |
| ZPM, UV, Lift | Computation, the station and orbital factory, the trips of tiers 6 to 8, the first elevator |
| UHV, UEV, UIV, UXV | Late motors, crystals, fusion, Stellar Forge, Gravity Bending Device, the Dyson sphere's machines with 64 swarm modules |
| Dyson launch, OpV, Cosmic | One launch from Earth, the last crystal, the fifth elevator tier, every world, all research and discoveries |

Each new world costs one trip: two launches at its drive tier and 1,200 mB of oxygen. Together that is 104,000 mB of fuel for 26 round trips. Saturn Ring needs a powered NanoMuscle or QuarkTech chestplate on the first visit, the Sun and its orbit QuarkTech.

### Commissioning the Chemical Plant

The LuV stage builds the researched controller, the shell from the pack's
[plant pattern](../../core/src/main/resources/gtoceum_core/pattern/chemical_plant.mbs) and
the seven ports used by the [pressure test](../../core/src/gameTest/java/dev/gtoceum/core/api/pattern/FactoryLines.java).
It keeps 66 inert casings and 15 cupronickel coils in the plant. The blast furnace keeps its
own 16 coils and MV inlet. One cyan MV inlet supplies regulated nitrogen to the plant.

The `chemicalPlant.steps` entries price the initial build and each upgrade. Each upgrade
returns a PTFE pipe casing to stock and spends 576 mB of high-pressure nitrogen in the
Assembler. The service reservoir holds its nitrogen for reuse.

| Installed chambers | PTFE pipes | High-pressure pipes | NO₂ for one parallel order | Nitrogen held at 600 kPa |
| --- | ---: | ---: | ---: | ---: |
| A and B | 12 | 0 | 4,000 mB | 1,000 mB |
| Add C | 11 | 1 | 6,000 mB | 2,000 mB |
| Add D | 10 | 2 | 8,000 mB | 3,000 mB |

In this example a single chamber uses all the plant's available parallels at 293 K.
Each job has a regulator for its first charge. Spreading the same work across separate
single-charge jobs takes no extra nitrogen. The ledger stocks feed for the NO₂ order
and a silica sol batch. See `chemicalPlant.firstRuns` for their separate power and time
requirements. The audit leaves their products out of the available stock.

## Reading the result

| Field | Meaning |
| --- | --- |
| `targets`, `batches` | The goals of a stage and the jobs chosen for them |
| `carried`, `reserved`, `consumedStock` | Stock at the end, the part of it that is tied up in machines and tools, and what was used |
| `sources`, `origins`, `mining`, `fluidInputs`, `trips` | What was gathered and where. Mining counts drops, not blocks. |
| `newRoutes` | What first becomes possible at this stage, not what was made |
| `research`, `scans`, `unscannedWork` | The unlocks chosen and their work before discounts |
| `machineTicks`, `ticks` | Work per kind of machine and in total. Low-pressure steam machines count double. |
| `halfYieldTicks`, `halfYieldEU` | The same plan with all chances halved |
| `power`, `singleRunBufferEU` | Jobs one after another on one amp, and the buffer for the largest one |

Guaranteed outputs come before random ones, and a later job never supplies its own prerequisites.

The plan checks machines and gates, but not every casing, cable and pipe. It does not choose the best late factory, so its large totals are neither playtime nor the least material.

## What it shows

| Topic | Result | What follows |
| --- | --- | --- |
| First LV power | A hot low-pressure solid boiler makes 60 mB in ten ticks, and an LV turbine at 32 EU/t takes 640 mB. Full load would need 11 boilers. | A steam buffer is enough. The first motor takes only 3,000 EU. |
| Copper | With a bender and wiremill first, the first cell and its workshop take 1,004 raw copper instead of 1,754, and 2,568 crafting steps instead of 3,425. | The machines pay for themselves, so copper needs no discount. |
| ME network | The 1k cell is an LV item, the controller and bridge pair MV, the teleportation endpoint HV. | Storage can come early. |
| Quantum Bridge | One singularity takes 256,000 cobblestone in the condenser. | Leave it optional for the first storage. |
| First elevator | The controller is possible at UV, a working lift at UHV. | They are separate goals. |
| Dyson and endgame | One launch from Earth takes 6,291,456,000 EU in 200 ticks and 512 CWU/t. | Measure a real factory before changing costs. |

## Sustained load

`.\dev.ps1 audit-harmony` sizes the supply of an [Eye of Harmony](../core/space.md#eye-of-harmony) on circuit 1 in the Overworld for 128 batches in a row. It uses the amounts that `verify-pack` measured. A lane is one base recipe that runs without a break. Overclocks and parallels lower the number of machines.

| Input | mB per batch | Lanes | Head start |
| --- | ---: | ---: | ---: |
| Hydrogen from drilling | 1,024,000,000 | 7 | 0 |
| Helium from drilling | 1,024,000,000 | 7 | 0 |
| Cosmic Element from the MK3 probe | 1,024,000 | 11 | 181 ticks |
| Rocket fuel from mixing, for both drills | 12,288,000 | 106 | 0 |
| RP-1 from kerosene | 12,288,000 | 4,222 | 13 ticks |
| Liquid oxygen | 12,288,000 | 1,583 | 237 ticks |
| Kerosene | 24,576,000 | 3,958 | 27 ticks |
| High-pressure oxygen | 12,288,000 | 2,639 | 384 ticks |

Each step gets one batch of lead time plus its head start. The Eye takes 11,331,520,796,280 EU/t on average and still needs a buffer to start. The supply adds 12,177,409,847 EU/t. A batch also uses 49,152,000 mB of coal tar, 245,760 coke dust and 12,288,000 mB of oxygen.

Two other fuels take fewer machines:

- Refining the fuel directly at 6,300 K takes 1,979 lanes and no kerosene or liquid oxygen. It needs carbon dust, coal gas and oxygen.
- Ordinary rocket fuel takes ten drill lanes per gas and 220 mixer lanes for 20,480,000 mB, made of oxygen and dimethylhydrazine.

`gto_optical_grid` runs 36 computing arrays with real power and coolant. The [longer run](../DEVELOPMENT.md#tests) covers 12,000 ticks with 600 network splits.
