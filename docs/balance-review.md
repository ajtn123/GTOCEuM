# Survival balance and progression bypasses

## Current pack

| Area | Rule |
| --- | --- |
| Creative crafting | Each Botania Creative Crafting Terra Plate operation consumes **one MAX Integrated Control Core** in addition to the native ingredients. The pool and creative tablet still cost 1,000,000 mana each. The creative Corporea Spark and four Infrangible Platforms each cost 500,000 mana per operation. The tablet retains its creative component and 500,000 stored mana. The [recipe hook](../core/src/main/java/dev/gtoceum/core/RecipeFixes.java) runs before decoding and keeps the original recipe IDs. |
| Superconductors | [Core](../core/src/main/java/dev/gtoceum/core/api/recipe/CoreRecipes.java) suppresses 117 native direct recipes across 18 materials when the base and finishing recipes are loaded. Use circuit 5 in the wiremill for bases. Finish them through the material's assembler, assembly line or magic route. Bundling, splitting, fine wire and ordinary conductors remain available. |
| Orbital machines | Use the [Rocket Assembler](../core/src/main/java/dev/gtoceum/core/data/recipe/classified/RocketAssembler.java) with Laser Space Engineering for the Planetary Gas Collector, Space 3D Printer and Space Station Energy Conversion Module. The three redundant alternatives have been removed. |
| Rocket drives and elevators | The tier 7 drive requires Super Rocket Tech. The elevator controller, assembler module and resource collection module require Space Elevator. The probe receiver requires Space Probe Surface Reception. The two assembly-line recipes also require their respective recorded templates when research is enabled. |
| Retained alternatives | The upstream tier 3 assembler module route to the Really Max Battery remains available. The Moon is still optional. |

Both staged survival exports retain all four Botania recipes at MAX. The OpV check rejects early access. [GameTests](../core/src/gameTest/java/dev/gtoceum/core/BotaniaPackTest.java) try the original inputs, add one MAX core, assemble the result and check the mana charge and result counts before and after reload. The check uses the native recipe matcher. It does not simulate a physical Terra Plate consuming the full mana cost.

## Research investigation before the changes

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

## Historical trial and measured impact

The original trial excluded 117 direct wire recipes, three alternate space machine recipes and four Botania creative recipes. It applied the five missing upstream research checks in memory. The shipped recipe changes retain the four creative rewards at MAX. Both profiles passed all 24 factory checkpoints, including the half-yield replay. All 363 assembly routes, 153 research nodes, 153 discoveries and 26 stable or 27 development destinations remained reachable. No additional recipe became unreachable. The only lost item IDs were the creative pool, creative spark and infrangible platform. The ordinary Mana Tablet retains its ID. Its creative variant has separate component data.

Repeating the research cuts on both loaded packs now finds only the upstream battery route. Removing the single-wire recipes alone was insufficient because bundled wires can be split.

| Selected stage | Energy versus current pack | Base machine ticks versus current pack |
| --- | ---: | ---: |
| LV through HV | 1.00× | 1.00× |
| ZPM | 1.21× | 1.12× |
| First lift | 1.00× | 1.00× |
| UXV | 1.27× | 1.27× |
| OpV | 1.50× | 3.26× |
| Cosmic | 2.21× | 2.93× |

These ratios compare the stable profile's selected routes. They include changes in the planner's ingredient choices. The planner does not optimize late-game factories or model parallel processing. Replaying the loaded pack with the new recipes produced the same ratios at the precision shown. Botania’s Creative Crafting module stays enabled. The factory route measures industrial progression and does not buy the optional creative rewards.

## Reproduce

Run `./dev.ps1 audit-balance --replay` after `./dev.ps1 verify-pack`. Add `--stellaris-dev` to both commands for the development profile. Reports are saved to `local/dev/balance.json` and `local/dev/balance-dev.json`. The audit removes individual sources and locks research nodes in memory. Replay additionally runs the [factory simulator](factory-audit.md) against the actual pack export.

The [audit](../scripts/dev/balance.py) checks the two snow inputs, runs the grounded meteorite test and records three overlapping screens. The reversible single-input, single-output check found no profitable pair. The other two screens below account for longer paths or multiple ingredients. Removing a graph edge tests dependencies. A live world can also provide component variants, drops, trades and machine modifiers outside the graph.

## Meteorites and material loops

Run `python scripts/dev/meteorite_audit.py` and `python scripts/dev/cycles.py` after a full pack export. Add `--stellaris-dev` for the second profile.

Removing every flight leaves 41 core ritual selectors reachable on stable and 43 on development, including the default stone formula. The test assumes access to Source after obtaining the jar, brazier and tablet, and credits each possible block even if collecting it normally requires Silk Touch. This adds at most 318 and 370 graph keys respectively. Both profiles expose 21 lunar ore blocks through the EV robot arm palette. Keep the upstream selector rule and the optional Moon. The audit now fails if these drops grant a new visit, research unlock, power tier or elevator stage. The catalyst controls radius only.

GregTech used to extract 1,000 mB of water or compress one ice block from a single snow layer. Crafting three snow blocks yields six layers, and the cutter produces twelve per block. Both machines and the material registry now use a full snow block. The Source Gem fix also remains in place. Packing, unpacking and hammering use nine gems per block. Imbuing an amethyst block yields four loose gems.

The eight-step scan fell from 46 to 34 cycles. It keeps the best yield per directed exchange, so equivalent recipes collapse into one path.

| Count | Route | Decision |
| ---: | --- | --- |
| 12 | Pure Daisy converts ice to packed ice and then blue ice. Macerating returns 9 or 81 dust. | Keep the renewable ice route. Recheck if a scarce byproduct is added. |
| 1 | Greenhouse sugar cane, maceration and electrolysis return four times the irrigation water. | Keep crop production. Water is already renewable. |
| 20 | Mana conversions double one ingredient using a catalyst. | Retain the upstream conversions. Fuel has a separate tradeoff below. |
| 1 | Apothic Enchanting turns one echo shard into four. | Keep infusion. A first shard is still required. |

The separate material balance scan adds repeated inputs and guaranteed byproducts, then solves for whole batches of up to two jobs that restore every consumed material and leave a surplus. It finds 65 candidates. Sixty are native, station and industrial versions of the same 20 mana conversions, one is echo infusion and four return containers. The latter use two Source recipes to fill honey bottles or two mana routes to fill Gjallar Horns. Extraction returns the container and 250 mB per fill. Keep these four production paths.

**Fuel tradeoff.** The [Mana Infuser](../core/src/main/java/dev/gtoceum/core/data/recipe/magic/BotaniaRecipes.java) spends 4 mana/t for 20 ticks to duplicate either coal or a blaze rod. A native Endoflame runs for half the furnace burn time and yields 3 mana every two ticks. Even a 108-tick fuel can repay the 80 mana before transport losses. Recycling one output can therefore sustain this setup. The station charges 2,100 and 2,000 mana respectively. Retain upstream industrial discounts for now. Matching just those two Infuser charges to the station would remove the simple Endoflame feedback route. Other generators would need separate checks.

Both scans skip ambiguous consumed ingredients and exclude reusable tools. They count materials without pricing EU, mana, experience, wear or transport. The mixed scan treats chance inputs as fully consumed and credits only guaranteed outputs. Longer mixed loops and real automation losses remain outside these results.
