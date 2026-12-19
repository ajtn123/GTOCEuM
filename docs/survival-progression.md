# Survival progression

## First crafting table

1. Break gravel for three flint and leaves for two sticks. Gravel can be placed and broken again.
2. Stack one flint over one stick in the inventory grid to craft the Farmer’s Delight knife. Cut short grass with it. A cut that produces wheat seeds can require another attempt for plant fiber. Shears preserve the grass instead.
3. Place two flint across the top row, then plant fiber and a stick below, to make the GregTech flint axe.
4. Harvest a tree, turn logs into four planks and fill the inventory crafting grid. Normal difficulty uses the vanilla crafting table recipe.

Run `./dev.ps1 verify-space --reuse --start-only` after staging. The dedicated test samples block loot from distinct generated locations within twelve chunks of spawn. It gathers flint and sticks first, checks the knife against empty hands and shears, and feeds each result into the live crafting manager. It tests drops and crafting in a fresh world. It does not check walking paths, harvest time or hostile encounters.

Stable and Stellaris development both passed with seeds 271828 and 314159. The first seed took 33 gravel and 177 leaf samples, the second took 25 and one. These counts describe the fixtures, not a fixed cost.

## Mining on the first load

GregTech prepares its dynamic loot tables before Minecraft loads the loot registry. Generating these tables with the recipes was too late for the first startup. A manual reload could mask the problem.

The recipe test checks raw tin, raw iron, Silk Touch tin ore and the LV macerator before a reload. The datapack reload test repeats those checks. Both dedicated profiles also check the guaranteed product of a naturally generated ore in each sampled destination, including the Solar Surface. Random host-stone dust is a bonus.

## Exploration and scanning

Dungeon, igloo and shipwreck treasure chests can contain copper coins. Dungeon rolls add one to twelve with weight six. Igloos and shipwrecks add one to eight with weight three. The remaining entries and number of rolls come from the chest. Eight coins upgrade to one coin of the next material. The reverse recipe returns all eight. A gold coin for the Virtual Coin Currency scan therefore costs 512 copper coins. The scan is optional.

| Tier | Denomination |
| ---: | --- |
| 0–3 | Copper, cupronickel, silver, gold |
| 4–6 | Osmium, naquadah, amprosium |
| 7–9 | Adamantine, infinity, neutron |

## From steam to the endgame

Run `./dev.ps1 verify-pack --reuse` after staging the stable pack. Add `--stellaris-dev` for the other profile. Both full runs export the loaded recipe graph and check 19 milestone builds. To rerun the check against an existing export, use `python scripts/dev/survival.py --check`. Add `--json` for exact target quantities, nominal durations, peak fusion ignition, fuel ticks, crystal assembler AE and outstanding recipe IDs.

