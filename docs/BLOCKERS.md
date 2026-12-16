# Framework priorities

Use `.\dev.ps1 status --json` for current omission groups. One source entry may expose another dependency after its first error is fixed. Counts measure the current reports and cannot predict how many entries a fix will unlock.

## Framework checks

Run `.\dev.ps1 verify-core <test>` for one GameTest. Run `.\dev.ps1 verify-pack` for the staged integrations and reload checks. See [development commands](DEVELOPMENT.md) for profile selection.

| Priority | Area | Checks |
| --- | --- | --- |
| P0 | Research | `gto_research_branches`, `gto_research_queue` and `gto_research_export` exercise prerequisites, carriers, powered banks and access revocation. `gto_max_production` crafts a MAX motor. Storage, thermal and optical hosts have standalone tests. Dedicated worlds run biology and optical cycles in orbit. |
| P0 | AE2 | `gto_me_vault` exercises mixed storage and reformation. `ae_patterns` covers material families, exclusions and catalysts. `ae_addons` exercises interrupted returns, detector refunds and dedicated cells. `ae_restock` runs wireless orders on real CPUs. The [two-client test](DEVELOPMENT.md) repeats the workload across a disconnect and checks the optical load and both tag filters. |
| P0 | Machine jobs | `gto_threaded_wiremill`, `gto_programmable_inputs`, `gto_module_locks` and `gto_optional_structure` exercise input isolation, concurrent work, repairs and extension matching. |
| P0 | Wireless | `gto_wireless_energy` exercises ME array limits, splits and reconnections. `gto_me_power` checks cold starts, direct EU and priority. Queue and export tests exercise team and channel changes on live optical endpoints. |
| P1 | Utility machines | `gto_utility_machines` checks timers, a single-viewer crafting grid, monitor sampling, team links and charged travel. `gto_equipment_storage` fills and drains per-type drawer storage, removes its modules and splits the ME network under a charging cover. |
| P1 | Production and upgrades | `gto_production_recovery` checks the Recycler, both booster grades, recovery products, a placed autoclave and the upgrade XP cap. The pack checks 80 gem merges against the installed gem registry. `gto_bio_oscillation` checks the first cluster and Magmatter block recipes. |
| P1 | Advanced machines | `gto_processing_array` runs macerators and steam turbines. `gto_drawing_tower` checks intermediate stages and spool selection. `gto_plasma_forge` checks coil substitution and five battery tiers. `gto_swarm_tiers` forms both assembly lines, the PCB Factory and Nano Forge. `gto_nanite_module` runs a mounted polymer module. `gto_block_conversion` checks blocked inventory and partial stacks. |
| P1 | Electrochemistry | `gto_electrochemistry`, `gto_electrochemical_workstation` and `gto_flow_fuel_cell` cover ion metadata, independent modes, membrane wear and charge cycles. |
| P1 | Recipe rules | `gto_research_yield` checks team-specific circuit yield and controller restrictions. `gto_thermal_research`, `gto_optical_samples` and `gto_vacuum_and_gravity` check environmental conditions. |
| P1 | Research and computation | `gto_automated_scanning` and `gto_supercomputing` cover sample credit, array formation and spent conductor storage. The 36-array grid runs for 400 ticks alongside two independent ME grids with a common owner. The [extended run](DEVELOPMENT.md) passed 12,000 ticks with 600 link interruptions and coolant backpressure. A simulated cross-dimensional ME link disconnects and reconnects every 20 ticks. The [physical bridge test](ae-addons.md#linked-networks) covers a paid trip, access loss, relinking and restart. A fresh-world resource gathering playthrough remains open. |
| P1 | Extraction and processing | `gto_plant_extensions` and `gto_reactors` cover optional structures and blocked coolant outputs. `gto_infinite_drilling` and `gto_void_extraction` check cold startup, bedrock deposits and dimension records. |
| P1 | Energy and automation | `gto_heat_exchange` checks steam grades, accelerator formation and a peak Artificial Star pulse against a disconnected port, a full tower and a partial refill. `gto_drones` checks owner isolation, deployment and recall. `gto_craft_hatch` reconnects storage after a paid request. |
| P1 | Space | `verify-space` reopens the same world in a second process. `verify-flight` checks an oxygen distributor, a roof breach and the Earth–Moon round trip. |

## P1 integration coverage

- The staged audit requires each tracked GT recipe type to have a registered host. The Fishing Ground runs four breeding recipes without a circuit. Circuits 1–4 select general, fish, junk and treasure loot. The chamber feeds sixteen-slot irradiation hatches from an import bus. A screwdriver switches its sensor between minimum and average readings. `gto_fishing_ground` checks all four loot tables and a breeding batch. `gto_irradiation` checks eight target recipes, concurrent progress, stack replacement, save restoration and output counts.

- The electric Stellar Forge uses the upstream structure and all three containment tiers. The machine halves duration on the Solar Surface and again after a completed batch. `gto_stellar_forge` tests tier rejection, a paid first input and the second batch discount. It forces the finish callback and disables overclocking for the timing comparison. The optional mana outputs and upstream failure effects remain unported.

- [Processing encapsulation](core-port.md#heat-transport-and-processing-encapsulation) uses tool data sticks, ordered terminals and execution modules. `gto_encapsulation` checks module formation, net inputs, repeated catalysts and AE2 encoding. The dedicated server forms a chemical plant, full center and module. It records a running recipe and makes 144 mB of silica sol, including a check that an unpowered center refuses binding. The public source omits GTOLib controller logic.
- `gto_heat_network` checks heaters, valves, cooling and blocked steam output. `gto_digital_batch` checks filters and energy accounting. The generator test injects the peak recipe output into a real hatch. The dedicated check forms the entire Artificial Star, supplies an infinity rod, holds its tower full for 400 recipe ticks and checks that transfer resumes without losing the buffered EU.
- `ae_interfaces` checks four upgraded interface blocks, their cable parts and exact item and fluid recovery. The factory restart test delivers a paid AE2 craft once after reconnecting storage. The client opens page four’s stock editor at three billion, submits five billion and verifies that the request changes only the configuration. See [storage and add-on replacements](core-ae.md).
- The dedicated worlds check the elevator assembly line, orbital shield and occupied shelter. The server makes a LuV motor after scanning the IV field generator and installing a template. The client launches a satellite, scans the chip, displays the captured warning and uses both ends of the elevator before the rocket flight. The fixture supplies equipment and advances recipe ticks directly.

## P2 survival progression checks

- The baseline graph checks six ULV components and the precision steam mechanism. The staged pack also checks the blank data chip, satellite, controller, first drive and Barnarda C log conversion. See [first Moon flight](core-port.md#first-moon-flight).
- The staged test crafts suit pieces, the first oxygen module, launch pad, fluid cell, engineering station and rocket parts from representative inputs. It checks the assembled rocket against the station recipe. This leaves gathering, power, research and oxygen endurance for a fresh-world playthrough.
- The diagnostic pass grants resources with no known producer and checks the resulting assembly routes. The remaining exception is the gravity bending device's Laureril rods. A new cycle or a different unresolved input fails the staged check. Magic remains last.

## Remaining integration work

- The [high-tier supply audit](core-port.md#high-tier-supply-routes) reaches the hatch and scanner platform without grants. With just the Gaia soul supplied, only the gravity bending device remains blocked among assemblies. The Eye test uses a formed controller and a test power provider. Check real bulk gas storage, full simulation output capacity and multi-tick charging from survival towers. Dedicated world checks now require a natural Tartarite block on the Solar Surface.
- The [processing tank checks](core-port.md#processing-tanks-and-pigment-mixing) cover formation, coil temperature, live fluid ratios and startup stage selection. Exercise the tank extension and extraction restarts under load. Colored fluid pool rendering remains open.
- The two-process dedicated server check verifies a mixed ME vault, an ME storage array and a paid processing job interrupted by structural damage. The 36-array test covers Pluto-scale demand. A dedicated test unloads and reloads an ME storage array and checks 30,000 sphere wear cycles with automatic repair inputs. `verify-logins` connects two clients and checks separate grid balances through a disconnect. Extended multiplayer soak testing remains release work.
- Review the [machine](core-port-machines.md) and [recipe](core-port-recipes.md) inventories for unported controllers, hatches and content. The tests above cover representative implementations of the shared rules. They do not cover every upstream machine or every ingredient chain.

GTOLib is private. Use observable GTOCore call sites and the pinned public APIs as references. Keep optional mod gaps separate from missing framework behavior. See [mod integration](mod-integration.md) before introducing dependencies. Schedule magic integration last.
