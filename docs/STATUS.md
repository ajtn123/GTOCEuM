# Port status

Run `.\dev.ps1 status` for counts and `.\dev.ps1 port-diff HEAD` for local changes. The counts come from generated inventories and test definitions. Only a server run measures loaded recipe IDs.

## Current checkpoint

Both pack profiles passed the [fresh-world crafting check](survival-progression.md) on seeds 271828 and 314159.

Five personal advancements award [GreyTech™ standard issue cells](portable-cells.md). Powered item cells now scale from 54 types at 1K to 1,024 at 4M. The GT terminal draws from inventory, carried cells and permitted ME storage in order. Powered item cells accept pickup, magnet, restock and deposit cards.

[Player transportation](transportation.md) covers roads, armor upgrades, teleportation, dimension access and flight progression.

See [upstream sync](UPSTREAM.md) for source revisions and conflicts. The [gameplay integration audit](upstream-integrations.md) tracks ported features, replacements and remaining work by mod.

The [electroplating bath and giant workstation](core-port.md#electrochemistry) support parallel reactions and membrane wear. Run `.\dev.ps1 verify-core gto_electrochemistry` for separate inputs and `.\dev.ps1 verify-core gto_electrochemical_workstation` for shared inputs and mode switching.

The [flow fuel cell](core-port.md#flow-fuel-cell) charges and discharges six electrolytes. Run `.\dev.ps1 verify-core gto_flow_fuel_cell` for the iron-chromium cycle and `.\dev.ps1 verify-core gto_chemical_energy_devourer` for its crafting dependency, air intake, lubricant and boosted generation.

The [normal preset audit](research-audit.md) covers 153 research nodes for machines, components, energy, AE2, nanites, space and base technologies. Use `/gto_research tree` for the team view and `/gto_grid map` while looking at an ME machine for connected arrays and EU throughput. Data centers apply bonuses for slot capacity and distinct stored recipes. Teams can [record regular and suprachronal assembly templates](core-port.md#recording-assembly-line-templates) in an IV Recipe Exporter or a formed data center. Powered optical banks share templates across teams. Scanner backups require a matching blank carrier.

Standalone core and both staged packs passed 118 GameTests. Core emitted 7,932 recipe IDs. The stable pack retained 8,149 and the Stellaris development profile retained 8,152 across reload. No rejected lookup entries, missing registry references or core recipe slot overflows appeared. The pack retains one known diagnostic for an unnamed mixin refmap. See [framework checks](BLOCKERS.md).

[ME-managed power](core-port.md#wireless-energy) replaces team-wide wireless EU. Existing controllers retain their charge. Reconnect old hatches and storage controllers with ME cable and replace interdimensional repeater links with AE2 Quantum Network Bridges.

## Remaining work across the project

The [utility machines](machine-coverage.md#utilities) include the monitor, timer, persistent crafting grid, travel anchors, drawer storage and charger. Use an ME connection to charge items in other GT machines. Disconnecting it stops the transfer, even when both grids belong to the same player.

[Production and upgrades](machine-coverage.md#production-and-upgrades) covers the Recycler, Hyper Reactors, muffler byproducts, Rarity Forge, amplifiers and permanent upgrades. The [Bio-Oscillation Generator](machine-coverage.md#mob-processing-and-bio-oscillation) now has a source for its tier 0 heart component. The normal preset restores the original discovery target.

The [early industry batch](machine-coverage.md#early-industry-and-bulk-processing) adds 12 machines, including four wind turbines. [Forestry, generators and support parts](machine-coverage.md#forestry-generators-and-support-parts) add nine more. The [advanced controllers and travel](machine-coverage.md#advanced-controllers-and-travel) batch adds eight, including two transporters. The [optics batch](machine-coverage.md#optical-paths) adds six crystal exciter tiers and three routing machines. [Machine coverage](machine-coverage.md) classifies each omitted definition and groups omitted builder calls by method. Check gameplay separately from the generated inventory.

The 36-array grid sustains Pluto-scale computation for 400 ticks with 27 switches, on-site coolant processing and two separate ME energy networks owned by one player. The dedicated server reopens the same world in a second process and checks ME array reconnection and charge, mixed vault contents and Dyson launch count and damage. It restores a paid AE2 craft with storage disconnected, checks delivery after reconnection and repairs a processing array interrupted after seven ticks and checks that four paid macerations return exactly 32 seeds.

The [P2 survival checks](BLOCKERS.md#p2-survival-progression-checks) cover ULV components, glass, fibers, catalysts, ceramics, superconductor bases, tiered machine crafting and the first Moon launch equipment. The stable audit checks 31,122 recipes. It found 7,069 without a demonstrated ingredient route, including 147 assemblies. The [538 classified missing inputs](supply-sources.md) include 518 ore variants.

The [machine and research audit](supply-sources.md#machine-and-research-constraints) blocks 245 of 355 assembly recipes. Its three-input magic diagnostic reaches every assembly. It still assumes external resources, available research points and adequate infrastructure. A fresh-world endgame run remains open.

The staged baseline reaches the super blast smelter, infinite cell component, both UHV super wireless units, greenhouse, incubator, speeding pipe and warped ender pearl. It also reaches the four new processing controllers, Glacio spirit, four reusable samples, bio data access hatch and intelligent scanning management platform. Granting only the unstable Gaia soul in a separate diagnostic opens the Eye of Harmony, MK3 probe, Starmetal ore and raw star matter plasma routes. The gravity bending device still needs Laureril rods. The audit assumes non-core ingredients are available and ignores machine access, energy, research gates, quantities and most custom drops. See [high-tier supply](core-port.md#high-tier-supply-routes).

Use `/gto_starmap` or the Star map button during flight to see installed destinations, team surveys, research milestones, drive and suit requirements and full-sphere computation demand. Stellaris handles destination selection.

| Area | Remaining work |
| --- | --- |
| [Space and world generation](forks/stellaris.md) | Expand seed coverage and run long multiplayer extraction soaks. The dedicated test produces a researched LuV motor on the elevator. |
| Space travel and survival | The staged test crafts [first-flight equipment](core-port.md#first-moon-flight) from sample ingredients. The client verifies discovery, elevator controls and the rocket round trip with supplied equipment. Check resource gathering and tier 1 oxygen endurance in a fresh world and add quest guidance. |
| [Research](core-port.md#research) | Trace high-tier ingredient supply and add scan targets as the corresponding equipment becomes available. |
| [Machine framework](core-port-machines.md) | The [machine review](machine-coverage.md) covers every skipped definition and builder method. Revisit optional trading, arcade games and client displays with the quest and UI work. |
| [Recipe and content coverage](core-port-recipes.md) | Compare GregTech loaders, port deliberate changes, fill conditions, modifiers and high-tier component chains, and resolve missing tags and recipe conflicts. Cover special items, blocks, batteries, armour and covers with custom behavior. |
| [AE2 and automation](core-ae.md) | Review optional add-on recipes and cable parts. The tiered block interfaces accept long stock quantities. |
| [ME power and wireless systems](core-port.md#wireless-energy) | Combine the separate player login, chunk unload and optical load checks in longer release tests. |
| [Mod configuration](CONFIGURATION.md) | AE2, GregTech, ExtendedAE, ME Requester and food milestones have pack defaults. Review server permissions and claims, survival, performance, client defaults and OpenLoader content next. |
| [Pack integrations](mod-integration.md) | Finish cross-mod recipes and replacement behavior. After the base pack is complete, [test optional player add-ons](mod-compatibility.md). |
| Player experience | Write original quests and rewards, connect progression to JEI and Jade, show running jobs, and finish localization, models and effects. Port shared library features under their original licenses as needed. |
| Release checks | Exercise fresh-world progression through endgame, multiplayer teams, save upgrades, reconnects and client performance. Review pack pins, asset permissions and distribution notices. |
| Magic (last) | Reconcile Botania progression, mana and Ars Source transfers with GT and AE2. |

## Development references

Prioritize shared framework gaps in [blockers](BLOCKERS.md). Extend the converters when one change unlocks a group of machines or recipes. Defer isolated exceptions. Update this page when the recommended starting point changes.

Use the [architecture map](ARCHITECTURE.md) to locate code, the [porting lookup](PORTING.md) for API examples and [development commands](DEVELOPMENT.md) for verification.
