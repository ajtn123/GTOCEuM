# Documentation

| Page | Contents |
| --- | --- |
| [Status](STATUS.md) | What works and what is left |
| [Architecture](ARCHITECTURE.md) | Where things are and where new work belongs |
| [Development](DEVELOPMENT.md) | Commands to build, play, test and package |
| [Porting](PORTING.md) | How GTOCore's content gets here, references and syncing |
| [Licensing](LICENSING.md) | What may be added and published |
| [Localization](../localization/README.md) | Texts and translations |

## Core

What GTOCEuM Core has, how to use it and where it differs from GTOCore.

| Page | Contents |
| --- | --- |
| [Materials](core/materials.md) | Materials and tag prefixes |
| [Ore generation](core/ores.md) | Vein conversion, host rocks and ore block ownership |
| [Items, blocks and fluids](core/items-and-blocks.md) | Converted content, tools and equipment |
| [Recipes](core/recipes.md) | Recipe types, IDs and differences |
| [Machines](core/machines.md) | The structure system and the machines without a page of their own |
| [Production](core/production.md) | Heat, electrochemistry, extraction, arrays, fusion and nanites |
| [Power](core/power.md) | Energy over ME networks |
| [Research](core/research.md) | Scanning, data centers and computation |
| [Space](core/space.md) | Worlds, stations, the elevator, the Dyson sphere and the Eye of Harmony |
| [AE2](core/ae2.md) | ME machines, terminals and the Pelara Mirror |
| [Portable cells](core/portable-cells.md) | Cells to carry |
| [Magic](core/magic.md) | Mana, Source, Alfheim and resonance |
| [Organs](core/organs.md) | A GTOCore system that is not ported |

## Pack

| Page | Contents |
| --- | --- |
| [Mods](pack/mods.md) | Which mods, why, and what core changes in them |
| [AE2 add-ons](pack/ae-addons.md) | ExtendedAE, wireless terminals and cards |
| [Configuration](pack/configuration.md) | Every changed setting |
| [Transportation](pack/transportation.md) | Ways to travel |
| [Quests](pack/quests.md) | Chapters, task types and IDs |
| [Rendering](pack/rendering.md) | Artwork, effects and shaders |

## Progression

| Page | Contents |
| --- | --- |
| [Survival](progression/survival.md) | The route from flint to the end, and the audits |
| [Research](progression/research.md) | When research becomes possible |
| [Factory plan](progression/factory.md) | Material and energy for every stage |
| [Balance](progression/balance.md) | The pack's balance rules |

## Forks and mods

[GregTech Modern](forks/gregtech-modern.md), [ModularUI](forks/modularui.md), [Applied Energistics 2](forks/applied-energistics-2.md), [Ars Nouveau](forks/ars-nouveau.md), [Better P2P](forks/better-p2p.md), [Ars Meteorites](forks/ars-meteorites.md), [Stellaris and Far Orbits](forks/stellaris.md), [Botania](forks/botania.md), [Building Gadgets](forks/building-gadgets.md)

## Generated lists

Scripts write these, so do not edit them:

| Page | Contents |
| --- | --- |
| [Machines left out](generated/left-out-machines.md) | Which of GTOCore's machines and builder calls are missing, done another way or not wanted, and why |
| [Recipes left out](generated/left-out-recipes.md) | The same for its recipes |
| [Dependencies](generated/dependency-forest.md) | Which mod needs which |

## Writing

- Describe how things are. Plans and results of old test runs belong in issues and commits.
- Give each fact one place and link to it.
- `.\dev.ps1 check-tools` checks links, headings and mentioned commands.
