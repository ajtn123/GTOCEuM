# Survival factory audit

The two staged packs pass 24 checkpoints from an empty ledger through the MAX motor, Eye of Harmony and Hyperdimensional Drone. The replay uses no scenario grants, including the nine magic inputs in the older diagnostic run. It found no new mandatory recipe blocker. This is a production plan evaluated against loaded recipes. The dedicated tests exercise individual systems in real worlds. A continuous player run is still outstanding.

## Reproduce

Run `./dev.ps1 verify-pack` and `./dev.ps1 verify-pack --stellaris-dev` to refresh the recipe exports after changes. Run these separately from other builds that rewrite the same Gradle output. The [factory simulator](../scripts/dev/factory.py) then runs offline.

| Command | Result |
| --- | --- |
| `./dev.ps1 audit-factory` | Stable ledger in `local/dev/factory.json` |
| `./dev.ps1 audit-factory --stellaris-dev` | Development ledger in `local/dev/factory-dev.json` |
| `./dev.ps1 audit-factory --eu-per-tick 32 --output local/dev/one-turbine.json` | Compare each operation with a fixed 32 EU/t supply. This does not change its voltage gate. |
| `python -m unittest discover -s scripts/dev` | Run the helper tests including inventory, gate, yield, travel and buffer fixtures |

## Route

| Phase | Checkpoints | Evidence |
| --- | --- | --- |
| 2 | Stone, Bronze, ULV | Tools, furnace, boiler, 32 primitive firebricks and a working steam vacuum pump. The ULV pass disables the turbine and allows nominal LV steam jobs. |
| 2 | LV, LV tooling, First cell | Run an LV motor in the assembler, pay for the bender, wiremill and selectors, then obtain all four presses and make a 1k cell. |
| 2 | MV, HV / ME | Include 16 coils, 12 heatproof casings, four ports and the muffler with the electric blast furnace. Require Dark Steel, AE2 controls, both bridge ends, paired singularities, the Advanced Memory Card and two teleportation endpoints. |
| 3 | Earth orbit, ME expansion, Preflight, Moon | Exclude all surveyed destinations until the first landing. Budget a separate orbit trip. Assemble the survey equipment and return supplies on Earth. The lunar trip must use carried stock without gathering or crafting. |
| 3 | IV, LuV | Include the rocket assembler, assembly line, Chemical Plant and round trips for drive tiers 2–5. Mars adds a tier 2 trip in the development profile. |
| 4 | ZPM, UV, Lift | Require computation and upload infrastructure, a station, orbital factory and tier 6–8 expeditions. The first elevator needs 256 spools, 18 casings, four supports, base, motor, controller and hatches. |
| 4 | UHV, UEV, UIV, UXV | Produce late motors, crystals, fusion controllers, Stellar Forge, Gravity Bending Device, Dyson launch and receiving controllers, 64 swarm modules and initial receiver coolant. |
| 4 | Dyson launch, OpV, Cosmic | Spend the 64 stored modules on one Earth launch. Require the final crystal, fifth elevator tier, endgame outputs, every destination and all 153 research nodes and discoveries. |

The trip schedule is a test itinerary. Players can travel earlier when their own research and equipment allow it. Each new destination is budgeted once with two launch charges at its drive tier and a fresh 1,200 mB oxygen allowance. The stable itinerary spends 101,500 mB across 25 round trips. Development spends 104,000 mB across 26. The fuel types differ by tier. Earth orbit and the Moon together use 4,000 mB of tier 1 fuel. Only the Moon leg draws from the preflight stock.

The [independent survival check](survival-progression.md) still covers all 363 assembly routes, alternate bootstrap checks and the 62 classified unreachable recipes. That is broader than the selected builds in this ledger. The dedicated worlds on seeds 271828 and 314159 passed resource gathering, factory, space and server restart checks.

## Corrections

