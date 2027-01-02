# Machine coverage

`.\dev.ps1 port-machines` lists every machine and builder call it leaves out in the [generated report](../generated/left-out-machines.md). This page says why. `check-tools` compares the two, so each name of the report must be here exactly once. [Machines](machines.md) describes how the machines of the port work.

## Machine decisions

| Status | GTOCore's machines | Reason |
| --- | --- | --- |
| Replaced | `ADVANCED_TESSERACT_GENERATOR`, `TESSERACT_GENERATOR`, `ME_CPU`, `ME_DISK_STORAGE`, `ME_STORAGE` | [Core's AE2 machines](ae2.md): the ordinary interface, Advanced Tesseract, ME Super Computer, disk array and storage access hatch. |
| Replaced | `WORLD_ACCELERATOR` | GregTech Modern 8 has World Accelerators from LV to UV, with a recipe. |
| Replaced | `ANCIENT_REACTOR_CORE` | The [Pelara Mirror](ae2.md#pelara-mirror) has a reactor block and a return portal that adapts to the terrain. |
| Ported by hand | `ME_ENERGY_SUBSTATION` | With its access hatch in [EnergyAccessHatch](../../core/src/main/java/dev/gtoceum/core/ae/EnergyAccessHatch.java). The test `ae_hatch_energy` forms it with and without its extension. |
| Replaced | `ME_SIMPLE_PATTERN_BUFFER`, `LEGACY_ME_SIMPLE_PATTERN_BUFFER` | GregTech Modern 8's pattern buffer. GTOCore only offers both with its simple buffer rule. |
| Removed | `CARVING_CENTER` | It needs Chisel, which the pack does not have. |
| Not needed | `DUMMY_MULTIBLOCK` | An upstream display fallback for the machine now called the Remote Mining Controller. |
| Ported by hand | `WIDE_SLOT_MACHINE`, `SLOT_MACHINE`, `GAME_2048`, `GAME_24`, `JUST_GET_10`, `KLOTSKI`, `MINESWEEPER_CORE`, `NUMBER_PUZZLE`, `SLIDEY`, `SOKOBAN`, `SUDOKU`, `TETRIS` | [ArcadeMachines](../../core/src/main/java/dev/gtoceum/core/common/data/machines/ArcadeMachines.java). The `gto_arcade_*` tests play every game through its window. |
| Ported by hand | `VIRTUAL_COIN_MINER` | GTOCore's structure and prices. `gto_trade_coin_miner` mines two coins with real computation. |
| Ported by hand | `TRADING_STATION` | LV to UV, see [arcade and trading](machines.md#arcade-and-trading). |

The creative heat source and the Village Trading Station are written by hand too. The other statements of the report are photovoltaics and computation parts, which core registers itself, and imports, fallbacks, client setup and development tools, which the port does not need. GTOLib's super storage is private; the ME vault, storage arrays and cells take its place.

GTOCore also redefines GregTech's large machines. The port only takes the five that GregTech Modern 8 lacks. Its Large Material Press stands in for GTOCore's Large Bender and Large Forming Press, also in recipes. The mega blast furnace and mega alloy blast smelter are GregTech Modern 8's, and its large machines keep their own speed and energy use.

## Builder calls

| Status | Calls | Reason |
| --- | --- | --- |
| Partly ported | `tips`, `moduleTooltips`, `tooltipBuilder` | [Tooltips](machines.md#tooltips) show GTOCore's statistics, tips and stories. The lines left out name GTOLib's hatch, heat and cleanroom values. |
| Optional | `ruleTooltips`, `additionalDisplay`, `renderer` | Notes on difficulty settings, displays and client models. The animated renderers are ported. The rest are static skins that have another model here. |
| Optional | `onWorking` | A bolt that the lightning rod sometimes shows. It has no effect on production. |
| Replaced | `recipeModifier`, `recipeModifiers` | These machines use GregTech's overclocking with the [shared upgrades](machines.md#speed-and-parallels) or enforce their own limits. |
| Replaced | `mountedOn` | The nanite controller checks its three module positions itself. |
| Replaced | `checkPriority` | It ordered the old wireless EU system, which ME networks replace. |
