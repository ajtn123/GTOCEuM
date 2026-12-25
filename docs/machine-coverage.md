# Machine coverage

The [converter report](core-port-machines.md) measures missing Java declarations. This review groups them by gameplay impact. **Required** means the gameplay route still needs verification or implementation. **Replaced** means another path serves the role, with no claim of exact parity. Optional features stay on the backlog.

## Early industry and bulk processing

| Machine | Operation in this port |
| --- | --- |
| Wind Mill Turbine | ULV through HV. Install a wood, iron, steel or carbon rotor by hand. Leave a 5×5 area clear behind the machine. Height and weather affect generation in the Overworld. The rotor wears and can be removed with an empty hand. |
| Large Steam Solar Boiler | Build the five-block-wide collector with 3–29 panel rows. Each exposed panel produces 15 mB of steam per tick in bright weather. The boiler stops when dry. |
| Leap Forward One Blast Furnace | Each of 2–32 layers adds two parallel operations. Heat builds during work and shortens recipes above 400 K. It doubles the parallels at 1,000 K, triples them at 1,500 K and quadruples them at 2,000 K. The hot chamber damages occupants. |
| Large Steam Circuit Assembler | Place 16 matching circuits in an input bus and sneak-use with an empty hand to engrave. Sneak-use with an item to toggle double output at four times the duration and steam rate. |
| Primitive Distillation Tower | Install heat hatches at both ends. Each bath requires at least one bucket. The lower bath must reach 400 K. Fluid products leave in layer order. |
| Steam Cracker | Heat the bath to at least 450 K. Higher temperatures shift output from light to severe cracking. Uninterrupted operation improves yield over 40 batches. |
| Huge Item Import Bus | Accepts a single item type and component set. Eight working slots refill from the reserve through the ninth slot. A recipe sees the working inventory, not the full reserve. |
| Integrated Ore Processor | Accepts ores and raw ores. Circuit 1 runs dry, 2–4 use distilled water, 5–7 use the ore’s chemical wash and 8 uses magnetic separation. The extension supports eight lines. Sneak-use empty-handed to toggle duplicate recipes. |
| Large Algae Farm | Supply seed algae and colored halide lamps in item buses and biomass in a fluid hatch. Growth depends on lamp color, seed count, glass and power tier. |
| Large Rock Crusher, Rolling Mill, Arc Generator, Laminator and Laser Welder | Run their single-block recipes in bulk with a Parallel Hatch, like GregTech Modern's own large machines. The rolling mill also runs cluster mill recipes. |
| Thermal Generator | ULV through MV. Burns any furnace fuel, lava or creosote at 8 EU/t each, and as many at once as its voltage allows. Duration grows with the square root of the burn time, so coal lasts 113 ticks. Buckets are refused; pipe lava in. |

The thermal hatches use registered fluid temperatures. They do not simulate heat transfer. The wind rotor uses a tinted GregTech item model, and its blades turn with the wind. The solar boiler has fixed width and variable depth. The algae farm uses ordinary buses in place of the dedicated algae access hatch, and takes ME fluid input hatches.

## Forestry, generators and support parts

| Machine | Operation in this port |
| --- | --- |
| Tree Growth Simulator | Sneak-use the controller with a GregTech axe or chainsaw. An empty hand takes it back. Material speed, harvest level and Efficiency reduce processing time. Fortune and chainsaws increase yield. Wear applies after successful input consumption. |
| Lightning Rod | EV, IV and LuV variants collect a strike from an upright vanilla lightning rod directly above. Output is 256 A at the previous voltage tier. The rod may break. Another strike at full charge overloads the generator. |
| Exhaust Fan | A direct muffler outlet. Keep the three blocks in front clear. Remote exhaust pipes are outside this port. |
| Environment Control Auto Maintenance Hatch | Install an electric heater, gravity or vacuum configuration hatch, or a configurable cleaning hatch in the window's slots or by sneak-using it. Without a heater, the front face takes in heat from heaters and heat pipes. The heater enables 273–4,800 K. The gravity setting accepts 0–100. The vacuum module provides tier 4. Sneak-use empty-handed to recover the modules one at a time. |
| IO Mirror Hatch | Sneak-use a data stick on an item, fluid or dual hatch, then use it on the mirror. Both ends must be loaded in the same dimension and owned by the same team. The assembler uses an ME Interface in place of the original Tesseract Generator. |
| Infinite Parallel Control Hatch | The control accepts 1 through 2,147,483,647 parallel operations. Inputs, power and output space still limit actual production. |
| Void Energy Hatch | Discards generator output permanently. Cables cannot charge or discharge it. |

