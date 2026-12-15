# Port status

Run `.\dev.ps1 status` for counts and `.\dev.ps1 port-diff HEAD` for local changes. The counts come from generated inventories and test definitions. Only a server run measures loaded recipe IDs.

## Current checkpoint

The [electroplating bath and giant workstation](core-port.md#electrochemistry) support parallel reactions and membrane wear. Run `.\dev.ps1 verify-core gto_electrochemistry` for separate inputs and `.\dev.ps1 verify-core gto_electrochemical_workstation` for shared inputs and mode switching.

The [flow fuel cell](core-port.md#flow-fuel-cell) charges and discharges six electrolytes. Run `.\dev.ps1 verify-core gto_flow_fuel_cell` for the iron-chromium cycle and `.\dev.ps1 verify-core gto_chemical_energy_devourer` for its crafting dependency, air intake, lubricant and boosted generation.

The normal research preset includes component and energy progression, Bioware Supercomputing and data center overclocking. Data centers apply bonuses for slot capacity and distinct stored recipes. Teams can [record assembly line templates](core-port.md#recording-assembly-line-templates) in an IV Recipe Exporter or a formed data center. Five sampling paths still need host machines or modules.

At the [space progression](core-port.md#space-progression) checkpoint, all 60 GameTests passed in standalone core and both staged profiles. Core emitted 4,567 recipe IDs. Stellaris 2.0.11 and 2.1.0-alpha-1 each retained 4,595 across reload. Diagnostics reported nine known errors and 10 core or 11 pack lookup conflicts.

## Remaining work across the project

**The recommended next step** is the core destination registry and planetary stone ore prefixes. Far Orbits already supplies 12 destinations and their orbits. World generation, recipe conditions and machine placement can proceed before the Stellaris travel upgrade.

| Area | Remaining work |
| --- | --- |
| [Space and world generation](forks/stellaris.md) | Verify natural vein distribution and bedrock fluid yields in dedicated worlds. Connect discovery to survival scanning and travel, add distances and station checks, then implement photovoltaics, satellites, probes, the elevator, stations, Dyson machines and planet drilling. Keep world content in Far Orbits and GT rules in core. |
| Space travel and survival | Use the [local Stellaris 2.1 profile](DEVELOPMENT.md#stellaris-development-profile) to develop tier modules, destination requirements, fuel costs and orbit checks. The elevator assembler builds the tier 8 interstellar drive. Add special protection for the Saturn Ring and Solar Surface, suits, research, the star map and quests. Check texture provenance and test flight and return in a client. |
| [Research](core-port.md#research) | Exercise template export through optical data banks. Connect storage, thermal, biology, interstellar and optical samplers to their hosts. Complete dependent unlocks and carrier production. |
| [Machine framework](core-port-machines.md) | Extend threaded scheduling and grouped inputs to other controllers. Implement optional structure modules, heat and overclocking rules, nanite modules, missing hatches and recovery of interrupted inputs. |
| [Recipe and content coverage](core-port-recipes.md) | Compare GregTech loaders, port deliberate changes, fill conditions, modifiers and high-tier component chains, and resolve missing tags and recipe conflicts. Cover special items, blocks, batteries, armour and covers with custom behavior. |
| [AE2 and automation](core-ae.md) | Complete multiblock ME storage, pattern and catalyst handling, machine integration and remaining add-on recipes. Check disconnects, restarts and item accounting. |
| [Wireless systems](core-port.md#wireless-energy) | Add cross-dimensional relays, losses, throughput scaling, priorities, the grid map and wireless computation and optical data links. |
| [Magic and pack integrations](mod-integration.md) | Reconcile Botania progression, mana and Ars Source transfers with GT and AE2. Finish cross-mod recipes, replacement behavior and optional integration checks. |
| Player experience | Write original quests and rewards, connect progression to JEI and Jade, show ions and running jobs, and finish localization, models and effects. Port shared library features under their original licenses as needed. |
| Release checks | Exercise fresh-world progression through endgame, multiplayer teams, save upgrades, reconnects and client performance. Review pack pins, asset permissions and distribution notices. |

## Development references

Prioritize shared framework gaps in [blockers](BLOCKERS.md). Extend the converters when one change unlocks a group of machines or recipes. Defer isolated exceptions. Update this page when the recommended starting point changes.

Use the [architecture map](ARCHITECTURE.md) to locate code, the [porting lookup](PORTING.md) for API examples and [development commands](DEVELOPMENT.md) for verification.
