# Port status

Run `.\dev.ps1 status` for counts and `.\dev.ps1 port-diff HEAD` for local changes. The counts come from generated inventories and test definitions. Only a server run measures loaded recipe IDs.

## Current checkpoint

The [survival route](survival-progression.md) separates fresh-world checks from the 19 production bills and the deferred magic scenario. The normal-preset gameplay reviews cover [portable cells](portable-cells.md), [machine omissions](machine-coverage.md), [special items and blocks](item-coverage.md), [GregTech recipe parity](recipe-parity.md) and [team research](research-audit.md). The GreyTech chapter links five personal grants and one team research unlock. The rest of the quest book remains future work.

Both pack profiles passed the [fresh-world crafting check](survival-progression.md) on seeds 271828 and 314159.

The pack now pins [Botania Revived 3.0.3](forks/botania.md) alongside Masterful Botany 1.0.3 and Extra Botany Revived 1.0.4. Standalone core and both staged pack profiles passed 121 GameTests at this baseline, including the staged check for changed flower recipes and add-on recipe registration. The [magic baseline](magic-progression.md) tracks the nine scenario inputs and all 189 additional jobs. `./dev.ps1 build` now publishes the core’s fork dependencies to [workspace Maven](DEVELOPMENT.md#build-the-workspace).

The [mana foundation](magic-progression.md#mana-and-source-infrastructure) includes craftable starter Mana and Source Hatches, 64-bit `MANAt`, 1:1 mana/EU conversions and an LV Mana-to-Source Converter. Parallel recipes respect mana input and output capacity; voltage overclocking cannot reduce the mana cost. Stage 2 adds the [Mana Infuser and Large Perfusion Device](magic-progression.md#laureril-and-well-of-wisdom). The survival audit reaches Terrasteel, Well of Wisdom water and Laureril ingots and rods without grants. Laureril is GT-only. The compact controllers and the temporary pre-Alfheim Herbs recipe are deliberate bootstrap changes. Only the staged GameTest runs the loaded Laureril recipe and verifies the formed multiblock's exact 10,000-mana debit; standalone verifies formation and exercises the duration guards with synthetic recipes. Standalone core and both staged profiles passed 125 GameTests each; across pack reloads the stable and Stellaris-dev profiles held at 10,405 and 10,408 recipe IDs respectively.

[Stage 3](magic-progression.md#ae2-mana-storage-and-processing) adds a distinct ME mana key, dedicated cells, bus access to native pools and GT Mana Hatches, Botania access to ME Interface slots, and manual encoding of mana inputs for processing patterns. The staged `ae_mana` test checks a two-bus alias, both transfer directions, interface stock and a real AE2 CPU dispatch. Standalone core and both staged profiles passed 126 GameTests each, including the existing `ae_*` tests. The stable and Stellaris-dev packs held at 10,410 and 10,413 recipe IDs across reload. Both no-grant survival audits reach ME mana storage and the existing UEV Acceleration Card (V); the card does not consume mana. The follow-up `verify-logins` mana fixture uses a Mana Tablet in both real clients to set an Export Bus filter, configure ME Interface stock and encode a 29-mana processing pattern. It also checks a JEI key-and-amount round trip. A fresh survival playthrough remains open.

[Stage 4, first slice](magic-progression.md#elven-trade-and-the-first-gaia-spirits) adds native trade, Guardian, Alfsteel and Extra Botany routes to the no-grant audit, and ports a compact Industrial Altar for Gilded Potato, Photonium and Shadowium batches. The staged altar test processes a full batch of eight Photonium for 25,200 mana; the standalone test verifies its structure. Core and both staged packs passed 127 GameTests each; recipe IDs stayed at 10,414 (stable) and 10,417 (Stellaris-dev) across reload. Both no-grant audits reach 206 assembly jobs, 152 research nodes and 116 scan targets, including the MV absorber and HV mana/Source equipment. Of the original nine inputs, Source Energy Catalyst Crystal and the Stage 5 Unstable Gaia Soul remain unreachable without grants. No portal travel, Guardian automation or greenhouse/garden overclocking is added by this slice.

The next Stage 4 slice ports the [Ancient World leyline and Source Energy Catalyst Crystal](magic-progression.md#source-energy-catalyst-crystal), including ore byproducts, archwood distillation, liquid mana and the Mana Crystal. Both no-grant audits can make the catalyst with a ZPM factory; Unstable Gaia Soul is the lone remaining scenario input. This does not remove the separate blockers for the remaining magic jobs. Standalone and both pack profiles passed 129 GameTests; pack reload held 10,442 stable IDs and 10,445 Stellaris-dev IDs. The dedicated `verify-space` run found all four leyline ores in fresh terrain before the later factory fixture hit the server watchdog; the broader dedicated check did not pass.

The [Alchemy Cauldron slice](magic-progression.md#alchemy-and-phantomic-electrolyte-buffer) adds native flower trade, both flower solvents, Animium and Phantomic Electrolyte Buffer. A formed Cauldron pauses when its heat bath is removed and spends 19,200 mana for a full 1,200 K buffer batch. Both no-grant audits reach the buffer and both states of the existing superconducting-ion flow electrolyte. Both profiles now report 103 diagnostic magic gaps (down from 186 in stable); Runerock Nanites still need a Mana Glass Lens. Standalone and both staged suites passed 130 GameTests each. The staged packs held 10,447 stable and 10,450 Stellaris-dev recipe IDs across reload. Gaia Solvent, Gaia automation and portal travel remain open.

GregTech Lathes now make [Mana Glass, Elf Glass and Bifrost lenses](magic-progression.md#glass-lenses) from plates, as GTOCore does. Both no-grant audits reach the Diamond Crystal Circuit.

The [leyline catalyst slice](magic-progression.md#leyline-catalysts-and-runerock-nanites) adds the Star Vein, Soul Thought and Remnant Erosion catalysts. Both no-grant audits now reach Runerock Nanites. GregTech Mixers gain a third fluid tank for the Star Vein Catalyst. The catalyst recycling waits for the leyline refining line. Standalone and both staged suites passed 130 GameTests each; the staged packs held 10,465 stable and 10,468 Stellaris-dev recipe IDs across reload.

The audit now models the [Extra Botany Ego fight, Hero Medal and Ender Air](magic-progression.md#ego-orichalcos-and-aerialite), so both profiles reach native Orichalcos and Aerialite and their GregTech plates. Both report 51 diagnostic magic gaps, almost all of them Gaiasteel.

Five personal advancements award [GreyTech™ standard issue crafting equipment](portable-cells.md). Powered item cells now scale from 54 types at 1K to 1,024 at 4M. The GT terminal draws from inventory, carried cells and permitted ME storage in order. Powered item cells accept pickup, magnet, restock and deposit cards.

[Player transportation](transportation.md) covers roads, armor upgrades, teleportation, dimension access and flight progression.

See [upstream sync](UPSTREAM.md) for source revisions and conflicts. The [gameplay integration audit](upstream-integrations.md) tracks ported features, replacements and remaining work by mod.

The [electroplating bath and giant workstation](core-port.md#electrochemistry) support parallel reactions and membrane wear. Run `.\dev.ps1 verify-core gto_electrochemistry` for separate inputs and `.\dev.ps1 verify-core gto_electrochemical_workstation` for shared inputs and mode switching.

The [flow fuel cell](core-port.md#flow-fuel-cell) charges and discharges six electrolytes. Run `.\dev.ps1 verify-core gto_flow_fuel_cell` for the iron-chromium cycle and `.\dev.ps1 verify-core gto_chemical_energy_devourer` for its crafting dependency, air intake, lubricant and boosted generation.

[Pack integrations](upstream-integrations.md) cover JEI research and nanite categories, Jade machine and grid readings, gem filters and mining affixes, temporary Xaero waypoints, claim access, death recovery and [FTB quest tasks](quest-integration.md). [Rendering checks](rendering.md) use real clients with and without Iris. The dedicated server passed both a normal restart and recovery from a scheduled FTB Backups archive. Both Stellaris profiles opened a live ME array map and completed the scripted Earth–Moon–Earth flight.

The [normal preset audit](research-audit.md) covers 153 research nodes for machines, components, energy, AE2, nanites, space and base technologies. Use `/gto_research tree` for the team view and `/gto_grid map` while looking at an ME machine for connected arrays and EU throughput. Data centers apply bonuses for slot capacity and distinct stored recipes. Teams can [record regular and suprachronal assembly templates](core-port.md#recording-assembly-line-templates) in an IV Recipe Exporter or a formed data center. Powered optical banks share templates across teams. Scanner backups require a matching blank carrier.

Standalone core, the stable staged pack and the Stellaris 2.1 development profile each passed 120 GameTests. Core emitted 10,112 recipe IDs. The stable pack retained 10,367 across reload and the development profile retained 10,370. No rejected lookup entries, missing registry references or core recipe slot overflows appeared. The stable pack also derived 1,901 disassembly recipes after loading. These are counted separately from core recipe emissions. AE2 Toggleable View Cell still logs an error for its [empty mixin refmap](mod-integration.md#open-integration-checks). See [framework checks](BLOCKERS.md).

[ME-managed power](core-port.md#wireless-energy) replaces team-wide wireless EU. Existing controllers retain their charge. Reconnect old hatches and storage controllers with ME cable and replace interdimensional repeater links with AE2 Quantum Network Bridges.

## Remaining work across the project

The [utility machines](machine-coverage.md#utilities) include the monitor, timer, persistent crafting grid, the ME teleportation endpoint, drawer storage and charger. Use an ME connection to charge items in other GT machines. Disconnecting it stops the transfer, even when both grids belong to the same player.

[Production and upgrades](machine-coverage.md#production-and-upgrades) covers the Recycler, Hyper Reactors, muffler byproducts, Rarity Forge, amplifiers and permanent upgrades. The [Bio-Oscillation Generator](machine-coverage.md#mob-processing-and-bio-oscillation) now has a source for its tier 0 heart component. The normal preset restores the original discovery target.

The [early industry batch](machine-coverage.md#early-industry-and-bulk-processing) adds 12 machines, including four wind turbines. [Forestry, generators and support parts](machine-coverage.md#forestry-generators-and-support-parts) add nine more. The [advanced controllers and travel](machine-coverage.md#advanced-controllers-and-travel) batch adds eight, including two transporters. The [optics batch](machine-coverage.md#optical-paths) adds six crystal exciter tiers and three routing machines. [Machine coverage](machine-coverage.md) classifies each omitted definition and groups omitted builder calls by method. Check gameplay separately from the generated inventory.

The 36-array grid sustains Pluto-scale computation for 400 ticks with 27 switches, on-site coolant processing and two separate ME energy networks owned by one player. The dedicated server reopens the same world in a second process and checks ME array reconnection and charge, mixed vault contents and Dyson launch count and damage. It restores a paid AE2 craft with storage disconnected, checks delivery after reconnection and repairs a processing array interrupted after seven ticks and checks that four paid macerations return exactly 32 seeds.

The [P2 survival checks](BLOCKERS.md#p2-survival-progression-checks) cover ULV components, glass, fibers, catalysts, ceramics, superconductor bases, tiered machine crafting and the first Moon launch equipment. The stable audit checks over 33,300 recipes. It found 7,191 without a demonstrated ingredient route, including 147 assemblies. The [535 classified missing inputs](supply-sources.md) include 518 ore variants.

The [survival audit](survival-progression.md#from-steam-to-the-endgame) checks 19 builds using the staged pack's own recipes, world sources, machines, travel requirements, power, scans and research gates. With no grants it reaches the first elevator, 163 of 359 assemblies, 141 nodes, 111 scan targets and every installed destination. The diagnostic magic scenario reaches all 359 assemblies and 153 technologies and scan targets. Six of its original nine inputs are still missing without grants, and both profiles classify 320 other core jobs with no demonstrated route after the scenario. No uninterrupted end-to-end playthrough has been performed.

Use `/gto_starmap` or the Star map button during flight to see installed destinations, team surveys, research milestones, drive and suit requirements and full-sphere computation demand. Stellaris handles destination selection.

| Area | Remaining work |
| --- | --- |
| [Space and world generation](forks/stellaris.md) | Expand seed coverage and run long multiplayer extraction soaks. The dedicated test produces a researched LuV motor on the elevator. |
| Space travel and survival | The staged test crafts [first-flight equipment](core-port.md#first-moon-flight) from sample ingredients. The client verifies discovery, elevator controls and the rocket round trip with supplied equipment. Check resource gathering and tier 1 oxygen endurance in a fresh world and add quest guidance. |
| [Research](research-audit.md) | The normal preset has 153 audited nodes. Extend the GreyTech chapter with guidance for the later unlocks. |
| [Machine framework](core-port-machines.md) | The [machine review](machine-coverage.md) covers every skipped definition and builder method. Revisit optional trading, arcade games and client displays with the quest and UI work. |
| [Recipe and content coverage](core-port-recipes.md) | See [recipe parity](recipe-parity.md) and [item behavior](item-coverage.md). Remaining optional content includes the deferred magic routes and unverified salvage sources. |
| [AE2 and automation](core-ae.md) | The [automation checks](ae-addons.md#terminals-and-cable-parts) cover a generated-world first cell, live client restocking through disconnect, pattern reload, tiered cards, infinity cells and quest submissions. The no-grant audit reaches the UEV circuit for the Tier V card. Larger public-server loads remain unmeasured. |
| [ME power and wireless systems](core-port.md#wireless-energy) | Combine the separate player login, chunk unload and optical load checks in longer release tests. |
| [Mod configuration](CONFIGURATION.md) | AE2, GregTech, ExtendedAE, ME Requester and food milestones have pack defaults. Review server permissions and claims, survival, performance, client defaults and OpenLoader content next. |
| [Pack integrations](mod-integration.md) | Check the remaining optional recipe paths and releases against the [integration audit](upstream-integrations.md). After the base pack is complete, [test optional player add-ons](mod-compatibility.md). |
| Player experience | Write the remaining original quest chapters and rewards. Refine shared machine art, specialized multiblock animations and untranslated strings. Port shared library features under their original licenses as needed. |
| Release checks | Exercise fresh-world progression through endgame, multiplayer teams, save upgrades, reconnects and client performance. Review pack pins, asset permissions and distribution notices. |
| [Magic](magic-progression.md) | ME mana storage is in place. Continue with the remaining Ars and Gaia recipes, the Alfheim portal and Magic I/II quests. |

## Development references

Prioritize shared framework gaps in [blockers](BLOCKERS.md). Extend the converters when one change unlocks a group of machines or recipes. Defer isolated exceptions. Update this page when the recommended starting point changes.

Use the [architecture map](ARCHITECTURE.md) to locate code, the [porting lookup](PORTING.md) for API examples and [development commands](DEVELOPMENT.md) for verification.