The two last hatches have no upstream survival recipe in the reference snapshot. They remain available for creative setups and tests.

## Advanced controllers and travel

| Controller | Behavior |
| --- | --- |
| Advanced Fusion Reactor MK-I | The LuV base ring stores 10 million startup EU per energy input. Each of four nested high-energy modules doubles storage. The reactor retains startup heat between jobs and cools by 10,000 EU per idle tick. |
| Neutron Vortex | The kinetic mode checks the activation window without spending kinetic energy each tick. Build the optional receiver and sneak-use with an empty hand while idle to switch to electrical operation. It runs in one fifth of the normal duration and draws five times the sum of the two MeV limits in EU/t. |
| Energy Injector | Charges one item per job through normal energy inputs, including ME hatches. The injector respects GregTech battery tiers and the configured FE conversion rate. A partially charged item keeps its other components. |
| Nether Reactor Core | Supply EV power and use the controller with an empty hand. It stores 409,600 EU per trip and searches for an open landing above the Nether origin. |
| Void Transporter | Supply HV power and use the obsidian above the controller with empty hands. Crying obsidian selects the flat dimension. Both trips cost 409,600 EU. Use the arrival block with empty hands to return. |

The transporter keeps a per-player return address and uses an open landing column. It never clears a room at the destination. The flat world uses the vanilla void biome with a grass surface at Y=63.

