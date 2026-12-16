# Machine coverage

The [converter report](core-port-machines.md) measures missing Java declarations. This review groups them by gameplay impact. **Required** means the gameplay route still needs verification or implementation. **Replaced** means another path serves the role, with no claim of exact parity. Optional features stay on the backlog.

## Machine decisions

| Status | Upstream definitions | Evidence or next check |
| --- | --- | --- |
| Replaced | `ADVANCED_TESSERACT_GENERATOR`, `TESSERACT_GENERATOR`, `ME_CPU`, `ME_DISK_STORAGE`, `ME_STORAGE` | [Core AE2](core-ae.md) supplies the ordinary interface, Advanced Tesseract, ME Super Computer, disk array and storage access hatch. Check capacity and range separately from identity. |
| Replaced | `ANCIENT_REACTOR_CORE` | [Ancient World](core-ae.md) uses a reactor block and a terrain-aware return portal. |
| Replaced | `ME_ENERGY_SUBSTATION` | The [ME power network](core-port.md#wireless-energy) connects the existing substation controllers through AE2. |
| Replaced | `ME_SIMPLE_PATTERN_BUFFER`, `LEGACY_ME_SIMPLE_PATTERN_BUFFER` | Use the Modern pattern buffer for the base function. Both upstream variants were gated by the simple buffer slot rule. |
| Removed | `CARVING_CENTER` | Upstream OptionalMachine gates carving on Chisel. The [pack removed Chisel](mod-compatibility.md). |
| Obsolete | `DUMMY_MULTIBLOCK` | Private fallback definition in GeneratorMultiblockRegisters, with the Void Miner as its item. |
| Magic | `MAGICA_MODULE` | Defer alongside the magic recipes and their progression decisions. |
| Optional | `WIDE_SLOT_MACHINE`, `SLOT_MACHINE`, `GAME_2048`, `GAME_24`, `JUST_GET_10`, `KLOTSKI`, `MINESWEEPER_CORE`, `NUMBER_PUZZLE`, `SLIDEY`, `SOKOBAN`, `SUDOKU`, `TETRIS`, `VIRTUAL_COIN_MINER` | Minigames and arcade rewards need a separate content decision. |
| Optional | `CREATIVE_HEAT_SOURCE` | Creative-only test equipment. |
| Optional | `CRAFTING_STATION`, `DRAWER_STORAGE`, `PERFORMANCE_MONITOR`, `REDSTONE_TIMER`, `TRADING_STATION`, `TRAVEL_ANCHOR`, `VILLAGE_TRADING_STATION`, `WIRELESS_CHARGER` | Utility and convenience features. Check quest references before excluding any. |
| Required | `LEAP_FORWARD_ONE_BLAST_FURNACE`, `LARGE_STEAM_CIRCUIT_ASSEMBLER`, `LARGE_STEAM_SOLAR_BOILER`, `PRIMITIVE_DISTILLATION_TOWER`, `STEAM_CRACKER`, `WIND_MILL_TURBINE` | Compare primitive and steam throughput with the existing smaller processing machines. |
| Required | `INTEGRATED_ORE_PROCESSOR`, `LARGE_ALGAE_FARM`, `GOD_FORGE`, `CRYSTAL_EXCITER`, `MOLECULAR_ASSEMBLY_FACTORY`, `TREE_GROWTH_SIMULATOR` | Trace initial access separately from the advanced ore processor, existing algae farm and other bulk hosts. |
| Required | `KUANGBIAO_ONE_GIANT_NUCLEAR_FUSION_REACTOR`, `NEUTRON_VORTEX`, `LHC`, `ADJUSTABLE_SEMI_REFLECTOR`, `RAY_BEAM_POLARIZER`, `BEAM_REDIRECTOR`, `ENERGY_INJECTOR`, `LIGHTNING_ROD`, `SOLAR_STORM_AGGREGATION_REACTOR` | Review power, fusion and particle processing independently of the native MK IV and V reactors. |
| Required | `CONNECTING_ROD_HATCH`, `EXHAUST_FAN`, `HUGE_ITEM_IMPORT_BUS`, `MIRROR_HATCH`, `MODULAR_CONFIGURATION_MAINTENANCE_HATCH`, `INFINITE_PARALLEL_HATCH`, `VOID_ENERGY_HATCH` | Check actual structure predicates and viable alternates for each hatch and support block. |
| Required | `ME_WIRELESS_CONNECTION_MACHINE`, `INDUSTRIAL_PLATFORM_DEPLOYMENT_TOOLS`, `VOID_TRANSPORTER`, `NETHER_REACTOR_CORE` | Verify automation, remote access and destination gates before deciding which controllers to restore. |
| Required | `BIO_OSCILLATION_ELECTRIC_STIMULATOR`, `BIO_OSCILLATION_GENERATOR`, `BOSS_SUMMONER`, `SLAUGHTERHOUSE` | Check resource drops, fuel consumers and corresponding progression decisions. |

## Builder calls

The table covers every skipped method in the converter report. Method names identify the review queue. A builder call can be redundant when a host implements the same behavior directly.

| Status | Methods | Next check |
| --- | --- | --- |
| Optional | `tips`, `tip`, `ruleTooltips`, `moduleTooltips`, `tooltipBuilder`, `addTooltips`, `additionalDisplay`, `renderer` | Restore player guidance and displays with the UI work. |
| Required | `recipeModifier`, `recipeModifiers`, `onWorking` | Compare throughput, power, heat, maintenance and tick behavior with the current host. |
| Required | `recoveryStacks`, `recoveryStaticItems` | Check output amounts and recovery on interruption. |
| Required | `mountedOn`, `or`, `blockProp`, `attribute` | Check placements, module restrictions, interactions and which attributes only describe the machine. |
| Replaced | `checkPriority` | The old dimension repeater and substation priorities belong to the retired wireless EU system. |

The separate 13 skipped statements include imports, fallback references, helper methods, photovoltaic registrations, storage, mana and test infrastructure. These do not add 13 controllers. Check the corresponding feature before retiring any entry.
