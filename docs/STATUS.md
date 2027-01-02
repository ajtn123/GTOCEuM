# Status

GTOCEuM is in development. The [survival audit](progression/survival.md) covers the current mining drops and machine gates. **Nobody has played the pack from start to end yet.**

`.\dev.ps1 status` counts what is ported and what is missing. The [porting page](PORTING.md#references) says which commits of GTO and the other projects the port follows.

## What is there

| Area | State |
| --- | --- |
| [Materials, items and blocks](core/materials.md) | Ported |
| [Chemistry](ARCHITECTURE.md#chemistry-and-natural-fluids) | 834 shared material bindings, four process slurries, 36 industrial recipe groups, 8 GT8 base groups, 40 dedicated plants and [three optional layouts](progression/chemistry.md#upgrading-a-cracking-unit-or-large-chemical-bath) for GT8 controllers. The [reaction catalog](core/recipes.md#chemical-reactions) covers 1,717 transformations across 1,764 named routes. Special reactions cover workpieces, cell programs, 21 electrode templates and [two heat recovery cycles](core/production.md#energy-and-heat-exchange). A second pass builds material treatments from the installed grades. Single blocks handle heat treatment, filtration, solvent recovery and gas compression. [Reactor controls](core/production.md#chemical-reactors) cover 37 single-block programs and 47 in a lined vessel. The MV steel build runs 59 recipes, 16 with adjustable settings. The [Chemical Plant](core/production.md#chemical-plant) has two to four independent chambers. The [Chemical Complex](core/production.md#chemical-complex) has eight to sixteen with linked outlets and individual reactor or polymerization modes. Both support 47 adjustable programs, shared [pressure reservoirs](../mods/gregtech-chemistry/README.md#supplying-pressure) and optional [vacuum pumps](../mods/gregtech-chemistry/README.md#using-a-vacuum-pump) for five directions. The [Rare Earth Centrifuge](core/production.md#rare-earth-recovery) supports rotor banks and a researched cascade. The [Crystallization Chamber](core/production.md#crystallization-chamber) checks coil heat and accepts precision cooling. The [Vacuum Drying Furnace](core/production.md#vacuum-drying-furnace) accepts tray banks and a vibration unit. [Paired cells](core/production.md#electrochemistry) check charge, membrane and metal deposition. |
| [Chemical production checks](progression/routes.md) | Automated checks cover GT8 alone, GT8 with Chemistry, the [Core test profile](DEVELOPMENT.md#tests) and the full pack. They compare production routes across reloads and exercise the three standalone machines, chamber isolation, membrane and catalyst wear, and exposure. The progression model verifies 59 steel reactor jobs and 577 lined jobs through HV, both pipe upgrades and all 1,638 electrochemical registrations. |
| [Chemistry in a running world](DEVELOPMENT.md#logins) | Client checks cover Creative inventory, fluid models, [JEI and machine controls](pack/rendering.md#chemistry-windows). Two [paid Plant orders](core/production.md#chemical-plant) survived a world restart, a backup restore and a two-player recipe reload with a chunk unload and reconnect. |
| [Mineralogy](core/ores.md) | 157 grid veins and four special deposits across 20 worlds, plus 28 reservoirs, lake placements and atmospheric collection. All 213 specimens have [Pastoral ore textures](pack/rendering.md#mineral-textures). |
| [Mining](core/mining.md) | Finite shafts, terraced pits, player-supplied backfill and remote work orders. The integration tests still need an in-game run. |
| [Recipes](core/recipes.md) | Ported. Each recipe left out has a [reason](generated/left-out-recipes.md), and a few are [still missing](generated/left-out-recipes.md#missing). |
| [Machines](core/machines.md) | Ported. Each machine left out has a [reason](generated/left-out-machines.md). |
| [Research](core/research.md) | All 153 nodes, templates, data centers and sampling |
| [Space](core/space.md) | 15 worlds and 12 orbits, stations, the elevator, the Dyson sphere and the Eye of Harmony |
| [AE2](core/ae2.md) and [power](core/power.md) | ME machines, the Pelara Mirror and power over ME networks |
| [Magic](core/magic.md) | Mana and Source, Alfheim, Gaia Spirits and resonance |
| [Quests](pack/quests.md) | 15 tech chapters, 15 magic chapters, Mineralogy in Natural History, and GregTech and the [catalogs](pack/quests.md#catalogs) of machines and circuits in Miscellaneous |
| [Artwork](pack/rendering.md) | Original textures for items, blocks, machines and parts, progress bars, recipe panels, machine sounds and effects on 22 machine types |
| [Settings](pack/configuration.md) | Defaults for the mods that affect progression |

## What is left

| Area | Work |
| --- | --- |
| Playing | Play the [survival route](progression/survival.md) and all quest chapters by hand, with the layout of the quest book and the hard Guardian of Gaia. |
| Looks | Check [four states on 501 machine fronts](pack/rendering.md#reading-a-controller), the remaining [recipe panels](core/recipes.md#recipe-viewer), machine sounds, newest parts, machine effects, magic blocks and resonance machines with and without Photon. Check the [Chemistry windows](pack/rendering.md#chemistry-windows) with Photon and review Far Orbits' skies. |
| Translations | Core and the mods in `mods/` have all their Chinese texts, except the guide of AE2 (125 pages), which only [I18nUpdateMod](pack/configuration.md#i18nupdatemod) adds. Other mods still lack about 9,200 even with it, most of them in Rechiseled, Botania and Stellaris. |
| Servers | Run longer tests with several teams, chunk unloading and many players. Add extraction to the two-player ME power and optical computation test. |
| GTOCore's content | Port the [recipes](generated/left-out-recipes.md#missing) and [machine tips](generated/left-out-machines.md#missing) that are still missing, or decide against them. |
| Machines | Decide what becomes of the [machines without a use](core/machines.md#machines-without-a-use): give them recipes or an effect, or leave them out. Write [brief tips](core/machines.md#tooltips) for the 18 multiblocks that have none. |
| Factories | Build the [supply of the Eye of Harmony](progression/factory.md#sustained-load) for real, and measure late factories before changing their costs. |
| Space | Try more seeds than the two tested ones. |
| Reactions | Compare the [measured production alternatives](progression/chemistry.md) in a survival playthrough before retiring a controller. The [route audit](progression/routes.md) tracks the 22 remaining named base builders and 150 industrial builders, including paired programs and previews. Recheck the [reactor and plant bills](progression/factory.md#lining-the-large-chemical-reactor) after changing recipes or structures. |
| Chemistry | Test long-running multiplayer factories with competing orders, chunk boundaries and changing service loads. Compare real membrane and catalyst replacement intervals with the [serial factory model](progression/factory.md). Check how players diagnose a wrong electrode, a full outlet and a pressure shortage in a working line. |
| Mineralogy | Test fresh chunks, yields, gem pockets, Blacklight reactions, prospecting and variety processing in game. Check [mineral textures](pack/rendering.md#mineral-textures) and inventory icons before and after reloading a resource pack. Test regional deposits, satellite leads, actual cuts, backfill, protection, restarts and the elevator shipment limit. |
| [Ars Meteorites](forks/ars-meteorites.md) | Design an optional, single-use summoning array. An advanced spell consumes the multiblock and calls down a meteorite with dramatic visual effects. Keep this ritual separate from routine ore production. |
| Settings | Review permissions and claims on servers, performance, and defaults of client mods. |
| Release | Review the pinned mods and follow the [rules for publishing](LICENSING.md#publishing). |

Not planned: [organs and implants](core/organs.md). GTOCore's monitors are All Rights Reserved, so displays would need a design of their own.