| Stage | What to make or do | What the check requires |
| --- | --- | --- |
| Stone | Make the knife, axe and workbench, then a stone pick and a furnace. | Generated drops through the workbench and loaded recipes for the remaining steps. |
| Bronze | Mine copper and tin, smelt bronze, run a boiler, alloy smelter and macerator. Build the primitive blast furnace. | Water, fuel, the low-pressure machines and the primitive controller. |
| ULV | Make the kiln and hatch, motor, pump, piston, robot arm, conveyor and regulator. Prepare the first LV turbine and electronic circuit. | Steam only. Steam can run nominal LV recipes for glass and steel before the first electric grid. |
| LV | Run the turbine, make a hull, assembler and storage. | A basic circuit, motor, ULV Super Chest and Tank. Emptying a storage block is insufficient to make the first one. |
| MV | Build the electric blast furnace and process Dark Steel. | A hull, motor, scanner and Precision Steam Mechanism. The separate core audit also checks Dark Steel without an alloy blast smelter. |
| HV and AE2 | Build the [Ancient Reactor](core-ae.md#ancient-world-and-meteorites) with four diamond blocks and four steel blocks. Brush suspicious Sky Stone. | A powered inscriber, 1k item cell, controller, drive, cable, pattern provider, molecular assembler, crafting unit, wireless terminals, import and export cards, quest detector, monitor, tier II card and interface, ExtendedAE buses and I/O port, and two [ME teleportation endpoints](transportation.md#me-teleportation). The bridge pair needs 16 rings, two chambers and two entangled singularities. |
| ME expansion | Assemble dedicated resource cells at EV. Easy Villagers supplies captured villagers by picking them up in the world. | A tier III speed card and interface, Pattern Content Access Terminal, factory cell and white concrete cell. The audit separately checks all 16 concrete colors. |
| EV and Moon | Assemble and scan a lunar survey chip. Fit a tier 1 drive, oxygen module and full suit. | A rocket, pad, engineering station, fluid cell, 2,000 mB fuel for two launches and a sample 1,000 mB oxygen fill. The fill is a production target, not an endurance guarantee. |
| IV | Start recording assembly templates. | IV motor and scanner, Recipe Exporter, MK I crystal and Rocket Assembler. |
| LuV | Advance chemical processing and assembly. | LuV motor and Chemical Plant. |
| ZPM | Run the HPCA, optical link and data center. | ZPM motor, computing and cooling parts, optical pipe, both hatches, HSS-S glass, MK II crystal, sampling station and holder. |
| UV | Upgrade a pair of ZPM scanners to unlock wetware. Build an orbital materials factory with a tier 6 drive in the Rocket Assembler. Set up the station in Earth orbit. | UV motor, elevator controller and Orbital Fine Materials Factory. The factory must also work as a first acquisition with every elevator source removed. |
| First elevator | Install one controller, 18 mechanical casings, four internal supports, a module base, a power module and two hatches. | One UHV motor, HV input bus, UV energy hatch and 256 spools in the bus. The cable stock remains in place during operation. |
| UHV | Upgrade two UV scanners with UHV equipment. | UHV scanner, MK III crystal, UHV fusion and Stellar Forge. This and subsequent checks use the diagnostic magic scenario below. |
| UEV through OpV | Progress through the motor tiers and unlock higher computation. | One motor at each tier, MK IV at UIV, MK V at OpV, UEV fusion and the Gravity Bending Device. |
| Cosmic | Supply high-current hatches and complete both assembly lines. | MAX motor, Eye of Harmony and Hyperdimensional Drone. Some demands exceed one MAX amp. |

The [first-cell world test](core-ae.md#verification-and-limits) runs independently of the HV equipment list. It starts with LV machines, power and prepared materials and obtains its presses from natural deposits. It checks the processor and storage route within that workshop. The HV milestone groups a larger network and the bridge pair in one bill.

### How to read the results

The [survival audit](../scripts/dev/survival.py) starts with access to the Overworld. World actions require their listed tools, dimensions and supplies. The server exports actual ore drops, positive bedrock fluids, scanner rewards, crystal capacities, machine hosts and condition values. First acquisition requires all ingredient groups, a compatible machine, power, an accessible environment, research prerequisites and the required recording carrier. Unavailable cycles cannot seed themselves. Personal rewards are optional.

The stable graph reaches all 363 assemblies, 153 research nodes and 153 scan targets with no grants. All 26 installed surface and orbit records have a route. The development profile adds Mars for 27. The [Botania and GregTech magic chain](magic-progression.md#laureril-and-well-of-wisdom) now supplies all nine original scenario inputs. The check also requires the twelve relics and the mead that open [Alfheim](magic-progression.md#entering-alfheim), and fails if Gaia Spirits have a route without the Guardian. Both profiles also reach LV/MV Mana and Source Hatches, ULV–MV Mana Generators, the LV Primitive Magic Energy absorber the [larger mana machines](magic-progression.md#larger-mana-machines) and the [resonance tier](magic-progression.md#resonance) up to Star Stone XII without grants. The in-memory magic scenario reaches the same totals on both profiles. A scan discount can arrive after the first unlock if the team can already afford the full computation cost.

For a material breakdown, run `python scripts/dev/survival.py --bill 256 nanotube_spool`. Each bill rounds up whole operations, shares co-products and reserves reusable tools. It expands the selected inputs to gathering or scenario sources. The milestone targets include specified machines and equipment. Additional host machinery, networks and dimension access are checked separately and are not charged to each bill. Results use base machine ticks, nominal energy and mean random yields. They do not predict elapsed time, storage sizing, tool wear, trip count or the cheapest build.

The checks use item and fluid IDs. Components, placement space, player travel, hostile encounters and the sustained throughput of every factory are outside the graph. Dedicated worlds, formed-machine tests and flight fixtures cover representative cases. A single uninterrupted survival playthrough remains unverified.

### Remaining core recipe routes

The report classifies 71 blocked core jobs in both profiles. The check fails on an unclassified missing route. These are job counts, so multiple recipes can share one unavailable input.

| Jobs | Reason |
| ---: | --- |
| 1 | The Magebloom mesh, whose carbon fiber has no source in GTOCore either. Nothing uses the mesh. |
| 54 | Raw ore variants of 17 materials that no vein in GTOCore holds either, such as Mithril, Enderium and Vibranium. An available refined metal does not establish a raw ore drop. |
| 7 | Command-block derivatives requiring operator items. |
| 2 | No verified repeatable source for the villager spawn egg and Zero Point Module fragments used by these jobs. |
| 6 | Four doped diamond seeds and two curved-plate routes without an initial doped gem or special beryllium alloy. |
| 1 | An expert-only fluid input in a normal-preset recipe. |

The graph also contains native and add-on recipes used to construct the chain. Their unrelated decorations, optional dimensions, alternate recipes and magic content are excluded from this residual core count. See [supply sources](supply-sources.md) for the older ingredient-only comparison.
