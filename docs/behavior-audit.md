# Behavior audit

Both full profiles passed 166 GameTests. The following checks distinguish generated inventory coverage, live operations and progression analysis.

## Machines

The [machine inventory](core-port-machines.md) lists 28 skipped definitions and 468 skipped builder calls. The [decision table](machine-coverage.md#machine-decisions) accounts for ten replacement definitions, one removed integration, one private dummy, fifteen optional definitions and the hand-ported Village Trading Station. `test_machine_coverage.py` checks each definition and distinct builder method against that table. Repeated calls still need operational evidence from the relevant controller tests.

The twelve other statements in the inventory have these dispositions.

| Upstream statement group | Count | Port evidence |
| --- | ---: | --- |
| Photovoltaic factory methods and missing returns | 4 | [Photovoltaics](../core/src/main/java/dev/gtoceum/core/api/space/Photovoltaics.java) registers the ground and orbital variants. `gto_space_progression` exercises space equipment. |
| HPCA part helper | 1 | [OrbitalComputing](../core/src/main/java/dev/gtoceum/core/api/space/OrbitalComputing.java) registers NICH, GWCA and Stellar pairs. `gto_dyson` checks GWCA capacity and active cooling. |
| Dummy definition and fallback item | 2 | The upstream dummy only points at the Void Miner for its display item. No separate controller is needed. |
| Client bootstrap, chemical plant display and GTM imports | 3 | Presentation and registration helpers. The dedicated world test forms the chemical plant. Exact UI parity remains optional. |
| Test report output | 1 | Upstream `GTOMachines.init` restricts this registration to development and data generation. |
| SuperStorageRegistration | 1 | Private GTOLib implementation. The pack uses the ME vault, storage arrays and native cells. `gto_me_vault` and the restart fixture check retained charge and contents. Exact private behavior is unknown. |

## Items and blocks

| [Interaction group](item-coverage.md) | Runtime evidence |
| --- | --- |
| Harvest, covers and thermal signals | `gto_utility_covers`, `gto_heat_network`. Blocked intake, steam filtering, heat conditions and canceled harvests. |
| Insulation, equipment and carried storage | `gto_items`, `gto_equipment_storage`, `gto_portable_cells`. The two-client check exercises reconnect and death. |
| Research media and surveys | `gto_research_export`, `gto_space_progression`, `gto_harmony_bulk`. The Eye retains the dimension record across eight paid batches. |
| Material use and controller interaction | `gto_electrochemistry`, `gto_utility_machines`, `gto_production_recovery`. These cover representative operations, wear and recovery. |
| Biological components | `gto_bio_oscillation`. [Implanted organ equipment](organ-system.md) remains outside the normal preset. |

## Research

[Source comparison and discovery checks](research-audit.md) cover all 153 nodes. Runtime tests include `gto_research_queue`, `gto_research_branches`, `gto_research_export` and `gto_research_yield`. They exercise power, prerequisites, access revocation, media and reward accounting. The graph checks reachability. A player playthrough is still needed to measure pacing.

Run `python -m unittest discover -s scripts/dev`, then the full [pack checks](DEVELOPMENT.md) and research scripts for both profiles.
