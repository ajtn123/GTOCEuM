# Notices for code ported from GTOCore

GTOCEuM Core's own code is licensed under the MIT License (`../LICENSE`, `META-INF/LICENSE` in the jar). Files ported from GregTech Odyssey's GTOCore keep GTOCore's license. Each file states its license in its header, and ported files name the GTOCore source file and revision they come from and list what was changed.

## GTOCore

The mining affixes under `data/gtoceum_core/apotheosis/affixes` adapt the numerical tables from GTOCore-Main `a5e871ef`, `data/apotheosis/affixes/{ftbu,bedrock_ore,bedrock_fluid_ore}.json`. They use the installed rarity names, current StepFunction bounds and a shared Placebo serializer. The GTOCore license and required notice below apply.

Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)

Licensed under the PolyForm Noncommercial License 1.0.0 (`LICENSES/PolyForm-Noncommercial-1.0.0.txt`, <https://polyformproject.org/licenses/noncommercial/1.0.0>).

- Source: <https://github.com/GregTech-Odyssey/GTOCore-Main>, base reference revision `66e57625`. Inventory, cutting board, Ultimine, Apotheosis mining affixes and gem filter, and the new machine ports use `a5e871ef`. The flat and void dimensions adapt `data/gtocore/dimension/{flat,void}.json` with the vanilla Overworld height and void biome.
- Ported so far:
  - the elements, material flags, material icon sets, rarities, fluid storage keys, materials and tag prefixes;
  - the edits to GregTech's materials;
  - the plain items and blocks, the coil types and the block tier maps;
  - the wireless tower structure, its storage and transfer units, and the receiver cover;
  - research domains, scan rewards, sample crystals, component and energy technology trees and prerequisites, the team research queue, sample analysis station, sampling holders, advanced data access hatch sizes, research data center, Standard Template Construct carriers, recipe exporter, data storage testing plant and interface, thermodynamic analysis platform, HeatCondition, WirelessDimensionRepeaterMachine, MultiblockMEStorageMachine, MEStorageHatch and their recipes;
  - the fluids, effects and damage types;
  - electrochemical ion definitions, molar amounts, charge balancing, ion combinations, the electroplating bath, giant electrochemical workstation, programmable input hatches, Thread Hatch definitions and both membrane hatches;
  - the flow fuel cell, fuel compositions, electrolyte charging and discharge, and the Chemical Energy Devourer;
  - the recipe types, recipe data keys and the slot limits GTOCore set on GregTech's recipe types;
  - GTOCore's own recipe loaders, and a fixed stand-in for the rules they read;
  - the machine definitions, the steam multiblocks and their parts, the void output buses and hatches, the infinite water hatch, the steam fluid hatches, the turbine and combustion engine machines and the air intake map, the precision and component assemblers, the nano phagocytosis plant, the molten core, the bedrock drilling rig, the vacuum and gravity recipe conditions, the vacuum pumps, the vacuum and gravity maintenance hatches, the raw vacuum tube interaction, the law cleanroom filter type, the cleaning and load regulating maintenance hatches, the catalyst hatch, the tower helper (`Towers`), the neutron activator, the neutron accelerators, the sensors, the radiation hatches and the radioactivity trait, the biochemical reaction room, the incubators, the Isa mill and its grind ball hatch, the blaze blast furnace, the large coke oven, the large steam storage tank, the cold ice freezer, the Kerr-Newman homogenizer, the industrial flotation cell, the thermal power pump, the algae farm, the water purification plant and its units, the indicator hatches, the part abilities, the structure predicates, the structure module keys and the tier names GTOCore's definitions use (`GTOValues`, read back from GTOCore's language files).

  They are in `dev.gtoceum.core.common.data`, `dev.gtoceum.core.common.data.machines`, `dev.gtoceum.core.common.block`, `dev.gtoceum.core.common.effect`, `dev.gtoceum.core.common.machine`, `dev.gtoceum.core.common.recipe`, `dev.gtoceum.core.data.recipe`, `dev.gtoceum.core.config`, `dev.gtoceum.core.api`, `dev.gtoceum.core.api.data.material`, `dev.gtoceum.core.api.data.tag`, `dev.gtoceum.core.api.machine.part` and `dev.gtoceum.core.api.pattern`. The last package also holds GTOCEuM's own MIT stand-ins; each file's header says which license it is under.
