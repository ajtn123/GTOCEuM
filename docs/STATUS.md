# Status

GTOCEuM is in development. The last full progression audit predates the mining redesign. **Nobody has played the pack from start to end yet.**

`.\dev.ps1 status` counts what is ported and left out. The [porting page](PORTING.md#references) says which commits of GTO and the other projects the port follows.

## What is there

| Area | State |
| --- | --- |
| [Materials, items and blocks](core/materials.md) | Ported |
| [Chemistry](ARCHITECTURE.md#chemistry-and-natural-fluids) | 834 shared material bindings, four process slurries, 36 industrial recipe groups, 9 GT8 base groups and 45 plant definitions. The [reaction catalog](core/recipes.md#chemical-reactions) covers 1,172 transformations across 1,219 routes plus 21 electrodes. Single blocks handle heat treatment, filtration, solvent recovery and gas compression. [Reactor controls](core/production.md#chemical-reactors) cover 37 single-block programs and 47 in a lined vessel. The MV steel build runs 59 recipes, 16 with adjustable settings. The [Chemical Plant](core/production.md#chemical-plant) has two to four independent chambers. The [Chemical Complex](core/production.md#chemical-complex) has eight to sixteen with linked outlets and individual reactor or polymerization modes. Both support 47 adjustable programs, shared [pressure reservoirs](../mods/gregtech-chemistry/README.md#supplying-pressure) and optional [vacuum pumps](../mods/gregtech-chemistry/README.md#using-a-vacuum-pump) for five directions. The [Vacuum Drying Furnace](core/production.md#vacuum-drying-furnace) accepts tray banks and a vibration unit. [Paired cells](core/production.md#electrochemistry) check charge, membrane and metal deposition. |
| [Mineralogy](core/ores.md) | 157 grid veins and four special deposits across 20 worlds, plus 28 reservoirs, lake placements and atmospheric collection. All 213 specimens have [Pastoral ore textures](pack/rendering.md#mineral-textures). |
| [Mining](core/mining.md) | Finite shafts, terraced pits, player-supplied backfill and remote work orders. The integration tests still need an in-game run. |
| [Recipes](core/recipes.md) | Ported, except for mods and systems that the pack lacks |
| [Machines](core/machines.md) | Ported. Every machine left out has a [reason](core/machine-coverage.md). |
| [Research](core/research.md) | All 153 nodes, templates, data centers and sampling |
| [Space](core/space.md) | 15 worlds and 12 orbits, stations, the elevator, the Dyson sphere and the Eye of Harmony |
| [AE2](core/ae2.md) and [power](core/power.md) | ME machines, the Ancient World and power over ME networks |
| [Magic](core/magic.md) | Mana and Source, Alfheim, Gaia Spirits and resonance |
| [Quests](pack/quests.md) | 15 tech chapters, two magic chapters, Mineralogy in Natural History and GregTech in Miscellaneous |
| [Artwork](pack/rendering.md) | Original textures for items, blocks, machines and parts, progress bars, recipe panels, machine sounds and effects on 22 machine types |
| [Settings](pack/configuration.md) | Defaults for the mods that affect progression |

## What is left

| Area | Work |
| --- | --- |
| Playing | Play the [survival route](progression/survival.md) and all quest chapters by hand, with the layout of the quest book and the hard Guardian of Gaia. Refresh the survival export after the mining changes. |
| Looks | Check [four states on 501 machine fronts](pack/rendering.md#reading-a-controller), the [recipe panels](core/recipes.md#recipe-viewer), machine sounds, newest parts, machine effects, magic blocks, resonance machines and the reactor window in a client, with and without Photon. Check Far Orbits' skies. Translate what is still untranslated. |
| Servers | Longer runs with several teams, chunk unloading and many players. Test ME power, optical computation and extraction together. |
| Factories | Build the [supply of the Eye of Harmony](progression/factory.md#sustained-load) for real, and measure late factories before changing their costs. |
| Space | Try more seeds than the two tested ones. |
| Reactions | Run `chemistry_reactions` before and after reload. Verify reactor crafts, the [28 controller and upgrade recipes](core/production.md#chemical-controller-costs), four-machine Assembler batches, dismantling and recycling. Check the reusable Chemical Plant and Industrial Flotation Cell before and after payment and dismantling. Test both ordered Assembly Line cases. Test four steel batches, a blocked gas outlet and a saved PTFE job with one steel wall. Check 1,843 complete recipes including GT8 copies, 34 resin engraving options, wet sifting, 21 electrode templates, titanium yields, hot ingots, compact gas tiers, controls, slots, locks, pause and save recovery. Run `gto_electrochemistry` and `gto_electrochemical_workstation` for salt, acid, water, rotor coating and blocked outputs. Check brine recovery and crystal recycling and compare throughput before retiring alternatives. Check the two palladium routes and osmium cuts. Check the 170 petroleum cuts, carbon fractions, ruby rods, polymer heat contacts, 20 standard and two sterile cleanroom gates and both nylon machines. Use the full-world FactoryLines check for the plant’s paid batches, colored hatches, pipe upgrades, cyan pressure supply, pump loss at 80 kPa and recovery. Check the four Plant panels, all sixteen Complex addresses, linked products, simultaneous modes and Thread Hatch removal. Check the K button on ULV, LV and large reactors. Compare active and next conditions after save and reload. Verify JEI hints and costs for reactors, Retorts and Evaporators in a client. Check each new direction, cold-favored dimerization, the peroxide loop and reusable fluid tanks. Run both ester cycles, the three alcohol and ammonia selectors, the cleanroom imide charge and the revised trimethylamine recipe. Check tower-only air, circuit 12 on cracked naphtha, circuit 1 for fermentation, PCB coolant and both rocket fuel grades. Check crushed and washed gemstones, 17 small rare-earth dusts, the 50% adamantine roll and both hydride cuts. Run `gto_processing_tanks` with excess solvent and a manifold removed mid-batch. In FactoryLines, repair the aerator during four flotation charges, move the actual froth into the dryer, remove a tray and cut the vacuum. Check that the line yields one set of products. Check the glycerol circuits, ammonium chloride recovery and corundum roasting. Compare the two stainless steel charges, heated liquid tin and lanthanum cleanroom. Check the two neutron activator recipes, trace sulfate, caesium bath and both furnaces. Continue heating, cooling, vacuum services and measured separations. |
| Chemistry | Check GT8 alone, GT8 with Chemistry, and the full pack in game. Verify a single set of base recipes after reload, fuel values, the three standalone plants, pack structures, catalyst and membrane wear, water stages and exposure. Test buckets, tags, tanks, lunar loot, atmospheric collectors, the first oxygen fill, Extra Botany mana exchange and reservoir depletion. Refresh the login and supply exports. |
| Mineralogy | Test fresh chunks, yields, gem pockets, Blacklight reactions, prospecting and variety processing in game. Check [mineral textures](pack/rendering.md#mineral-textures) and inventory icons before and after reloading a resource pack. Test regional deposits, satellite leads, actual cuts, backfill, protection, restarts and the elevator shipment limit. |
| [Ars Meteorites](forks/ars-meteorites.md) | Design an optional, single-use summoning array. An advanced spell consumes the multiblock and calls down a meteorite with dramatic visual effects. Keep this ritual separate from routine ore production. |
| Settings | Review permissions and claims on servers, performance, and defaults of client mods. |
| Release | Review the pinned mods and follow the [rules for publishing](LICENSING.md#publishing). |

Not planned: [organs and implants](core/organs.md). GTOCore's monitors are All Rights Reserved, so displays would need a design of their own.
