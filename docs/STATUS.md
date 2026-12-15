# Port status

Run `.\dev.ps1 status` for counts and `.\dev.ps1 port-diff HEAD` for local changes. The counts come from generated inventories and test definitions. Only a server run measures loaded recipe IDs.

## Current checkpoint

The [electroplating bath and giant workstation](core-port.md#electrochemistry) support parallel reactions and membrane wear. Run `.\dev.ps1 verify-core gto_electrochemistry` for separate inputs and `.\dev.ps1 verify-core gto_electrochemical_workstation` for shared inputs and mode switching.

The [flow fuel cell](core-port.md#flow-fuel-cell) charges and discharges six electrolytes. Run `.\dev.ps1 verify-core gto_flow_fuel_cell` for the iron-chromium cycle and `.\dev.ps1 verify-core gto_chemical_energy_devourer` for its crafting dependency, air intake, lubricant and boosted generation.

The normal preset includes 153 research nodes for machines, components, energy, AE2, nanites, space and base technologies. Use `/gto_research tree` for the team view and `/gto_grid map` for loaded towers and links. Data centers apply bonuses for slot capacity and distinct stored recipes. Teams can [record regular and suprachronal assembly templates](core-port.md#recording-assembly-line-templates) in an IV Recipe Exporter or a formed data center. Powered optical banks share templates across teams. Scanner backups require a matching blank carrier.

All 75 GameTests passed in standalone core and both staged profiles. Core emitted 6,113 recipe IDs. Stellaris 2.0.11 retained 6,169 IDs across reload and 2.1.0-alpha-1 retained 6,170. Diagnostics reported six known missing item or block references and 10 core or 11 pack lookup conflicts. See [framework checks and remaining work](BLOCKERS.md).

## Remaining work across the project

Component printers use scanner-programmed discs. Dedicated tests cover bedrock fluid depletion, Starcore mining under ME storage pressure and optional photovoltaic mana generation. Six Stellar arrays and four switches sustained 294,912 CWU/t capacity for 400 ticks. A six-launch Earth receiver fed the grid and twelve UIV mixers produced PCB coolant. The test meters distribution and supplies raw ingredients.

Use `/gto_starmap` or the Star map button during flight to see installed destinations, team surveys, drive and suit requirements and full-sphere computation demand. Stellaris handles destination selection.

| Area | Remaining work |
| --- | --- |
| [Space and world generation](forks/stellaris.md) | Connect physical power distribution and coolant ingredient supply. Scale computation to Saturn and Pluto. |
| Space travel and survival | Check [planet selection, satellite and elevator controls](core-port.md#space-progression) by hand. Check suit warnings and shelter behavior in the client. Extend the survey map with research and quest guidance. |
| [Research](core-port.md#research) | Trace high-tier ingredient supply and add scan targets as the corresponding equipment becomes available. |
| [Machine framework](core-port-machines.md) | Extend controller coverage beyond the verified assembly lines, optional factory modules, nanite processing and block conversion rooms. |
| [Recipe and content coverage](core-port-recipes.md) | Compare GregTech loaders, port deliberate changes, fill conditions, modifiers and high-tier component chains, and resolve missing tags and recipe conflicts. Cover special items, blocks, batteries, armour and covers with custom behavior. |
| [AE2 and automation](core-ae.md) | Extend mixed vault, pattern and catalyst coverage, machine integration and remaining add-on recipes. Check disconnects, restarts and item accounting. |
| [Wireless systems](core-port.md#wireless-energy) | Stress-test the grid map and wireless links across server restarts. |
| [Pack integrations](mod-integration.md) | Finish cross-mod recipes, replacement behavior and optional integration checks. |
| Player experience | Write original quests and rewards, connect progression to JEI and Jade, show running jobs, and finish localization, models and effects. Port shared library features under their original licenses as needed. |
| Release checks | Exercise fresh-world progression through endgame, multiplayer teams, save upgrades, reconnects and client performance. Review pack pins, asset permissions and distribution notices. |
| Magic (last) | Reconcile Botania progression, mana and Ars Source transfers with GT and AE2. |

## Development references

Prioritize shared framework gaps in [blockers](BLOCKERS.md). Extend the converters when one change unlocks a group of machines or recipes. Defer isolated exceptions. Update this page when the recommended starting point changes.

Use the [architecture map](ARCHITECTURE.md) to locate code, the [porting lookup](PORTING.md) for API examples and [development commands](DEVELOPMENT.md) for verification.