- Require a powered protective chestplate on first arrival at Saturn Ring and on the Sun's surface or orbit. The rocket upgrade alone did not establish this. The plan includes a Foundry, an HV lithium battery, power, and NanoMuscle or QuarkTech for the ring. Solar exposure requires QuarkTech. The dedicated suit test checks module installation and discharge.
- Require the actual parent process for fission coolant and flocculation waste. Fission converts sodium potassium in 20 mB units and the purification unit returns one mB of waste per mB of chloride. The old reachability edges did not price these yields. The plan includes a parent run, without predicting how many reactor cycles temperature management will take.
- Resolve guaranteed outputs before relying on random byproducts. The earlier plan ran 300 cobaltite macerations for 42 expected sulfur dust at ULV. The revised route uses 42 raw sulfur smelts. It needs Nether access.
- Separate installed equipment and reusable inputs from spendable stock. Recipe batches round up, share co-products and carry surplus into later stages. Replay checks the balance before each job. A later job cannot supply its own prerequisites.

## Balance decisions for review

| Decision | Evidence | Recommendation |
| --- | --- | --- |
| First LV power | A fully heated low-pressure solid boiler makes 60 mB in ten ticks. One LV turbine uses 640 mB in ten ticks at its nominal 32 EU/t. Continuous full load takes 11 such boilers without losses. | Keep the rates for now. Teach steam buffering and boiler upgrades before expecting continuous full load. |
| Copper automation | Starting from the same LV stock, making the first cell and its workshop with hand-formed copper used 1,754 raw copper and 3,425 crafting-grid operations. Buying the LV tools first reduced that to 1,004 and 2,568, including tool construction. | Introduce both machines before the cell. Avoid a global copper discount. Grid operations can be automated or shift-crafted. |
| AE2 timing | The 1k cell is reachable at LV after the Ancient Reactor's four diamond blocks and four steel blocks. The controller and entangled pair have MV routes. The teleportation endpoint has an HV route. | Keep storage available early. Decide whether to introduce bridge components at MV or document the complete network at HV. |
| Quantum Bridge grind | The tested condenser route spends 256,000 cobblestone equivalents for one singularity. One entangling operation supplies the pair. | Keep the bridge optional for first storage and teach bulk supply before requiring a pair. |
| First elevator | The controller is available at UV. A complete first lift is reachable at UHV in the tested sequence. | Show the controller and operational lift as separate objectives. Check actual spool line throughput before changing 256 spools. |
| Dyson and endgame | One Earth launch costs 6,291,456,000 EU over 200 ticks and needs 512 CWU/t. The selected star matter job peaks at 2,061,584,302,080 EU/t. The half-yield run takes about 3.07 times the OpV base machine ticks and 1.97 times the Cosmic ticks. | Measure the scaled factory before reducing requirements. Prioritize reliable bulk inputs and high-current delivery. |

This initial audit preceded the [balance changes](balance-review.md). The production cost comparisons there use this audit as their baseline.

## What the ledger measures

- `targets`, `batches`, `carried`, `reserved` and `consumedStock` show goals, selected jobs, ending stock, protected minima and net drawdown. Reserved quantities are included in carried stock. The first-cell comparison starts from a shared snapshot before investing in LV tools.
- `sources`, `origins`, `mining`, `fluidInputs` and `trips` separate gathered quantities, activity names, mining drops, recipe fluid throughput and trip allowances. Mining counts drops, not generated veins or blocks broken. Source activities require their prerequisites but do not model repeated gathering costs or tool durability.
- `newRoutes` records items and gates first reachable at a tested ceiling. It does not mean they were crafted at that checkpoint. `research`, `scans` and `unscannedWork` describe selected unlocks and work before discounts. Repeatable point sources must be available. Their exact crystal counts and wait times are not simulated.
- `machineTicks` groups processing work by machine type. `ticks` sums it, with double time for low-pressure single-block steam machines. `halfYieldTicks` and `halfYieldEU` rerun the same plan with random contributions halved, retaining guaranteed outputs. This sensitivity check is not a probability bound.
- `power` compares serial jobs with one nominal amp at the stage ceiling by default. `singleRunBufferEU` covers the largest deficit during one operation with recharge between runs. Fusion ignition, furnace burn ticks, crystal assembler AE and steam are tracked separately. `lpReference` models direct steam at full temperature before turbine consumption. It excludes heating, pipe losses and idle time.
- The plan checks controllers, gates and selected structure bills. It does not reconstruct every casing, line, fluid loop or installed parallel. Late routes can retain early processing methods. Their very large totals are unsuitable as playtime estimates or minimum material requirements. Measure an operating factory before setting late-game rates.

