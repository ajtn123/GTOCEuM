# Framework priorities

Use `.\dev.ps1 status --json` for current omission groups. One source entry may expose another dependency after its first error is fixed. Counts measure the current reports and cannot predict how many entries a fix will unlock.

## Framework checks

Run `.\dev.ps1 verify-core <test>` for one GameTest. Run `.\dev.ps1 verify-pack` for the staged integrations and reload checks. See [development commands](DEVELOPMENT.md) for profile selection.

| Priority | Area | Checks |
| --- | --- | --- |
| P0 | Research | `gto_research_branches`, `gto_research_queue` and `gto_research_export` exercise prerequisites, carriers, powered banks and access revocation. `gto_max_production` crafts a MAX motor. Storage, thermal and optical hosts have standalone tests. Dedicated worlds run biology and optical cycles in orbit. |
| P0 | AE2 | `gto_me_vault` exercises mixed storage and reformation. `ae_patterns` covers material families, exclusions and catalysts. `ae_addons` exercises interrupted returns. |
| P0 | Machine jobs | `gto_threaded_wiremill`, `gto_programmable_inputs`, `gto_module_locks` and `gto_optional_structure` exercise input isolation, concurrent work, repairs and extension matching. |
| P0 | Wireless | `gto_wireless_energy` exercises tower limits, losses, priorities and relay routing. Queue and export tests exercise team and channel changes on live optical endpoints. |
| P1 | Advanced machines | `gto_processing_array` runs macerators and steam turbines. `gto_drawing_tower` checks intermediate stages and spool selection. `gto_plasma_forge` checks coil substitution and five battery tiers. `gto_swarm_tiers` forms both assembly lines, the PCB Factory and Nano Forge. `gto_nanite_module` runs a mounted polymer module. `gto_block_conversion` checks blocked inventory and partial stacks. |
| P1 | Electrochemistry | `gto_electrochemistry`, `gto_electrochemical_workstation` and `gto_flow_fuel_cell` cover ion metadata, independent modes, membrane wear and charge cycles. |
| P1 | Recipe rules | `gto_research_yield` checks team-specific circuit yield and controller restrictions. `gto_thermal_research`, `gto_optical_samples` and `gto_vacuum_and_gravity` check environmental conditions. |

## Remaining integration work

- Trace the survival supply of high-tier ingredients and add missing scan targets. In the staged pack, start with the exotic mainframe, spacetime, infinity and the hyperdimensional drone. Run `.\dev.ps1 verify-pack --reuse` and search `local/dev/verify-pack.log` for `Supply audit`, `Assembly still blocked` and `Most frequent remaining assembly inputs`. Each alternative in an unsatisfied tag is counted once per assembly. The MAX and orbital fixtures supply ingredients and advance machine ticks directly.
- The two-process dedicated server check verifies a mixed ME vault, a wireless tower and a paid processing job interrupted by structural damage. Extend it to busy multiplayer grids and concurrent jobs. The 36-array test covers Pluto-scale demand. Test long-term sphere maintenance across chunk unloads.
- Review the [machine](core-port-machines.md) and [recipe](core-port-recipes.md) inventories for unported controllers, hatches and content. The tests above cover representative implementations of the shared rules. They do not cover every upstream machine or every ingredient chain.

GTOLib is private. Use observable GTOCore call sites and the pinned public APIs as references. Keep optional mod gaps separate from missing framework behavior. See [mod integration](mod-integration.md) before introducing dependencies. Schedule magic integration last.