Three upstream controllers currently have limited behavior. The God Forge uses 100 mB of water per second and [turns its ring](rendering.md#machine-effects) without producing an item. The Large Hadron Collider is a structure with no recipe logic. The Solar Storm Aggregation Reactor checks solar surface weather, but the reference defines no aggregation recipes. These controllers do not provide survival production routes.

## Optical paths

The Beam Access Hatch follows loaded, axis-aligned paths up to 64 blocks long. Use an empty hand on a redirector or semi-reflector face to select its output. Sneak-use the semi-reflector to move five percentage points of power between the reflected and straight branches. A powered crystal exciter beside an excitation crystal doubles the passing power for 2,048 EU per incident intensity unit. Two receivers behind a splitter share that cost in the same tick. The polarizer uses circuit 1 and a reusable bucket of chloroethoxyethane to rotate linear polarization 45 degrees.

## Automated assembly and building

| Machine | Operation in this port |
| --- | --- |
| Molecular Assembly Factory | The integral framework gives one thread at ULV and four per tier from LV. Each tick, one ready hatch can return one queued result stack per thread. The two MV hatches each hold 18 crafting patterns and buffer 18 stacks. The regular hatch accepts AE crafting jobs. Enter a target stock beside a pull pattern to replenish its product every two seconds. Zero turns that slot off. Both pay one EU per primary output item. |
| ME Wireless Connection Machine | Sneak-use an ME Wireless Machine Configurator on an anchor, then use it normally on a second connector. The endpoints form a real AE cable, including across dimensions. Both must be loaded and on the same team. Sneak-use empty-handed to disconnect. Clearing the anchor invalidates its saved addresses. The storage array has no pairing function. |
| Industrial Platform Deployment Tools | Sneak-use empty-handed to cycle through 37 layouts. Load standard, extended or special industrial components by hand. Small, medium and large components contribute 200, 1,000 and 5,000 credits. Sneak-use with a matching component to withdraw whole units. Use empty-handed to prepay and build in front of the controller. Use again to pause or resume. Sneak-use during a job to cancel and forfeit its cost. |

Platforms extend from the centre of the near edge at controller height. A job processes up to 128 cells per tick while its operator is in the dimension. An obstacle, unloaded chunk or denied placement pauses the job. The converter keeps the original shapes and author credits and replaces unavailable decorative variants with vanilla blocks. The original editor and export workflow are outside this port.

## Mob processing and bio-oscillation

| Machine | Operation in this port |
| --- | --- |
| Boss Summoner | The pedestal spends its input voltage for 400 ticks divided by the tier plus one. It asks Apotheosis for an invader at the owner's world tier, with tier × 4 luck. An offline or off-world owner uses Haven. The machine tries the space above the centre and then one block higher. It stays idle without Apotheosis or on peaceful. |
| Slaughterhouse | Set circuit 1 for passive mobs or 2 for hostile mobs. Sneak-use a spawn egg or an Apotheosis summoner to select a target. Sneak-use empty-handed to remove it, or to toggle filtering of custom drops when empty. Glass and power limit the number of loot rolls. The machine uses real entity loot tables and sends experience fluid through the output hatch. It leaves live entities alone. Mod-specific bonus drops and jars are outside this implementation. |
| Bio-Oscillation Generator | Supply one of the five in-game cluster or heart items and a matching or higher medium tier. The generator reserves up to 64 items and one billion mB, then runs 20-tick cycles. The machining tier gates fuel. Energy control tiers 2 and 3 multiply generation by 1.2 and 1.5. Sneak-use empty-handed to change the drain threshold in ten percentage point steps. A blocked outlet retains the spent fluid. |
| Connecting Rod Hatch | The four laser-welded materials give grades 1–4, with 1,350 to 86,400 uses. One use is charged per accepted cycle. |
| Bio-Oscillation Electric Stimulator | Mount the optional module at the designated socket. Sneak-use empty-handed to set intensity in ten percentage point steps. Its own power hatch pays for 240 ticks before the module can spend accumulated points and boost the generator. |

The generator advances its internal clock on completed jobs. Pausing a machine stops fuel aging and preserves active boost time. The original consumes elapsed world time.

## Production and upgrades

The Recycler opens a batch of scrap boxes with one weighted result per box. A blocked output keeps the same roll. Nine controllers recover a product through a muffler after completed work. A machine can return a fixed item, a sample of the primary product or a tiny dust. The vacuum dryer returns salt outside its drying mode.

### Thermal reactors

The Large Naquadah Reactor, Hyper Reactor and Advanced Hyper Reactor run one load of fuel at a time and multiply its power. A reactor's multiplier is one over the share of energy it loses, half without a coolant.

| Reactor | Coolants: multiplier, most mB per second | Confinement plasma |
| --- | --- | --- |
| Large Naquadah | Liquid Helium ×16.7, 20. Sodium Potassium ×66.7, 10. Liquid Glacio Air ×250, 40. | None |
| Hyper | Liquid Glacio Air ×16.7, 40. Taranium-enriched Liquid Helium-3 ×66.7, 2. Gelid Cryotheum ×250, 2. | The one for the fuel, ×4 on top, peak 160%, 1 mB per ×16: Orichalcum for UEV, Enderium for UXV, Infuscolium for OpV, Metastable Hassium for MAX |
| Advanced Hyper | Taranium-enriched Liquid Helium-3 ×66.7, 4. Liquid Starlight ×250, 4. Cosmic Element ×1,000, 4. | Starmetal ×2, peak 145%, or Dense Neutron ×4, peak 175%, 1 mB per ×32 |

- A reactor takes the strongest coolant with a full second's amount in its hatches, every second. Helium, Sodium Potassium, Glacio Air and Helium-3 come back through an output hatch, or are vented without room for them. Plasma for the whole cycle is taken at the start.
- The core starts at 60% efficiency and reaches 100% at 40% heat. From 70% heat efficiency climbs to its peak, 135% without plasma, which holds between 80% and 90%. Past that it falls back to 100%. A core at its rated multiplier settles at 85% heat. Overheating does no damage.
- The output hatches limit the power, and the window has a cap on the multiplier. A reactor held below its rated multiplier takes less coolant and runs cooler. A cap above it overdrives the reactor by up to 25%, which overheats the core.

The multipliers, flows, peaks and plasma come from GTOCore. GTOLib holds the controller, which is not public, so the heat curve, the warm-up time and the overdrive limit are port choices. `verify-core gto_production_recovery` checks the multipliers, the curve, coolant and plasma use, the cap and the hatch limit.

### Rarity Forge

The Rarity Forge converts Apotheosis salvage and upgrades matching gem pairs one purity at a time. Use the matching circuit, gem dust and three pieces of salvage. The first valid grade depends on the gem. The installed version has five salvage materials and six purity grades.

- Attach one LV through LuV power amplifier to an electric processing machine for 1.5× through 4× speed. It raises EU/t in proportion and rounds up to whole ticks and EU. Removing the cover restores the previous rate for future jobs.
- Use a speed or energy module on the machine to reduce its duration or EU/t. **Requires level 10 and spends up to 30,970 XP per use.** The random improvement scales with level up to level 100. Each multiplier bottoms out at 50%. Further attempts at the cap leave the item and XP intact.

The standard GregTech recipe logic applies these modifiers after machine-specific overclocking. The original laser-loss overclocking formula is unavailable. The Precision Assembler and Processing Array use GregTech Modern overclocking.

## Utilities

| Machine | Controls and limits |
| --- | --- |
| Performance Monitor | Use an empty hand to time nearby loaded machines in a 3×3 chunk area. After two seconds the monitor lists the eight slowest by average µs/t. It skips other teams’ machines. Sneak-use to measure device callbacks on the ME grid connected at the rear. Global profiling stays unchanged. |
| Redstone Timer | Configure the wait and pulse lengths in ticks, strength from 1 to 15 and whether to resume a paused cycle. Mode 0 runs continuously, 1 needs a signal on the front and 2 requires no signal. Pulses leave the back. A soft mallet disables the clock and resets the cycle. |
| Crafting Station | The regular crafting screen keeps its 3×3 grid in the block. One player can edit it at a time. Breaking the station drops the ingredients. |
| [ME Teleportation Endpoint](transportation.md#me-teleportation) | Use an empty hand to choose a loaded team endpoint on the same powered ME network. The HV machine supports local and cross-dimensional trips. The menu shows the EU cost. |
| Super Storage Integrator | Connect one vault hatch and supply empty super or quantum chests and tanks through item import buses. Separate item and fluid pools share each pool’s combined capacity across its type limit. The lowest hermetic casing tier plus one multiplies capacity. Use a stack of chests or tanks to set that pool’s type limit to the stack size. Sneak-use empty-handed to restore both automatic limits. Removing containers can block insertion but never prevents extraction. |
| Wireless Charger | EU input hatches supply nearby team members’ equipment at the native GregTech standard charging range. Install one HV field generator on an HV or higher controller to enable storage charging. Attach the charging cover to a GT inventory with its face against an ME connection on the controller’s network. Sneak-use the controller with an empty hand to remove the upgrade. |

The original private drawer capacity formula is unavailable. The port uses the native container sizes and does not destroy overflow. The wireless charger has no machine-to-machine EU output. The ME network identifies which upgraded charger can reach a cover. The charge comes from the controller’s input hatches.

## Machine decisions

| Status | Upstream definitions | Evidence or next check |
| --- | --- | --- |
| Replaced | `ADVANCED_TESSERACT_GENERATOR`, `TESSERACT_GENERATOR`, `ME_CPU`, `ME_DISK_STORAGE`, `ME_STORAGE` | [Core AE2](core-ae.md) supplies the ordinary interface, Advanced Tesseract, ME Super Computer, disk array and storage access hatch. Check capacity and range separately from identity. |
| Replaced | `WORLD_ACCELERATOR` | GregTech Modern 8 has its own World Accelerators from LV to UV, with a recipe. |
| Replaced | `ANCIENT_REACTOR_CORE` | [Ancient World](core-ae.md) uses a reactor block and a terrain-aware return portal. |
| Ported | `ME_ENERGY_SUBSTATION` | Written by hand with its access hatch in [EnergyAccessHatch](../core/src/main/java/dev/gtoceum/core/ae/EnergyAccessHatch.java). `ae_hatch_energy` forms it with and without its extension. See [ME hatches and buffers](core-ae.md#me-hatches-and-buffers). |
| Replaced | `ME_SIMPLE_PATTERN_BUFFER`, `LEGACY_ME_SIMPLE_PATTERN_BUFFER` | Use the Modern pattern buffer for the base function. Both upstream variants were gated by the simple buffer slot rule. |
| Removed | `CARVING_CENTER` | Upstream OptionalMachine gates carving on Chisel. The [pack removed Chisel](mod-compatibility.md). |
| Obsolete | `DUMMY_MULTIBLOCK` | Private fallback definition in GeneratorMultiblockRegisters, with the Void Miner as its item. |
| Ported | `WIDE_SLOT_MACHINE`, `SLOT_MACHINE`, `GAME_2048`, `GAME_24`, `JUST_GET_10`, `KLOTSKI`, `MINESWEEPER_CORE`, `NUMBER_PUZZLE`, `SLIDEY`, `SOKOBAN`, `SUDOKU`, `TETRIS` | Written by hand in [ArcadeMachines](../core/src/main/java/dev/gtoceum/core/common/data/machines/ArcadeMachines.java). The `gto_arcade_*` GameTests play every game through its window. See [Arcade and trading](#arcade-and-trading). |
| Ported | `VIRTUAL_COIN_MINER` | It keeps the original structure and prices. `gto_trade_coin_miner` mines two coins with real computation. |
| Ported | `TRADING_STATION` | LV to UV. It trades from the wallet on a membership card. See [Arcade and trading](#arcade-and-trading). |

The converter leaves two more declarations to the core: the creative heat source, which `gto_heat_network` covers, and the [Village Trading Station](magic-progression.md#village-trading-station), with nine automated Easy Villagers trades, stock upgrades and rear export.

GTOCore also redefines GregTech's large machines. This port takes only the five that GregTech Modern lacks. Its Large Material Press already bends, compresses, hammers and forms, so it stands in for GTOCore's Large Bender and Large Forming Press, also in recipes. The mega blast furnace and mega alloy blast smelter are GregTech Modern's own, and its large machines keep their speed and energy use in place of GTOCore's multipliers.

## Arcade and trading

A Palm-Sized Bank opens a wallet with 37 technician coins and issues membership cards for 15. A card in a Trading Station lets its holder, and the players the holder shared it with, trade from that wallet. The first station is crafted from a card. Later tiers are bought in the station itself.

- **Voltages:** handing in a machine hull once unlocks the energy trades of its tier. The LV hull also unlocks the LV Super Tank and Super Chest.
- **Energy:** trades with energy settle against the Wireless Energy Towers of the station's [ME network](core-port.md#wireless-energy), because energy belongs to a network here and not to a team. A trade moves all of its energy at once or does not happen. It needs access to that network.
- **Moon:** the oxygen module needs the team to have discovered the Moon. GTO gates it with a quest.
- **Coins:** exploration loot, the games, the weekly check-in and the Virtual Coin Miner supply them. Both slot machines return about 95% of what is bet.
- **Turkish Blocks:** a new row leaves two to five cells empty and leans toward fewer on higher levels. GTO rounds these odds down while adding them up, so from the 20th row on it almost never leaves five.
- **Overseer Coke:** after a drink, jumping on a working single-block machine advances its recipe and uses up the effect. Dungeons, jungle temples and lotteries supply the first tiers. The canner makes all small ones from lunar cheese, golden apples and cider, each from the tier below.

Goods of mods that are not installed are left out. Pipes cannot reach the station's slots, as in GTO. The station has no tanks, because no trade uses fluids. The `gto_trade_*` GameTests cover the bank, the station, its energy trades, the miner and the jump.

## Restored production modifiers

The converter maps 11 public GTOCore controller declarations to [ProductionModifiers](../core/src/main/java/dev/gtoceum/core/api/machine/multiblock/ProductionModifiers.java). These calls are absent from the skipped inventory below.

| Controller | Behavior |
| --- | --- |
| Chemical plant and polymerization reactor | Each coil tier above Cupronickel saves 5% of base time and EU/t. The port interprets upstream’s 0.25 and 0.5 parameters as minimum multipliers. |
| Physical and chemical vapor deposition | Physical duration scales by the inverse square root of glass tier. Chemical duration scales with coil temperature and stops at 20%. |
| Thermo press and plasma condenser | Duration scales by 0.9 per hermetic tier or 1/1.1 per glass tier, respectively. |
| Engraving laser plant | Normal engraving and welding use parallel hatches. Welding gets a fivefold speed bonus. Precision engraving stays single. |
| Large void miner | Random ore parallel quadruples each tier above ZPM. Fixed recipes retain their normal behavior. |
| Vacuum drying furnace | Vacuum drying uses Modern blast furnace heat checks and overclocking. Dehydration retains ordinary electrical overclocking. |
| Swarm core | Nano forge jobs take 5% of base time before perfect overclocking. |

The private GTOLib implementation is unavailable. The coil floors are port choices. Verify throughput against survival builds.

## Builder calls

The table covers every skipped method in the converter report. Method names identify the review queue. A builder call can be redundant when a host implements the same behavior directly.

| Status | Methods | Next check |
| --- | --- | --- |
| Partly ported | `tips`, `moduleTooltips`, `tooltipBuilder` | [Machine tooltips](core-port.md#machine-tooltips) show GTOCore's statistics, tips and stories. The lines still left out name GTOLib's hatch, heat and cleanroom values. |
| Optional | `ruleTooltips`, `additionalDisplay`, `renderer` | These supply notes on difficulty settings, displays and client models. The animated renderers are [ported](rendering.md#machine-effects). The calls still listed are static skins with a replacement model. |
| Optional | `onWorking` | The lightning rod’s intermittent visual bolt has no production effect. |
| Replaced | `recipeModifier`, `recipeModifiers` | Eight declarations use native overclocking and the shared upgrades above. The freezer, tree simulator, processing array, PCB factory, circuit assembly line, precision assembler and two electrochemistry machines enforce their own limits. |
| Replaced | `mountedOn` | The Nanites controller checks its three module positions through its own structure logic. |
| Replaced | `checkPriority` | The old dimension repeater and substation priorities belonged to the retired wireless EU system. |

The remaining skipped statements include imports, fallback references, helper methods, photovoltaics, storage and test infrastructure. These do not add additional controllers.