## Sustained load

The [extended optical test](DEVELOPMENT.md) passed 12,000 live ticks with 36 arrays and 600 ME splits. The test verifies that power and coolant stocks recover, active machines pay for production and every array stays below 300. The two-client check requires 2,400 loaded ticks at 49,152 CWU/t and 1,600 transfers across a connector unload and reload. The final stable run logged 2,697 ticks, 4,207,798,125,227 EU transferred and 2,512 connector transfers. It also checked 256 paid crafts on eight CPUs, independent team balances, permission changes, reload, reconnect and death.

Both pack profiles ran eight Overworld Eye of Harmony batches, each lasting 1,863 recipe ticks. They paid 168,884,985,947,750,400 EU total and consumed 8,192,000,000 mB **each** of hydrogen and helium. The test advances recipe logic directly, replenishes the fixture between runs and checks the complete accumulated item and fluid outputs. Its timing measures recipe logic alone.

Run `python scripts/dev/harmony.py` after a full pack check. Add `--stellaris-dev` for the second profile. The model combines the measured debit and loaded recipes for 128 consecutive batches at circuit 1. A lane means one base recipe running continuously at its declared duration. Overclocking, parallel processing and Dyson boosts can reduce the machine count.

| Input | mB per Eye batch | Base lanes | Extra startup time |
| --- | ---: | ---: | ---: |
| Hydrogen from drilling | 1,024,000,000 | 7 | 0 |
| Helium from drilling | 1,024,000,000 | 7 | 0 |
| Cosmic Element from the MK3 probe | 1,024,000 | 11 | 181 ticks |
| Rocket fuel from mixing, shared by both drill groups | 12,288,000 | 106 | 0 |
| RP-1 from kerosene | 12,288,000 | 4,222 | 13 ticks |
| Liquid oxygen | 12,288,000 | 1,583 | 237 ticks |
| Kerosene | 24,576,000 | 3,958 | 27 ticks |
| High-pressure oxygen | 12,288,000 | 2,639 | 384 ticks |

Each stage gets one delivery period of lead time plus the listed head start. Work backwards from the drilling deadline through mixing, distillation and compression. The probe line carries 8,000 mB after 128 batches. The Eye averages 11,331,520,796,280 EU/t over processing time and still needs a startup buffer. The eight feed stages add 12,177,409,847 EU/t. Each batch also requires 49,152,000 mB of coal tar, 245,760 coke dust and 12,288,000 mB of oxygen at the model boundary.

The 106 mixers are a small part of the total. The RP-1 distillery makes only 25 mB every 16 ticks. Two alternatives deserve comparison before changing costs.

- Direct fuel refining at 6,300 K takes 1,979 base lanes and skips the kerosene and liquid oxygen lines. It needs carbon dust, coal gas and oxygen.
- Regular rocket fuel takes ten drill lanes per gas and 220 mixer lanes. This supplies 20,480,000 mB per batch from oxygen and dimethylhydrazine.

These alternatives have different input costs. Their upstream supplies, transfer limits, drone manufacture, actual parallelism and generator construction still need a player-built test. Keep the current recipes until that comparison.
