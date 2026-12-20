# Survival balance and progression bypasses

This review compares the loaded stable pack with the Stellaris 2.1 development profile. The proposed changes below are simulations. Gameplay and quests have not changed.

## Highest impact

| Finding | Evidence | Recommendation |
| --- | --- | --- |
| Finished superconductors skip processing | [GregTech's wire handler](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/data/recipe/generated/WireRecipeHandler.java#L96) works alongside the pack's superconductor-base recipes. Direct ingot or plate processing can replace the base and final treatment on 18 materials. | Suppress the 117 direct recipes for these materials where the pack supplies a finishing route. Keep ordinary metals, fine wire and reversible bundling. Check every size. A 16× wire can be split into singles. |
| Three space machines skip Laser Space Engineering | [SpaceInfrastructure](../core/src/main/java/dev/gtoceum/core/api/space/SpaceInfrastructure.java#L164) adds alternate recipes for the same products as the [Rocket Assembler](../core/src/main/java/dev/gtoceum/core/data/recipe/classified/RocketAssembler.java). The planetary gas collector takes 30,720 EU/t in an assembler versus 4,190,000 EU/t with research in the Rocket Assembler. The space 3D printer and station energy conversion module also remain reachable without the node. | Retire these three alternate recipes. Preserve the other station recipes. |
| Four replacement recipes work without upstream research | With Super Rocket Tech locked, the [tier 7 drive](../core/src/main/java/dev/gtoceum/core/api/space/SpaceRecipes.java#L112) remains available. With Space Elevator locked, the assembler and resource collection modules still work as crafting outputs. With Space Probe Surface Reception locked, its receiver can still be built. | Restore the relevant research checks on these recipes and the elevator controller for consistency. The controller is already indirectly gated. A locked elevator node prevents a functional first lift. |
| Botania offers creative rewards during survival | The staged Botania Revived 3.0.8 pack enables Creative Crafting. The four Terra Plate recipes are reachable with an LV electrical ceiling in the graph. The Creative Mana Pool costs 1,000,000 mana, a Fabulous Pool, a Mana Tablet, four Dragonstone Blocks and four Gaia Spirits. Its block entity reports full mana regardless of stored charge. The creative tablet carries a creative component on the ordinary tablet ID. | Remove the four survival recipes unless creative rewards are intended. This leaves creative-mode items registered. Consider the platform separately if builders want it. |

The core mana absorber already converts incoming mana to EU with an End Crystal and an enabled machine. An inexhaustible mana supply can therefore affect power progression as well as magic. The LV ceiling describes electrical recipe access. The simulation still requires Gaia, elven trades and the Terra Plate. It does not establish that an LV player can win the fight or supply mana at the required rate. No live creative-pool-to-absorber throughput test was run.

## Research investigation

The audit finds every output with at least one reachable research recipe and another producer lacking that same explicit condition. It then disables the node and resolves the entire graph again, including prerequisite items and machines. Of 98 candidate node/output pairs across 19 nodes, 89 failed to reproduce a shortcut. All 79 component assembly cases still needed the associated unlock indirectly.

| Research disabled | Outputs still reachable | Explanation |
| --- | --- | --- |
| Cryotheum Superconducting Tech | Awakened Draconium, Echoite, Enderite and Legendarium single wires | Native direct wire shaping. For example, Echoite has a 30 EU/t wiremill recipe and a 31,457,280 EU/t researched finishing recipe. Making the starting metal has its own requirements. |
| Super Conducting Material Research | Uranium Rhodium Dinaquadide single wire | Same direct production issue. |
| Laser Space Engineering | Planetary Gas Collector, Space 3D Printer, Space Station Energy Conversion Module | Earlier port-specific alternatives still load. |
| Ultimate Battery II | Really Max Battery | An upstream alternative. The assembler module requires a tier 3 power module and 8,388,608 EU/t. Keep it unless this node should govern every route. |

The separate comparison with upstream replacements covers missing conditions that a duplicate-output search cannot find. Upstream sources at `7c444ff6` include [wire generation](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/7c444ff6/src/main/java/com/gtocore/data/recipe/generated/GTOWireRecipeHandler.java#L56), [space and rocket assembly](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/7c444ff6/src/main/java/com/gtocore/data/recipe/classified/AssemblyLine.java), [additional assembly recipes](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/7c444ff6/src/main/java/com/gtocore/data/recipe/classified/AssemblyLineA.java) and the [alternate battery](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/7c444ff6/src/main/java/com/gtocore/data/recipe/classified/AssemblerModule.java#L366).

## Balance decisions

| Area | Measured result | Recommendation |
| --- | --- | --- |
| Steam and first power | A full-load LV turbine needs 11 fully heated low-pressure solid boilers at default rates. The first motor operation in an LV assembler uses 3,000 EU. | Keep the current rates. A steam buffer can cover intermittent use. Eleven boilers are unnecessary for the first motor. |
| Early automation | Including the bender and wiremill investment, the first-cell workshop uses 750 fewer raw copper and 857 fewer grid operations on the [factory route](factory-audit.md). | Favor automation over a global copper discount. |
| AE2 entry | Removing Ancient World access or brushing prevents the first 1k cell, controller and entangled pair. The LV cell needs four diamond blocks for the reactor. The powered network remains distinct from personal portable storage. | Keep the existing access gate. Player-crafted AE2 Creative Energy Cells remain inert under the [placement test](../core/src/gameTest/java/dev/gtoceum/core/CraftedEnergyCellTest.java). |
| Quantum Bridge | Direct condensation takes 256,000 units. At EV the Molecular Transformer makes a Singularity from 250 Matter Balls. At 256 units each this costs 64,000 units plus 1,920 EU/t for 18,000 ticks. The result still needs entangling. Later Matter Fabricator recipes can supply the balls from scrap. | Keep both routes. The 75% saving costs 34,560,000 EU and an EV machine. |
| Moon | Removing the Moon survey still leaves all 363 assembly recipes and 153 research nodes. It removes lunar access and 92 reachable recipes in each profile. Earth orbit remains essential in the current graph. [Planet discovery](../core/src/main/java/dev/gtoceum/core/api/space/PlanetDiscovery.java#L36) records each body independently. | Keep the Moon optional unless visiting it is an intended milestone. A hard gate should distinguish scanning a chip from completing a landing. |
| Elevator and endgame | Removing all elevator access leaves 129 research nodes. The UHV motor, Dyson silo and Eye of Harmony become unreachable. The first lift uses 256 spools. | Retain the lift requirement. Measure practical production rates before changing spool or cosmic costs. |

The [travel policy](transportation.md) intentionally allows cross-dimensional returns to saved homes and paid travel to installed ME endpoints. These are not first-visit proofs. Admin exemptions, teammate access and third-party teleport mechanics need separate live checks.

## Combined trial

I excluded 117 direct wire recipes, three alternate space machine recipes and four Botania creative recipes. I also applied the five missing upstream research checks in memory. Both profiles passed all 24 factory checkpoints, including the half-yield replay. All 363 assembly routes, 153 research nodes, 153 discoveries and 26 stable or 27 development destinations remained reachable. No additional recipe became unreachable. The only lost item IDs were the creative pool, creative spark and infrangible platform. The ordinary Mana Tablet retains its ID. Its creative variant has separate component data.

The four research cuts that exposed alternate routes were repeated on the candidate graph. Only the upstream battery route remained. Removing the single-wire recipes alone was insufficient because bundled wires can be split.

| Selected stage | Energy versus current pack | Base machine ticks versus current pack |
| --- | ---: | ---: |
| LV through HV | 1.00× | 1.00× |
| ZPM | 1.21× | 1.12× |
| First lift | 1.00× | 1.00× |
| UXV | 1.27× | 1.27× |
| OpV | 1.50× | 3.26× |
| Cosmic | 2.21× | 2.93× |

These ratios compare the stable profile's selected routes. They include changes in the planner's ingredient choices. The planner does not optimize late-game factories or model parallel processing. I would prioritize closing the explicit research bypasses, then benchmark the remaining wire families separately before adopting all 117 removals. No live recipe removal or Botania module toggle was tested.

## Reproduce

Run `./dev.ps1 audit-balance --replay` after `./dev.ps1 verify-pack`. Add `--stellaris-dev` to both commands for the development profile. Reports are saved to `local/dev/balance.json` and `local/dev/balance-dev.json`. Without `--replay`, the audit still compares source removals, individual research locks and proposed recipe changes. Replay additionally applies the combined proposals to the in-memory graph and runs the [factory simulator](factory-audit.md).

The [audit](../scripts/dev/balance.py) also screens reversible pairs with exactly one consumed input group and a single deterministic output in each direction. It found no net-positive pair. Longer loops, input combinations, item components, unmodeled loot or trades, byproducts and machine-specific modifiers remain outside that result. Removing a graph edge tests dependencies, not the behavior of a modified pack in a live world.
