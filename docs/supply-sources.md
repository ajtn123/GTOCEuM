# Survival supply sources

Run `./dev.ps1 verify-pack` and then `python scripts/dev/supply_sources.py`. Add `--json` for each item or fluid and all its consuming recipes. The script reads the complete root set recorded before any diagnostic grants. The smaller unresolved report drops recipes whose outputs already have another route, so it cannot reconstruct this set. A new unclassified root fails the script.

## Initial classification

The 2026-12-16 stable baseline had 551 distinct missing inputs. Classification never grants an item or a fluid. The full lists are in [supply_sources.py](../scripts/dev/supply_sources.py).

| Count | Class | Evidence and disposition |
| ---: | --- | --- |
| 518 | Ore variants | 37 materials each have 14 host-stone variants registered by GregTech. Processing a block via the hammer, furnace or macerator does not imply that block generates. Keep these variants out of starting resources. Planetary sources use installed dimensions and actual vein entries. |
| 9 | Magic production | Upstream MagicRecipesA and MagicRecipesB provide the Gaia soul, buffers, solvents and catalysts. Track separately pending magic progression. The diagnostic grants only the soul. |
| 6 | Magic recycling | The three lenses and three wood rods appear in generated recycling. Recycling does not supply the first item. |
| 6 | LV, MV and HV 16A hatches | Restored the input and output assemblers from HatchRecipe. Each needs the corresponding 4A hatch, transformer, two octal wires and four plates. |
| 3 | Controller byproducts | Reactor heat produces hot or supercritical sodium potassium. Flocculation returns waste from the chloride dose. The graph requires controller items, inputs and the associated cycle. Machine tests assert fluid identity and quantity. |
| 2 | Converted recipes | Restored isobutylene from the two-catalyst reaction furnace and dicarboxy biphenyl dust from the large chemical reactor. |
| 2 | Missing sample components | NewResearchSystem assembles MK IV and V crystals with three components each. The public reference registers both components without their production recipes. |
| 1 | Terrain replacement | The Far Orbits Saturn Ring noise settings and block loot table use its own stone. The staged macerator accepts that drop. |
| 1 | Expert processing | The normal preset now mixes hydrogen and deuterium for the catalyst separation job. The expert chain remains separate. |
| 1 | Missing parts process | GTOPartsRecipeHandler returns chromic acid waste when plating turbine rotors. |
| 1 | Equipment component | The generator uses a cluster made from 1,024 tier 0 hearts. The two repeatable recipes use a goat or sheep spawn egg, available through Apothic Spawners. |
| 1 | Recycler salvage | The Recycler can recover Zero Point Module fragments from scrap boxes. The Packer consumes 64 per module. Dynamic Recycler rolls are checked separately by the survival audit. |

The restored routes, including the heart component and late crystal components, removed 16 roots. The remaining 535 include 518 ore variants. The gravity bending device requires Laureril rods from a separate unseeded material cycle. It is absent from this root list because the graph contains conversion recipes for the material.

## Evidence limits

The staged server writes `supply-graph.json` beside the unresolved reports. It includes registered machine hosts and tiers, GT recipe voltage, amperage, duration, conditions, quantities and chances. A listed host may still require an unavailable controller, structure, template, energy supply or research node. The material pass assumes non-core inputs are supplied and checks initial availability before adding outputs. It does not establish a fresh-world route.

