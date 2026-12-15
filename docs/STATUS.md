# Port status

Run `.\dev.ps1 status` for counts and `.\dev.ps1 port-diff HEAD` for local changes. The counts come from generated inventories and test definitions. Only a server run measures loaded recipe IDs.

## Current checkpoint

The [electroplating bath and giant workstation](core-port.md#electrochemistry) support parallel reactions and membrane wear. Run `.\dev.ps1 verify-core gto_electrochemistry` for separate inputs and `.\dev.ps1 verify-core gto_electrochemical_workstation` for shared inputs and mode switching.

The [flow fuel cell](core-port.md#flow-fuel-cell) charges and discharges six electrolytes. Run `.\dev.ps1 verify-core gto_flow_fuel_cell` for the iron-chromium cycle and `.\dev.ps1 verify-core gto_chemical_energy_devourer` for its crafting dependency, air intake, lubricant and boosted generation.

The normal preset includes 153 research nodes for machines, components, energy, AE2, nanites, space and base technologies. Use `/gto_research tree` for the team view and `/gto_grid map` for loaded towers and links. Data centers apply bonuses for slot capacity and distinct stored recipes. Teams can [record regular and suprachronal assembly templates](core-port.md#recording-assembly-line-templates) in an IV Recipe Exporter or a formed data center. Powered optical banks share templates across teams. Scanner backups require a matching blank carrier.

All 91 GameTests passed in standalone core and both staged profiles. Core emitted 6,265 recipe IDs. Stellaris 2.0.11 retained 6,364 IDs across reload and 2.1.0-alpha-1 retained 6,366. No rejected lookup entries, missing registry references or core recipe slot overflows appeared. Both packs retain three known diagnostics. See [framework checks](BLOCKERS.md).

## Remaining work across the project

The 36-array grid sustains Pluto-scale computation for 400 ticks with 27 switches, on-site coolant processing and two wireless teams reconnecting across dimensions. The dedicated server reopens the same world in a second process and checks wireless tower ownership and charge, mixed vault contents and Dyson launch count and damage. It restores a paid AE2 craft with storage disconnected, checks delivery after reconnection and repairs a processing array interrupted after seven ticks and checks that four paid macerations return exactly 32 seeds.

The supply audit checks machine, shaped, shapeless and single-input recipes. It includes GregTech producers of core materials, random algae farm outputs and installed planetary veins and deposits. It assumes non-core inputs are available and ignores machine access, energy, research gates, quantity and most custom drops. In the stable pack it found 310 farm and planetary resources and 232 assembly recipes without a demonstrated supply path. Granting every input without a known producer in a separate diagnostic pass left 84 unresolved, down from 136. These counts flag candidates for investigation. They do not prove a recipe is impossible.

Use `/gto_starmap` or the Star map button during flight to see installed destinations, team surveys, research milestones, drive and suit requirements and full-sphere computation demand. Stellaris handles destination selection.

| Area | Remaining work |
| --- | --- |
| [Space and world generation](forks/stellaris.md) | Expand seed coverage and run long multiplayer extraction soaks. The dedicated test produces a researched LuV motor on the elevator. |
| Space travel and survival | The client verifies satellite production, discovery, elevator controls and the rocket round trip with supplied equipment. Verify that survival players can craft that equipment and add quest guidance. |
| [Research](core-port.md#research) | Trace high-tier ingredient supply and add scan targets as the corresponding equipment becomes available. |
| [Machine framework](core-port-machines.md) | Review remaining controller and hatch definitions against existing replacements. The full encapsulator and Artificial Star now run on a dedicated server. |
| [Recipe and content coverage](core-port-recipes.md) | Compare GregTech loaders, port deliberate changes, fill conditions, modifiers and high-tier component chains, and resolve missing tags and recipe conflicts. Cover special items, blocks, batteries, armour and covers with custom behavior. |
| [AE2 and automation](core-ae.md) | Review optional add-on recipes and cable parts. The tiered block interfaces accept long stock quantities. |
| [Wireless systems](core-port.md#wireless-energy) | Combine the separate player login, chunk unload and optical load checks in longer release tests. |
| [Pack integrations](mod-integration.md) | Finish cross-mod recipes, replacement behavior and optional integration checks. |
| Player experience | Write original quests and rewards, connect progression to JEI and Jade, show running jobs, and finish localization, models and effects. Port shared library features under their original licenses as needed. |
| Release checks | Exercise fresh-world progression through endgame, multiplayer teams, save upgrades, reconnects and client performance. Review pack pins, asset permissions and distribution notices. |
| Magic (last) | Reconcile Botania progression, mana and Ars Source transfers with GT and AE2. |

## Development references

Prioritize shared framework gaps in [blockers](BLOCKERS.md). Extend the converters when one change unlocks a group of machines or recipes. Defer isolated exceptions. Update this page when the recommended starting point changes.

Use the [architecture map](ARCHITECTURE.md) to locate code, the [porting lookup](PORTING.md) for API examples and [development commands](DEVELOPMENT.md) for verification.
