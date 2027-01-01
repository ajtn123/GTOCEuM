# Factory plan

`.\dev.ps1 audit-factory` plays through the recipes of the staged pack on paper. It starts with nothing and carries its stock, machines and unlocks through 24 stages up to the MAX motor, Eye of Harmony and Hyperdimensional Drone. Nothing is given for free. Run `.\dev.ps1 verify-pack` first to export the recipes. The result is in `local/dev/factory.json`.

`--eu-per-tick 32` compares each operation with a fixed supply, `--output FILE` writes elsewhere.

For [paired electrodes](survival.md#stages), the factory pays for both feeds once,
reserves reusable parts and credits the joint products. Each serial run spends one
point of membrane durability, including flow-cell discharge. Installing a membrane
adds its full durability to that grade's stock. Unused points carry over to later
stages. The plan takes no parallel wear discount and gives no credit against the
factory's power bill for discharge.

## Stages

| Stages | Contents |
| --- | --- |
| Stone, Bronze, ULV | Tools, furnace, boiler, 32 primitive firebricks, a steam vacuum pump. Everything runs on steam. |
| LV, LV tooling | An LV motor, then the bender, wiremill and circuit selectors |
| MV, First cell | The Electric Blast Furnace, steel Large Chemical Reactor, Dark Steel, the four presses and a 1k cell |
| HV / ME | The PTFE reactor lining, ME controls, a bridge pair and two teleportation endpoints |
| Pelara Orbit, ME expansion, Preflight, Lunea | No surveyed world until the first landing. The trip to Lunea lives on what it carries. |
| IV, LuV | Rocket Assembler, assembly line, Chemical Plant, the trips for drives 2 to 5 |
| ZPM, UV, Lift | Computation, the station and orbital factory, the trips of tiers 6 to 8, the first elevator |
| UHV, UEV, UIV, UXV | Late motors, crystals, fusion, Stellar Forge, Gravity Bending Device, the Dyson sphere's machines with 64 swarm modules |
| Dyson launch, OpV, Cosmic | One launch from Pelara, the last crystal, the fifth elevator tier, every world, all research and discoveries |

Each new world costs one trip: two launches at its drive tier and 1,200 mB of oxygen. Together that is 104,000 mB of fuel for 26 round trips. The Rings of Velis need a powered NanoMuscle or QuarkTech chestplate on the first visit, while Lumen and its orbit require QuarkTech.

### Lining the Large Chemical Reactor

The MV workshop keeps the blast furnace installed while it builds a second
vessel. Each structure has its own controller, two MV item buses, a maintenance
hatch and an energy input. The furnace also needs a muffler above the center.

| Machine | Casings | Cupronickel coils | Fluid inlets | Fluid outlets |
| --- | ---: | ---: | --- | --- |
| MV blast furnace | 10 heatproof | 16 | 1 MV | 1 MV |
| MV steel reactor | 15 solid and one steel pipe | 1 | 3 MV | 2 MV |
| Same reactor at HV | 11 inert and one PTFE pipe | 1 | 3 MV and 2 HV | 3 MV and 1 HV |

Three inlets let the steel reactor take carbon dioxide, ammonia and water at
the same time for sodium bicarbonate. Make the first PTFE in a single-block
Chemical Reactor at HV. Replace eleven steel walls with inert casings. Use
the four remaining positions for two HV inlets, one HV outlet and one MV
outlet. Chloroplatinic acid and dietoxythiophene each produce four different
fluids, so even an empty tank with extra capacity cannot replace that fourth
outlet. Swap the center pipe for PTFE and the power hatch for an HV one.
The `largeReactor` report records the installed parts, the cost
of each step and the old parts returned to inventory.

The `fluids` check assigns one tank to each feed and product for **one** batch.
It fits all 59 steel jobs at MV and all 577 large recipes rated up to HV in
the lined layout. Some of these need later feeds. A standard MV tank holds
32,000 mB, an HV one 64,000 mB. A partial lining still has the steel limits.
The [live test](../../core/src/gameTest/java/dev/gtoceum/core/LargeReactorTest.java)
checks a steel pipe behind new walls and a single exposed wall during a paid charge.
After the retrofit it runs both four-fluid recipes and verifies the amount in each tank.
The [survival audit](survival.md#stages) checks all the other rated batches against the
same tank sizes during `verify-pack`.

### Commissioning the Chemical Plant

The LuV stage builds the researched controller, the shell from the pack's
[plant pattern](../../core/src/main/resources/gtoceum_core/pattern/chemical_plant.mbs) and
the seven ports used by the [pressure test](../../core/src/gameTest/java/dev/gtoceum/core/api/pattern/FactoryLines.java).
It keeps 66 inert casings and 15 cupronickel coils in the plant. The blast furnace
and reactor keep their own 17 coils, giving 32 in total. One cyan MV inlet supplies
regulated nitrogen to the plant.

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
| `power.euPerTick`, `power.generationTicks` | Constant generation rate and the time to generate this stage's EU. The default rate is one amp at the stage tier. |
| `power.singleRunBufferEU` | Energy to have in reserve for the largest shortfall in one run, allowing the store to recharge between runs |

Guaranteed outputs come before random ones, and a later job never supplies its own prerequisites.

For the Cosmic stage, check both `reserved` and `peakEUt`. The
[last catalysts](survival.md#power-for-the-last-catalysts) need enough
current and the MAX recipe tier. When two OpV hatches raise the tier,
the ledger reserves both, even if they are the same model. The Large
Chemical Bath and Large Crystallization Chamber only accept energy hatches.
The Quantum Force Transformer can also use a laser input.

The largest draw in the reference run is
[constrained star matter](../../core/src/main/java/dev/gtoceum/core/data/recipe/classified/DimensionallytranscendentPlasmaForge.java).
It takes 2,061,584,302,080 EU/t for 6,400 ticks. With generation at
2,147,483,648 EU/t, a single run needs 13,180,395,637,964,800 EU in
reserve. Increasing the generator budget reduces that shortfall.
The machine still needs hatches that can deliver the full rate.

The plan checks machines and gates, but not every casing, cable and pipe. It does not choose the best late factory, so its large totals are neither playtime nor the least material.

## What it shows

| Topic | Result | What follows |
| --- | --- | --- |
| First LV power | A hot low-pressure solid boiler makes 60 mB in ten ticks, and an LV turbine at 32 EU/t takes 640 mB. Full load would need 11 boilers. | A steam buffer is enough. The first motor takes only 3,000 EU. |
| Copper | The MV workshop and first cell take 4,150 raw copper and 11,670 crafting steps with a bender and wiremill. By hand they take 8,668 raw copper and 17,556 steps. | The saving includes the cost of both machines and their selectors. |
| ME network | The 1k cell, controller and bridge pair open at MV. The teleportation endpoint opens at HV. | The engraver runs at 30 EU/t. Cooling hot silicon for its plate takes 120 EU/t. |
| Quantum Bridge | One singularity takes 256,000 cobblestone in the condenser. | Leave it optional for the first storage. |
| First elevator | The controller is possible at UV, a working lift at UHV. | They are separate goals. |
| Dyson and endgame | One launch from Pelara takes 6,291,456,000 EU in 200 ticks and 512 CWU/t. | Measure a real factory before changing costs. |

## Checking alternate suppliers

The factory follows the first supplier it can prove. A route that opens early
can become very expensive when the demand for its products grows. To price
the same milestones with two of the irradiated target recipes turned off,
run this command from the pack root.

```bash
uv run scripts/dev.py audit-factory --exclude-recipe centrifuge/stainless_steel_target_base_4 --exclude-recipe centrifuge/stainless_steel_target_base_5
```

Each ID must exist in the staged pack. Excluding an electrode also excludes all
the pairs that use it. The replay builds a new factory from empty stock under
both yield assumptions. It writes the exclusions in the first row of
`local/dev/factory-alternative.json` and leaves the reference ledger in place.
The game recipes stay available to players.

Look up the UHV row in each ledger. Compare the two target counts in `batches`,
then trace the replacement through `sources` and `consumedStock`. Check both
`eu` and `halfYieldEU`. A cheaper route can depend on a byproduct, or on a
stockpile that cost more in an earlier stage. Check the recycling credit of
any component that supplies a new metal before relying on those savings.

In the UHV stage, both plutonium targets return one small pile of americium
dust per spin. Each of the first two runs uses 867,804 spins of the chosen
target. Exclude only `centrifuge/stainless_steel_target_base_5` to select
plutonium-239. The table gives the cost of the entire stage at normal yields
and the energy cost when the chance of each random drop is halved.

| First supply chosen for the UHV stage | EU | Machine ticks | EU with drop chances halved |
| --- | ---: | ---: | ---: |
| Plutonium-241 target | 123,280,795,882,935 | 261,575,578,352 | 131,683,119,384,967 |
| Plutonium-239 target | 116,171,745,514,935 | 232,777,634,298 | 117,465,018,648,967 |
| Lutetium and chromium fusion | 57,595,212,503,439 | 24,972,017,956,816 | 96,333,436,351,951 |
| Curium targets supplied by the Super Particle Collider | 15,618,242,474,575 | 223,047,599,350 | 16,910,386,047,147 |

Plutonium-239 saves about 6% of the energy and 11% of the work. Removing both
plutonium targets shifts the load to 1,016,910 lutetium and chromium fusion
runs. Macerators account for 86% of the machine ticks. The ore processing
makes that route a poor choice for a small factory.

To reproduce the last row, append
`--exclude-recipe gtceu:fusion_reactor/lutenium_and_chromium_to_americium_plasma`
to the command above. The recipe ID spells lutetium as `lutenium`.
The [collider](../../core/src/main/java/dev/gtoceum/core/data/recipe/classified/SuperParticleCollider.java)
uses plutonium-239 and helium plasma. The factory starts using it at UV.
At UHV it runs 2,538 times. Each of the 16,790 [curium target spins](../../core/src/main/java/dev/gtoceum/core/data/recipe/classified/Centrifuge.java)
returns three small piles of americium dust and the steel base.
All four factories still run the plutonium-241 and hydrogen fusion job 5,968
times during this stage.

The curium route spent 87% less energy and 15% fewer machine ticks at UHV
than the default. Including all stages up to and including UHV, the two
factories spent 18.86 and 128.44 trillion EU respectively. These are modeled
bills. Compare the available collider, power and ore processing capacity
before choosing a layout.

### Checking recycling credits

The [craft tests](../../core/src/gameTest/java/dev/gtoceum/core/ChemistryCraftTest.java)
check the actual feeds from each way to make the part. Three refunds matter here.

| Part | How the game prices the scrap |
| --- | --- |
| Configurable cleaning hatch | Use the four installed HV cleaning hatches. The sterile and law upgrades inherit their materials. |
| UV scanner | The early upgrade spends ZPM instruments. Only the hull and cables are common to both builds, so recycling cannot supply americium. Dismantling returns the hull. |
| Sturdy machine casing | Hand crafting and welding both use a tungsten frame and six HSS-E plates for two casings. Each casing returns three HSS-E and one tungsten. |

For a second comparison, exclude the Arc Furnace and Macerator recipes
for all five parts, counting the three hatch grades separately. This left
energy and machine ticks unchanged at each of the 24 milestones in both
the default and curium runs, even when drop chances were halved.

## Measuring Chemical Plants

Use `verify-pack --reuse gto_plant_throughput` on a current staged pack. The
[workload](../../core/src/gameTest/java/dev/gtoceum/core/api/pattern/ChemistryLoadTest.java)
first feeds one Chemical Plant sixteen silica sol charges. It then builds two floors
of sixteen Plants, warms each one with a separate charge and runs four measured rounds.
Each Plant must deliver 144 mB of silica sol and 288 mB of hydrogen per charge.

| Run | Controller calls | Energy spent |
| --- | ---: | ---: |
| One Plant, sixteen batches | 1,600 | 12,800,000 EU |
| 32 Plants, four batches each | 12,800 | 102,400,000 EU |
| 32 idle Plants, 100 steps | 3,200 | 0 EU |

Look for `Chemistry factory_32` in `local/dev/verify-pack-focused.log`. The log
gives the server thread's CPU time, elapsed time and allocated bytes. A separate
line measures the median, 95th percentile and slowest step across all 32 controllers.
These steps cover controller work and energy accounting. Chunk simulation, rendering
and network delivery occur outside that measurement. `saveBytes` counts uncompressed
controller data and `initialSyncBytes` counts the initial client payload.
The test checks exact material, energy and tick totals. Timings vary by host and warmup.

For a mixed load, run `verify-pack --reuse gto_chamber_acceptance`. The Complex
runs 68 dimerization charges and four rounds of 68 polymer charges over 640
steps. The test checks each chamber's output separately and compares the reported
4,080 EU/t with the changes in stored energy.

## Sustained load

`.\dev.ps1 audit-harmony` sizes the supply of an [Eye of Harmony](../core/space.md#eye-of-harmony) on circuit 1 on Pelara for 128 batches in a row. It uses the amounts that `verify-pack` measured. A lane is one base recipe that runs without a break. Overclocks and parallels lower the number of machines.

| Input | mB per batch | Lanes | Head start |
| --- | ---: | ---: | ---: |
| Hydrogen from drilling | 1,024,000,000 | 7 | 0 |
| Helium from drilling | 1,024,000,000 | 7 | 0 |
| Cosmic Element from the MK3 probe | 1,024,000 | 11 | 1 tick |
| Rocket fuel from mixing, for both drills | 12,288,000 | 99 | 1 tick |
| RP-1 from kerosene | 12,288,000 | 3,935 | 11 ticks |
| Liquid oxygen | 12,288,000 | 1,476 | 200 ticks |
| Kerosene | 24,576,000 | 3,689 | 25 ticks |
| High-pressure oxygen | 12,288,000 | 2,459 | 128 ticks |

Each step gets one 1,999-tick batch of lead time plus its head start. The Eye takes 10,560,591,917,694 EU/t on average and still needs a buffer to start. The supply adds 11,348,931,739 EU/t. A batch also uses 49,152,000 mB of coal tar, 245,760 coke dust and 12,288,000 mB of oxygen.

Two alternatives reduce the refining equipment.

- Refining the fuel directly at 6,300 K takes 1,845 lanes and no kerosene or liquid oxygen. It needs carbon dust, coal gas and oxygen.
- Ordinary rocket fuel takes ten drill lanes per gas and 205 mixer lanes for 20,480,000 mB, made of oxygen and dimethylhydrazine.

`gto_optical_grid` runs 36 computing arrays with real power and coolant. The [longer run](../DEVELOPMENT.md#tests) covers 12,000 ticks with 600 network splits.