The [full survival check](survival-progression.md#from-steam-to-the-endgame) also uses the native recipe loaders, world activities, survey and scan income, power delivery and environment. Use its figures for progression decisions. The smaller checks below isolate regressions in the core portfolio and assume that external inputs are available.

## Machine and research constraints

Run `python scripts/dev/progression.py --check` after staging. Use `--stellaris-dev` for the second profile. Provide item names to print the first route the audit found, ingredient quantities, host definitions and nominal costs. For example, `python scripts/dev/progression.py --tier HV rocket_drive_1` limits the search to 512 V. The optional `--magic` scenario supplies three deferred resources in memory only.

The check starts with the same core environmental sources as the ingredient audit. It also requires a host whose tier can run the recipe, a matching carrier and a recording machine for gated assembly recipes, and a path through the prerequisite tree. The first computation discount can come from scanning an available sample. Later nodes may use the data center. Fusion additionally requires sufficient startup capacity with sixteen power inputs. Every mandatory group needs a witness before an output can supply another recipe. Recipes cannot create their own first ingredient, controller or recording carrier.

| Scenario | Blocked assemblies out of 359 |
| --- | ---: |
| Ingredient-only baseline | 147 |
| With machine, carrier and prerequisite checks | 245 |
| Also supply the unstable Gaia soul | 245 |
| Supply only water from the Well of Wisdom | 151 |
| Supply both the water and soul | 1 |
| Supply both plus a Laureril ingot | 0 |

The water is the first missing link in a loop. The arc generator uses it to make Astral Silver for Fluxed Electrum. The Circuit Assembly Line needs a double Fluxed Electrum plate. The MK3 space drone used to drill for that water needs UEV circuits. The upstream extractor drains a full MythicBotany Gjallar Horn and returns the empty horn. That mod is absent. The Gaia soul gates Transcending Matter. The Gravity Bending Device needs 32 Laureril rods. The diagnostic assumes repeatable supplies and does not grant anything to players.

### Milestone checks and limits

| Nominal recipe voltage | Checked outputs |
| --- | --- |
| ULV | Primitive blast furnace hatch, brick kiln and six ULV components |
| MV | Precision steam mechanism, including the Dark Steel gear |
| HV | Planet data chip, scan satellite, first rocket drive and data exporter |
| LuV | Data center |
| Uncapped diagnostic | UHV and UEV fusion computers, Stellar Forge, Eye of Harmony, MAX motor and all assembly recipes |

The cap limits recipe voltage. It does not model the earliest age of every ingredient. For example, the Dark Steel blast recipe uses 120 EU/t and upstream intends two LV energy hatches to supply the blast furnace. The data exporter requires an IV scanner even though its assembler recipe costs only 300 EU/t.

The graph assumes non-core ingredients and hosts, valid structures, correct dimensions, sufficient research points, power and output space. It treats material forms as repeatable, ignores most stack components and leaves non-core supply routes unexpanded. The current milestone checks cannot establish survival acquisition. Keep these assumptions visible when comparing the two audits.

## Batch quantities

Run `python scripts/dev/progression.py --bill 1 --tier MV --exclude-machine gtceu:alloy_blast_smelter precision_steam_mechanism` to inspect the early Dark Steel route. The JSON includes operation counts, item or fluid demand, reusable GT ingredients, base EU, summed machine ticks and peak fusion startup EU. Multiple targets share the same count. Names accept a namespace or the default core namespace. Fluids use `fluid/` before the name.

The early route runs the mixer three times and the electric blast furnace eight times. The gear, two regulators and their component chains bring the total to 609,440 base EU and 6,310 machine ticks, assuming external inputs and equipment are ready. The initial space equipment check covers a chip, satellite, drive and exporter. It totals 625,200 base EU and 1,940 machine ticks with the same assumptions.

The planner rounds each batch up, shares simultaneous products of the selected recipe and reserves the largest per-job requirement for GT catalysts. Crafting slots count as individual uses, including tools. Each external material remains a leaf. No credit is taken for leftover containers, tool durability, incidental byproducts from other recipes or parallel execution. The selected first route can be expensive. Its cost is not a minimum or a measure of elapsed play time.

By default, missing guaranteed yields appear under `unverified`. Use `--expected` to plan using the mean output at the base chance, with each such dependency listed under `stochastic`. This is a throughput estimate. Actual random results can leave a batch short. Neither option grants resources. The separate `--magic` diagnostic lists its assumptions under `diagnosticGrants`.
