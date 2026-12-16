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
| 1 | Expert processing | Hydrogen deuterium is produced by ExpertFluidProcessing, disabled in the normal preset. |
| 1 | Missing parts process | GTOPartsRecipeHandler returns chromic acid waste when plating turbine rotors. |
| 1 | Omitted equipment integration | The cardiomyocyte cluster belongs to the omitted upstream equipment chain. |
| 1 | Unverified salvage | Packer consumes 64 zero point module fragments. No source is assumed from that recipe. |

The first fixes removed 12 roots. The remaining 539 include the 518 ore variants. The gravity bending device requires Laureril rods from a separate unseeded material cycle. It is absent from this root list because the graph contains conversion recipes for the material.

## Evidence limits

The staged server writes `supply-graph.json` beside the unresolved reports. It includes registered machine hosts and tiers, GT recipe voltage, amperage, duration, conditions, quantities and chances. A listed host may still require an unavailable controller, structure, template, energy supply or research node. The material pass assumes non-core inputs are supplied and checks initial availability before adding outputs. It does not establish a fresh-world route.

## Machine and research constraints

Run `python scripts/dev/progression.py --check` after staging. Use `--stellaris-dev` for the second profile. Provide item names to print the first route the audit found, ingredient quantities, host definitions and nominal costs. For example, `python scripts/dev/progression.py --tier HV rocket_drive_1` limits the search to 512 V. The optional `--magic` scenario supplies three deferred resources in memory only.

The check starts with the same core environmental sources as the ingredient audit. It also requires a host whose tier can run the recipe, a matching carrier and a recording machine for gated assembly recipes, and a path through the prerequisite tree. The first computation discount can come from scanning an available sample. Later nodes may use the data center. Fusion additionally requires sufficient startup capacity with sixteen power inputs. Every mandatory group needs a witness before an output can supply another recipe. Recipes cannot create their own first ingredient, controller or recording carrier.

| Scenario | Blocked assemblies out of 347 |
| --- | ---: |
| Ingredient-only baseline | 147 |
| With machine, carrier and prerequisite checks | 238 |
| Also supply the unstable Gaia soul | 238 |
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

The graph assumes non-core ingredients and hosts, valid structures, correct dimensions, sufficient research points, power and output space. It treats material forms as repeatable, ignores most stack components and does not multiply an entire dependency tree into a shopping list. The current milestone checks cannot establish survival acquisition. Keep these assumptions visible when comparing the two audits.