- The tiered transfer support in `dev.gtoceum.core.ae.AccelerationCard` and the dedicated resource cell recipes in `InfinityCells` adapt `SpeedCards.java` and `GTOInfCells.java` from GTOCore-Main at `a5e871ef`. Both files retain the GTOCore license and notice.
- SpaceRecipes adapts GTOCore's RocketAssembler, AssemblyLine, CircuitAssembler, Mixer, FuelRefining and SatelliteControlCenterMachine under the same license. SatelliteCenter uses the upstream structure and adapts its crafting recipe. ElevatorMachines uses compact structures. The resource recipe tables adapt MinerModule, DrillingModule and api/data/RocketFuels. ComponentPrinting adapts GTOPartsRecipeHandler and the item identifier stored by DiscItem. Its data disc model uses a vanilla texture by ID. OrbitalSmelter, ProbeReceiver and StarcoreMiner adapt OrbitalSmeltingFacility, SpaceProbeSurfaceReceptionMachine and StarcoreMinerMachine under the same license. Station and elevator behavior was implemented independently against Modern. Photovoltaics, EngineeringModule, the Dyson controllers, galaxy save data and probe bonuses adapt GeneratorMultiblock, SpaceElevatorDataModuleMachine, AbstractPhotovoltaicMachine (including the Daybloom Motif output mode) and the Dyson machines, DysonSphereSavaedData and SpaceProbeSurfaceReceptionMachine under the same license. OrbitalComputing adapts the processor capacities, power and cooling demand of ExResearchComputationPartMachine under the same license. Its active coolers use Modern's HPCA coolant tag. Rocket item models reference GregTech assets by ID.
- The planetary ore prefixes and material lists follow GTOCore's GTOOres. The generated JSON under `space/` adapts GTOOres' planetary veins and GTOBedrockFluids' normal preset to GregTech Modern. Each vein is split by dimension and Pluto's Certus Quartz uses Modern's layered generator. These files, the galaxy condition and the ported planetary gas and space debris recipes are covered by the same GTOCore license. This notice supplies the attribution for JSON files that cannot contain headers.
- Solar output numbers in SpaceBody reference GTOCore revision `3121e23` and Ad Astra 1.15.21 planet data. No Ad Astra code or assets are included.
- The deployment layouts in `src/main/resources/gtoceum_core/pattern/platforms/` are GTOCore's unchanged binary files from `src/main/resources/platforms/gtocore/`. The converted palettes, component costs and individual designer credits in `gtoceum_core/platforms.json` come from that directory and `PlatformTemplateStorage.java`. These resources retain the same GTOCore license.
- GTOCore's multiblock structure files, `src/main/resources/gtoceum_core/pattern/**/*.mbs` (in the jar at `gtoceum_core/pattern/`), are copied unchanged from GTOCore's `src/main/resources/pattern/` and are under the same license. They are binary, so this notice states it for them.
- The language files `../localization/gtoceum_core/en_us.json` and `zh_cn.json`, packed into the jar as `assets/gtoceum_core/lang/`, combine GTOCore texts with explicit translations in the adjacent `en_us.yaml` and `zh_cn.yaml` via `scripts/core-port/gen_lang.py`. They are under the same license. JSON has no comments, so this notice states it for them.
- These files come from GTOCore's generated resources, written by `scripts/core-port/port_items.py`, `port_blocks.py` and `port_fluids.py`, and are under the same license:
  - the blockstates in `src/main/resources/assets/gtoceum_core/blockstates/`;
  - the models in `src/main/resources/assets/gtoceum_core/models/`;
  - the client item definitions in `src/main/resources/assets/gtoceum_core/items/`;
  - the item, block and fluid tags in `src/main/resources/data/*/tags/`;
  - the block loot tables in `src/main/resources/data/gtoceum_core/loot_table/`;
  - the damage types in `src/main/resources/data/gtoceum_core/damage_type/`.
- The machines' blockstates, models and client item definitions in the same directories are made by GregTech Modern 8's model builders from the ported machine definitions, in core's data run, and copied by `scripts/core-port/copy_machine_models.py` (listed in `scripts/core-port/outputs/copy_machine_models.txt`). They are under the same license.

- The cutting board recipe in `src/main/resources/data/gtoceum_core/recipe/cutting/onion.json` adapts `data/recipe/classified/Vanilla.java` at `a5e871ef` to the Farmer's Delight 26.1 recipe format. The Ultimine exclusion tag adapts the default chain mining blacklist in `config/GTOConfig.java` at the same revision. Both retain the license above.

GTOCore's textures are licensed under CC BY-NC-SA 4.0 and its quest texts are All Rights Reserved. GTOCEuM Core contains neither yet.
