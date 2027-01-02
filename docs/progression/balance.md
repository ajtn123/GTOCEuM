# Balance

The pack's own balance rules and the checks behind them. `.\dev.ps1 audit-balance` looks for ways around research and progression in the last export of `verify-pack`. With `--replay` it also runs the [factory plan](factory.md). The report is `local/dev/balance.json`. It never changes a recipe.

## Rules

| Area | Rule |
| --- | --- |
| Botania's creative items | Each Terra Plate recipe also takes **one MAX Integrated Control Core**. The pool and tablet still cost 1,000,000 mana, the Corporea Spark and the four platforms 500,000. [`RecipeFixes`](../../core/src/main/java/dev/gtoceum/core/RecipeFixes.java) changes the recipes while they load and keeps their IDs. |
| Orbital machines | The Planetary Gas Collector, Space 3D Printer and Space Station Energy Conversion Module come from the Rocket Assembler with Laser Space Engineering. |
| Drives and elevators | The tier 7 drive needs Super Rocket Tech. The elevator controller, assembler module and resource collection module need Space Elevator, the probe receiver Space Probe Reception Technology. |
| Really Max Battery | The assembler module's recipe stays open without Ultimate Battery II, as in GTOCore. It needs a tier 3 power module and 8,388,608 EU/t. |
| Lunea | Optional. All assembly recipes and research nodes can be reached without it, but Pelara Orbit is needed. |
| AE2 | The first cell, controller and bridge pair need the Pelara Mirror. Creative Energy Cells that players craft give no power. |
| Snow | Machines take a whole snow block for water or ice. A single layer used to be enough, which made water from nothing. |
| Mana Infuser | Copying coal takes 2,100 mana and a blaze rod 2,000, as in the Mana Pool Station. For less, an Endoflame could pay for the copy by burning it. |

### Superconductors

GregTech makes superconductor wire directly from ingots. Core removes 117 of these recipes for 18 materials, because they skip the research and energy of the finishing recipe. For Echoite, the difference is 30 EU/t against 31,457,280 EU/t.

Make the base wire in the wiremill with circuit 5, then finish it by the material's assembler, assembly line or magic recipe. Bundling, splitting, fine wire and ordinary conductors work as usual. [`CoreRecipes`](../../core/src/main/java/dev/gtoceum/core/api/recipe/CoreRecipes.java) holds the list.

This makes some late stages longer. On the route of the factory plan:

| Stage | Energy | Machine time |
| --- | ---: | ---: |
| ZPM | 1.21× | 1.12× |
| UXV | 1.27× | 1.27× |
| OpV | 1.50× | 3.26× |
| Cosmic | 2.21× | 2.93× |

## Two ways to a singularity

The Matter Condenser takes 256,000 units. At EV, the Molecular Transformer makes one from 250 Matter Balls, so 64,000 units, 1,920 EU/t and 18,000 ticks. That saves 75% of the material for 34,560,000 EU. Both need the entangling explosion afterwards.

## Meteorites

The [ritual](../forks/ars-meteorites.md) provides a repeatable source of industrial ores. Its 34 industrial recipes reuse 332 ordinary ore blocks from Mineralogy's deposits. Specimens, trace minerals and rare pockets stay in the field. Source cost scales with the size of the meteorite, expected ore yield and the value assigned to the deposit.

The 21 space recipes require Dimension Data recorded locally with a World Data Scanner. The EV Robot Arm goes into crafting a Lunea attunement. Both the attunement and Lunea record stay on their pedestals. Each new cast consumes one tablet and pays Source for its actual shape. A higher [pylon tier](../forks/ars-meteorites.md#size-and-throughput) unlocks larger sizes and faster casting. The default stone mix and Nether recipes need no survey.

`.\dev.ps1 audit-meteorites` removes flights from the progression graph and grants every possible block from each reachable Core recipe. The audit fails if a surveyed recipe runs, a planetary ore becomes available, or a drop unlocks a new world, research, voltage or elevator tier.

## Material loops

`.\dev.ps1 audit-cycles` looks for recipes that give back more than they took, over up to eight steps with one input each. It finds 34, all of them wanted:

| Loops | Route |
| ---: | --- |
| 20 | Mana recipes double an ingredient with a catalyst. |
| 12 | The Pure Daisy turns ice into packed and blue ice, which give 9 or 81 dust. |
| 1 | Sugar cane gives four times the water it was grown with. |
| 1 | Apothic Enchanting makes four echo shards out of one. The first has to be found. |

A second search solves for pairs of jobs with several inputs and side products. It finds the same mana recipes in their other machines, the echo shard, and four recipes that fill honey bottles and Gjallar Horns with magic and return the empty container with 250 mB.

Neither search counts energy, mana, experience or tool wear, and longer mixed loops are not covered.

### Comparing recipe changes

Equal totals can hide a new loop if another path disappears. Save the earlier
report after a full `verify-pack`. Refresh that export on the new revision
before running the second command.

```bash
uv run scripts/dev.py audit-balance --output local/dev/balance-before.json
uv run scripts/dev.py audit-balance --compare-loops local/dev/balance-before.json
```

The comparison checks every deterministic path and multiplier, the jobs and
surplus from each mixed batch, and both directions of each profitable exchange.
It ignores report order. If anything changes, the command fails and prints
the first added or removed result in each group. Review the two reports before
changing a recipe. A renamed job can appear as a removal and an addition.
The new report defaults to `local/dev/balance.json`. Choose a separate
`--output` if that file holds the earlier report.
