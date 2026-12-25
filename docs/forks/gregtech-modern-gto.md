# GregTech Modern GTO Edition port plan

Rebuild the gameplay of GregTech Modern GTO Edition on the `26.1.2-gto` branch of `mods/gregtech-modern`, which starts from `26.1.2` at `91e8efce`. Keep GregTech Modern 8's behavior, and change it only where the GTO edition changed it on purpose for gameplay. The architecture and the implementation are free to differ: the work is written against GregTech Modern 8, not replayed from GTO's 581 commits. [GregTech Modern port](gregtech-modern.md)

GT recipe categories can restrict which controllers JEI lists as catalysts. The three nanite tabs each show the processing center and their matching module while continuing to use one machine recipe type. The Xaero integration also resolves the current session for each temporary waypoint and clears pins on disconnect. See the [integration checks](../upstream-integrations.md).

The miner loop in `9b957147d` checks power and advances the pipe once per tick. `IMiner` selects targets, sets the per-operation batch size and handles non-ore targets. Stock miners default to one ore. The GTOCEuM miners select ore and fluid sources and keep a full tank from deleting a source.

The chemical bath in `a121a60af` has two fluid inputs. The platinum resin recipe needs chloroplatinic acid and hydrogen in separate tanks.

The mana capability in `02ac0524` adds signed `MANAt(long)` rates for Java and KubeJS, persistent directional mana storage, and recipe viewer text. `74ad80ae` disables voltage overclocking for tick-mana recipes to preserve their total mana per operation and bounds parallelism by available input mana and output space. `f9896f8ed` derives mana input and output rows from the loaded recipe instead of an allowlist of recipe types.

## References

Use the latest revision of each source. Check for newer ones before each phase.

| Reference | Use |
| --- | --- |
| GTO edition 26.12.7, `gto` at `c01965cf86` | Behavior reference, pinned by GTOCore-Main `7c444ff6`. See the [sync record](../UPSTREAM.md). |
| Upstream 1.7.0 at `5c18ed93` | GTO's branch point. The parity report uses it to tell GTO's changes from upstream's. |
| Upstream `1.21` head at `cf314e5c0` | Reviewed. [What the fork took](#fixes-from-gregtech-modern-121) |
| `26.1.2` at `91e8efce` | Base: upstream 8.0.0 and later fixes, ported to 26.1.2. |

26.12.5 changes only build metadata and dependencies from 26.12.4.

GTO's commits from 26.11.29 (`8b8b8acd`) to 26.12.4 (`2db40f17`) are not reviewed for the fork yet:

- `eb71b727` makes furnaces stronger. The steam furnace's recipes take half the EU/t (LV/2), the electric furnace gets a 0.5× duration modifier, and the multi smelter's EU/t doubles.
- `86f5dda8` adds crafting recipes for the ID, fluid ID, NBT and durability filters from an item or fluid filter, and an assembler recipe for the advanced machine controller cover.
- `2db40f17` removes the world accelerator. GTOCore later added its own. The fork keeps GregTech Modern 8's, from LV to UV with a recipe.
- `21f8237f` lets right-click clear the ID, NBT and tag filters' text fields.
- `9dfa935c` and `ec8b7c46` add ore vein search to Xaero's World Map. This is integration, not gameplay.
- `0ad9231c`, `84cd03c2` and `899fd631` are CI, version and contributor guideline changes.

## Fixes from GregTech Modern 1.21

Commits from `0eb58d28e` to `cf314e5c0` that the fork took:

| Commit | Change |
| --- | --- |
| `aa41a5245` | The ZPM large pipe component is iridium. |
| `2b8ba6f6b`, `d7f5df8f5`, `7af74d1a0` | Machines only get the modifier that carries spoilage over to products while spoilage is on. |
| `d88f86dcc` | An HPCA component's tooltip no longer fails without a controller or on the server. |
| `ebc90d21c` | A multiblock pattern with an empty predicate stops with the symbol's name when it is built. |
| `504357436` | Depleted ore veins keep their marker on the world maps. |
| `ea07991b0` | A potion fluid keeps its potion through a brewery, and recipe viewers list each brew once. |
| `50dc3d38c` | Blast furnace and smoker recipes are made as such and take 100 ticks. They used to become furnace recipes. |
| `7da8bc9a5` | Combining the energy hatches of a machine works for voltages and amperages past 32 bits. |
| `cf314e5c0` | Demagnetizing recipes have IDs of their own, so they no longer replace another recipe. |

Left out: the KubeJS content event (`bff885722`, `2d0802757`), the EMI fix (`268f65a92`), the Russian texts (`bcd3cd45d`), the language file rework (`bafe9aabb`), a KubeJS binding (`d699264e2`) and the bloom colors with Sodium (`909146077`), which this fork draws in its own way. The fork already had `ba5d37485`.

From GTO's 26.12.10 come the steam hatch's 128 buckets and energy totals that stop at the largest 64-bit number instead of turning negative. A battery buffer of very large batteries now charges until each battery is full. Three GameTests cover the energy totals, the battery buffer and the cooking recipes.

The fork also keeps a dual hatch's color when a screwdriver changes its direction, and a spray can that paints connected blocks stops at a different machine, after GTOCore `3b166a0c`. `verify-core gregtech_fork` brews a potion and takes the output hatch from an Active Transformer and puts it back.

## Approach

- **Port behavior, not code.** Each GTO change is written against GregTech Modern 8's systems: ModularUI, GregTech's own sync and save code, Registrate 26.1 and GregTech's recipe lookup. GTO code is copied only where it fits as is. Copied code keeps LGPLv3 and credits the GTO edition.
- **Port only intended gameplay changes.** Before porting a difference, read the GTO commit that made it. Dedicated commits and deliberate edits count. Side effects of refactors, recipe ID collisions and inlining slips do not, and neither do changes to implementation only, such as item ID layouts. Upstream's changes since 1.7.0 stay.
- **Check parity with data.** The same dump runs on upstream 1.7.0, the GTO edition and `26.1.2-gto`. A three-way report classifies each difference as GTO's change, upstream's change, or both. Every GTO change is a port item or a difference listed in this file with its reason. [Parity tools](../../scripts/parity/README.md)
- **Split the work with the GTOCEuM core.** GregTech keeps what GTO changed inside GregTech. Content GTOCore owns stays with the core port. GregTech adds the hooks the core needs, designed from what the core does rather than from GTO's API. 384 of the 643 GregTech classes GTOCore-Main imports do not exist in GregTech Modern 8.
- **One feature per commit or short series** on `26.1.2-gto`, using Conventional Commits. Rebase the branch onto `26.1.2` when the base moves.

## Dependencies

None of GTO's libraries is ported. Each is replaced or dropped. A feature from GTOUtils, GTORenders or DataSyncLib that turns out to be needed is ported into `lib/` under its original license, not into this fork. [GTOCEuM Lib](../../lib/README.md)

| GTO dependency | Use in the GTO edition | Plan |
| --- | --- | --- |
| LDLib 1, GTO's `uipro` and `uiwidgets`, Taffy | Every screen | ModularUI. Rebuild the controls that carry gameplay first and the convenience views after. |
| DataSyncLib (LGPLv3) | Sync and saving, 198 files | GregTech Modern 8's own sync and save code. |
| `com.gto.registrate` | Bundled copy of Registrate | Registrate `MC26.1-1.5.7`, already used. |
| GTOUtils (PolyForm Noncommercial) | Tick scheduler, `LoadedChunks`, `LevelStore` | Not needed for gameplay. If a feature is needed, port it into `lib/`. |
| GTORenders (PolyForm Noncommercial) | Ring and particle effects | Cosmetic. Recorded for later; port the effects into `lib/` on 26.1's render pipelines. |
| FastCollection, RecipeSearch | Collections and recipe lookup | No license, so they cannot be used. Use fastutil and GregTech Modern 8's lookup. |
| Duplicationless | `RegistryEntry` helper | Not needed. GregTech Modern 8 looks up registries directly. |
| AE2 keys as GregTech container storage | Internal inventories | Keep GregTech Modern 8's handlers. AE2 access uses the existing AE2 integration. |
| EMI pages | Recipe and multiblock views | JEI, which the pack uses. Add JEI equivalents of GTO's EMI features where they matter. |

## Port order

### 0. Setup and parity dump (done)

`runParityDump` on `26.1.2-gto` writes registries, machines, covers, recipe types, recipes, materials, tags and config. Matching dumpers run on the 1.20.1 references. `scripts/parity/compare.py` writes the report.

First report, GTO 26.11.29 against `26.1.2-gto` at `a71c1967`:

| Area | GTO's changes | Upstream's changes since 1.7.0 |
| --- | --- | --- |
| Blocks and items | 30 blocks and 164 items added, 123 blocks removed | 238 items added, 168 removed or renamed |
| Recipes | 470 assembler recipes and the chainsaw recycling added; 397 field changes in matched recipes, mostly 4× faster distillery recipes, recycling of items whose crafting changed, no research scanning data, and `disable_distillery` on liquid air | About 4,500 recipes added (welder, spooler, ore variants per stone, recycling) and 3,850 field changes, mostly recycling |
| Covers | Advanced machine controller, recipe handler control | |
| Config | `shouldWeatherOrTerrainExplosion` on; 4 options added (`dualChamberPressurizationMode`, `superStorageInteraction`, UI scheme and textures); hazards, ghost circuit and dumps removed | 6 defaults changed, such as ordered Assembly Line fluids and harder advanced iron recipes |

Differences kept, because GTO did not make them on purpose:
- Distillery recipes generated from the distillation tower take twice the tower's duration. GTO's recipe refactor (`03d53193`) deleted `OverclockingLogic` and inlined `STD_DURATION_FACTOR` (0.5) where `STD_DURATION_FACTOR_INV` (2.0) was used, so its distillery recipes run four times faster.
- The glass block solidifier keeps its own recipe (12 ticks, 4 EU/t). In the GTO edition, the generic material block recipe overwrites it by sharing its ID (20 ticks, 7 EU/t).

Upstream's changes since 1.7.0 stay, including its recipes and its content. The dump does not cover crafting-table recipes yet.

### 1. Content set and IDs

Done on `26.1.2-gto`: energy converters, passthrough hatches and long-distance pipelines are removed (`9ea6ae0a`), and machine explosions in rain and near fire are on by default (`9d4d203e`). GTO turned that default on in `f8001b17`, together with moving the check to an async tick.

| Group | Plan |
| --- | --- |
| Removed by GTO and re-added by GTOCore: 21 GCYM large machines, the Alloy Blast Smelter, Mega Blast Furnace, Mega Vacuum Freezer, parallel hatches and ME parts | Keep them in GregTech until the core port has its own versions. Then a GregTech option skips registering them. Which side owns them is the core port's decision. |
| Removed by GTO with no replacement: energy converters (`8e5fbd24`), passthrough hatches (`f7d37163`), long-distance pipelines (`71fd1ab5`) | Removed. |
| Pollution: GTO deleted environmental hazards, ducts and their recipe condition (`c49d9ac2`). Material hazards and medical conditions stay. | Removed (`a0157e6a`). The Air Scrubber now runs its carbon monoxide recipe anywhere, as in GTO; before, it needed pollution, which is off by default. |
| `turbine_rotor` | GTO replaced the single item, which kept its material in NBT, with one rotor item per material. Kept GregTech Modern 8's item: coated rotors did not need the split. |
| Added by upstream after 1.7.0 and absent from GTO: spoolers, welders, wireless chargers, monitors, spoilage, hydraulic armour, the Rotary Hearth Furnace, the equipment foundry, pipe casting molds, the wireless transmitter cover, composite and smart filters | Keep them. |
| Armour: GTO reworked its fixed nano and quark suites into four graded sets with `advanced_*` pieces (`b4d2cb0b`). GregTech Modern 8 replaced those suites with modular armour (`nano_fiber_*`, `quark_matter_*`) that takes battery, jetpack, speed, night-vision and shield modules. | Keep GregTech Modern 8's modular armour, like the other upstream additions, and do not port the rework. Hydraulic, Nano-Fiber and Quark-Matter get GTO's grade I, II and III protection without needing power, and GTO's cleansing, regeneration and mechanical assist become modules (`36df6ed4`). A live client check installed the regeneration and mechanical assist modules on a Nano-Fiber chestplate in the Equipment Foundry, and the worn piece kept them; its tooltip shows grade II's stats. There is no LuV or UV set like GTO's grade IV. |

### 2. Mechanics

The highest priority. Port each mechanic only after checking that GTO changed it on purpose, and verify it with a GameTest and the parity dump.

Done on `26.1.2-gto`:
- Dual input and output hatches from LV, buffers up to MAX and laser hatches at MAX, with GTO's dual hatch, buffer and uncapped fluid hatch sizes (`8f1ff615`, from `5831b433` and `0657713f`). GTO's slower auto-output (every 20 ticks instead of 5) is a performance change, so it is the `autoIOInterval` option instead, which defaults to GregTech Modern 8's 5 (`4eea0101`). It covers machines with auto-output, buses, hatches, tank valves, coke oven hatches, steam miners and steam boilers; GTOCore or a pack can set it to 20.
- The Machine Control Hatch (`fb3bea58`, from `ad398673`). Its recipe is in GTOCore. Unlike GTO, it leaves the multiblock alone while redstone mode is off.
- Item ID, NBT and durability filters and the fluid ID filter (`91793111`, from `f5e4176d`). Items keep data components instead of NBT in 26.1, so the NBT filter matches component data written as SNBT. GTO gives them no recipes.
- The Advanced Machine Controller cover (`96d0c56a`, from `3407ed8e`). GTO restarts machines after GTOCore's power-loss shutdown rule; GregTech Modern 8 already suspends multiblocks after five power failures, so the cover hooks into that instead. Its recipe is in GTOCore. A GameTest cuts a real multiblock's power and checks the restart (`e8574f8a`).
- The per-hatch recipe handling switch on item buses and fluid hatches, and the Recipe Handler Control cover with its recipe (`7d7a625b`, from `eb2478c9`). GTO skips inactive handlers in its own recipe handler unit; here the item and fluid handlers go inert.
- The overclock count limit on electric multiblocks, 0 to 30 (`80199048`, from `eb2478c9`). It caps overclocks before parallels are derived, as in GTO. A side button sets it instead of GTO's number field.
- The MV to IV chainsaws are already in GregTech Modern 8; the parity dump finds the same items in both.
- ULV Super Chest and Tank, and GTO's power-of-two capacities for Super and Quantum storage (`fec145ef`, from `7ef4c0bc` and `5750bf14`). The ULV recipes are in GTOCore. GTO's insertable storage upgrades (`45db136a`) are not ported: GTO removed them again in `6096e891`.
- Drawer-style interaction for Super and Quantum storage, behind the `superStorageInteraction` option, which defaults to GregTech's own (`175ec68b`). Holding the attack button keeps extracting, checked in a live client.
- Filled Super Chest and Tank items take in what they are right-clicked with in an inventory, including container items such as shulker boxes and buckets (`1cbf4a7d`).
- Coated turbine rotors and the `MAGICAL` material flag (`b01b7991`, from `bf08e387`, `d4e31305`, `4ee855cf` and `b9fa1571`). The coating recipes and the magical materials are in core. Magical coatings take Efficiency, Power, Unbreaking and Mending, and every large turbine repairs Mending rotors with fluids tagged `c:experience`, as GTOCore's turbines do with XP juice. JEI tells coated rotors apart by body material only.
- Nano Saber I to IV at MV, EV, LuV and UV, and 16 A charging for items that allow it (`a262f584`, from `3a6ba023`). The saber damage and energy options are removed, as in GTO. Grade I keeps GregTech's recipe; II to IV come from GTOCore. The tooltip is shorter than GTO's, which uses the armour rework's helpers.
- The infinite spray can (`4275e298`, from `2a8af155`). It paints one block at a time and cycles colours on sneak-scroll. GregTech Modern 8 has no can-shake sound, so changing colour is silent. Its recipe is in GTOCore. A live client test found its palette crashing and infinitely charged items reading as empty; both are fixed (`00b578a9`).

- The anti-clog switch on multi-slot item input buses, dual hatches and single-block machines (`ef02192d`, from `c3be443b`). While on, an item occupies at most one input slot. It is off by default, as in GTO. Multi-tank fluid inputs already hold one fluid per tank in GregTech Modern 8, which is GTO's default, so they have no switch. ME buses have none either.
- The recipe lock on multiblocks and electric single-block machines (`b24d7201`, from `66fd17b3` and `d3534701`). It holds the recipe running when it is switched on, or else the next one found. As in GTO, machines without real recipes, miners, drills, the cleanroom and the research station have none.
- The crate sort button (`74a86ebd`, from `d3534701`).
- Multiblock overflow voiding (`d3534701`) is already in GregTech Modern 8 as the voiding mode button. GTO's side output panel from the same commit sets the output face from the screen, which GregTech Modern 8 does with a wrench; it is the side overview in step 4.
- A live client test found every machine item named by a raw `item.gtceu.*` key, a 26.1 port bug; fixed in `493284b7`.

- Least-loss energy routing (`6d8de1f4`, from `be6fd3dc`): energy reaches each receiver by the route with the least cable loss, then the fewest cables. The rest of that commit is already GregTech Modern 8 behaviour (over-voltage clamping and heat, 40 heat per extra amp, lossless wire loss) or GTO's own energy API and tooltips. GTO's round-robin start point for energy and fluid nets (`8fd14b2b`) is not ported, by decision: nets keep feeding the nearest receivers first.
- The `dualChamberPressurizationMode` option (`c5f936cc`, from `64c54f59`). The default, 1, is GregTech Modern 8's rule; GTOCore uses 1 on easy and normal and 3 on expert, so the pack's core sets it.
- Not from GTO: the `recipeDurationMultiplier` and `generatorDurationMultiplier` options (`3a9582cc`), both 1 by default. The first scales every recipe in GregTech machines, including steam, primitive, multiblock and research recipes; the second scales generator and boiler fuel, and with it the energy or steam per unit of fuel. They apply when a machine starts a recipe, before overclocking, and the recipe viewer shows the scaled time (in a live client, an HV centrifuge recipe read 16 s at 1 and 32 s at 2, with its total EU doubled). GregTech Modern 8, GTO and GTOCore have no such option.
- Not ported, by decision: the multiblock energy reserve (`7f49130b`), which moves a GTOCore buffer into GT and draws from hatches less often. In GregTech Modern 8 it brings no speed gain, while it empties hatches up to 10 ticks early and loses its buffer when the controller is broken. The 256, 1,024 and 4,096 A laser hatches are already in GregTech Modern 8.

- Forming error messages (`33403902`, from `a1932ad5`). A multiblock that is not formed when its chunk loads tells its owner's team where it is. Members who are offline get the message when they join. Placing a controller sends nothing. The `sendMultiblockErrorMessages` option turns this off. GTO's pattern error wording does not apply, because GregTech Modern 8 rewrote pattern errors. GTOCore's in-world highlight and client command are not ported.
- Tiered cleanrooms (`4112c302`, from `3f0bae10`): a sterile cleanroom also runs plain cleanroom recipes. The match compares tiers. GregTech Modern 8's `CleanroomType` API and recipe data stay as they are.
- Not from GTO: ore vein search by real extent (`b376bcdc`). Every chunk searches as far as the largest vein in any dimension, and a dike is much narrower than its cluster size. The Ancient World leyline had widened the search from 3 to 10 chunks everywhere. `SpaceProgressionTest` keeps the search size at 64 blocks or less.
- Not from GTO: a fixed item order in material tags. `TagPrefix` kept the items it takes from other mods in a hash set of suppliers, so the first Concrete in the tag could change on a restart or datapack reload. [Wildcard patterns](../core-ae.md) use the first item and then asked for another block.
- Not needed: the maintenance hatch retry fix (`36384778`, GTO #33). GregTech Modern 8's recipe logic keeps retrying every five ticks, so a fixed hatch restarts recipes anyway. A GameTest covers this (`ee1c4622`).
- Filter covers on output buses and hatches start in extract mode (`298697aa`, from `da69c5d3`), so they filter auto-output. GregTech Modern 8 started them in insert mode with flow disabled, which stopped the part outputting at all. GTO's armour HUD offset and owner-change hook from the same commit are not ported.
- The machine memory card copies an input bus's distinct mode (`aae98980`, from `a93e1b63`). GTO copies it, and its own bus priority, with a data stick through an annotation framework; GregTech Modern 8's memory card already copies machine settings.
- Recipe logic needs nothing: `03d53193`, `907764cb`, `252380e4` and `59984d6d` rework GTO's recipe, condition and research internals without changing play, and GregTech Modern 8 already shows idle reasons. `8a3b9eb3` removes a generator overclock path that only GTO had.
- Computation needs nothing yet: `6740854a` restructures GTO's CWU code with the same costs, and `dc3f6a3d` fixes GTO's own CWU extension. Its switch from int to long CWU matters only if GTOCore needs more than 2³¹ CWU/t; revisit that with the core.
- Turbines are done: the coated rotor port already has GTO's 4× coating durability (`2ad97de1`) and the total efficiency and power tooltip with its formula (`345fa111`).
- An enchanted book slot on miners, steam miners and Large Miners (`8fe08a68`, from `49eb2549` and `896fbeef`). Fortune above the miner's own goes on its pickaxe, Efficiency mines faster, Unbreaking cuts the energy or steam cost, and Silk Touch makes blocks drop themselves. Fortune and Efficiency cost extra in proportion, with GTO's formula, and Efficiency weakens when the supply runs short. GTO rolls Fortune on every drop itself; here it stays with the loot tables, as GregTech Modern 8's miners already work. The Large Miner's crushed ore keeps its Fortune 5 unless the book is higher. Steam miners have the slot beside their output; the others have it among the side buttons. Checked in a live client.
- Mining otherwise needs nothing: GregTech Modern 8 already crushes ore only in the Large Miner (`efd4298b`). GTO's removal of miner pipes and the backfill option (`3c7a1957`) simplifies GTO's code rather than play, so it is not ported.
- Config defaults need nothing: the one default GTO changed, `shouldWeatherOrTerrainExplosion` on, is already GregTech Modern 8's default.
- Removed systems: GTO deleted the `/share_prospection_data` client command (`b5b1dff2`); GregTech Modern 8 keeps it, since the removal changes no play. GTO moved the bedrock fluid veins into GTOCore (`c22426989`); the core port should replace GregTech Modern 8's default veins rather than add to them.
- GTO's tool setting key (`dbf251f2`), where J adjusts a tool setting such as the mining area and Shift+J picks the setting, is ported in step 4. The rest of that commit is a declarative rewrite of the tool code with the same tool stats.
- Not ported: the modular structure rework (`b6d23b8e`). It is an internal rewrite of GTO's machine builders, patterns and circuit slot, and GregTech Modern 8 has its own pattern system. Its muffler lines only drop preview shapes; no muffler behaviour changes.

Deferred: GTO's storage reskins (`817abd45`, `e77ba003`) are cosmetic and need renderer work checked in a live client; they belong in step 5.

The pack fork supplies its own [filters, covers, controls, spray can and nano sabers](../../mods/gregtech-modern/tools/gto-sprites.mjs). Its [notice](../../mods/gregtech-modern/NOTICE-GTO.md) credits the gameplay port and describes how to regenerate the 22 textures, including the neutral surface for machine lighting.

[MachineLight](../../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/client/renderer/MachineLight.java) supplies the assembly beams, fusion rings and Core's [machine effects](../rendering.md#machine-effects). It selects the draw format from the same shader state as GregTech's bloom pass. With Iris shaders active, the renderer supplies a complete textured entity vertex and retains the configured beam color. The main pass advances the ring fade once, even when a second pass draws bloom.

| Area | GTO behavior | GTO commits |
| --- | --- | --- |
| Recipe logic | Reworked recipe conditions, research and ingredients; overclocking without the generator path; ordered Assembly Line inputs; `euMultiplier` and `operationTime`; no maximum chance | `03d53193`, `907764cb`, `252380e4`, `8a3b9eb3`, `59984d6d` |
| Hatches and buses | Recipe processing control and overclock limits per hatch, input limits on buses and single-block machines, dual input and output hatches, buffers, the control hatch, recipe locking and overflow voiding | `eb2478c9`, `c3be443b`, `ad398673`, `66fd17b3`, `d3534701` |
| Energy | Cable loss and shortest-route energy nets, rounded cable amperage, internal energy storage in powered multiblocks, the dual-hatch boost (`dualChamberPressurizationMode`), 256, 1,024 and 4,096 A laser hatches at MAX tier | `be6fd3dc`, `3407ed8e`, `7f49130b`, `64c54f59` |
| Multiblocks | Sub-structures and modules, forming error messages, cleanroom tiers, a maintenance hatch that retries recipes as soon as it is fixed, muffler outputs tied to the recipe | `b6d23b8e`, `a1932ad5`, `3f0bae10`, `36384778` |
| Computation | Reworked CWU handling | `6740854a`, `dc3f6a3d` |
| Turbines | Coated rotors, the mana rotor mechanic, rotor holder tooltips | `bf08e387`, `d4e31305`, `345fa111` |
| Storage | Reworked Super and Quantum Chests and Tanks with drawer-style interaction, upgrades and interaction modes; ULV tiers | `7ef4c0bc`, `45db136a`, `5750bf14` |
| Covers and filters | Advanced machine controller cover; recipe handler control cover; item ID, NBT and durability filters; fluid ID filter; filters working on output buses; side output settings | `3407ed8e`, `da69c5d3`, `d3534701` |
| Tools and armour | Declarative tool system, chainsaws from MV to IV, Nano Saber I to IV, reworked nano and quark armour, 16 A charging, jetpack hover toggle, infinite spray can, data stick settings | `dbf251f2`, `77298573`, `3a6ba023`, `b4d2cb0b`, `a93e1b63` |
| Mining | Enchantment slots on miners; crushing post-processing only on the Large Miner; no miner pipes | `896fbeef`, `efd4298b`, `3c7a1957` |
| Removed systems | Prospection data sharing. Bedrock fluid veins moved to GTOCore. Pollution is in step 1. | `b5b1dff2`, `c22426989` |
| Config defaults | Defaults GTO changed on purpose. Upstream's changed defaults stay. | From the dump |

The commit hashes point to where to read GTO's behavior. Search the history for each area as its work starts.

### 3. Hooks for the GTOCEuM core

Add the extension points the core port needs, such as recipe modifiers, recipe handler search, machine traits and multiblock part hooks, as the core's systems are ported. Keep them small and documented, and do not recreate GTO's API names.

- `SteamParallelMultiblockMachine.createSteamEnergy` lets a steam multiblock run on another steam, at another rate. Core's large steam hatches use it: without it, a machine with a high-pressure or supercritical hatch does not form.

### 4. Screens (done)

The step 2 controls need no new screens: the switches are buttons on the machine screens, and covers and filters already have ModularUI screens in GregTech Modern 8. GTO's convenience views are ported as below. Each was checked in a live client, and all GameTests passed (241 at the time).
- Tick time in Jade (`bfd5de74`, from `d9b2f394` and `45dc7347`): the average per game tick over the last 100 ticks, and the slowest tick with Shift. Machines are timed only while looked at. GTO times about sixty call sites and lists them on Shift; here a machine's whole tick, with its traits and covers, is timed in one place. Pipes and the asynchronous structure check are not timed.
- Part positions in the world (`1478473d`, from `c3691a08`): a button on a multiblock controller's screen boxes, for 30 seconds, the blocks a part can replace in green and the placed parts in blue. GTO also lists them in its structure preview.
- The tool setting key (`161a407e`, from `dbf251f2`): J cycles the held tool's setting, the mining area of area tools or the wrench mode, and Shift+J picks the setting. The tooltip names the key. It replaces GregTech Modern 8's mining area key, which had no effect.
- The side overview (`0033f953`, from `d3534701`): a panel on machines with outputs shows the six sides as seen from the front, with their covers and item and fluid outputs. Left-click sets the item output, right-click the fluid output, and a cover opens its screen.
- Run diagnostics (`a394ebe8`, from `9e4152e4`): a button on machines with recipes and on multiblocks lists why the machine is not running, such as an unformed structure, a pause, a waiting or failed recipe, maintenance, and blocked mufflers or rotor holders. GTO classifies each recipe check itself; here the reasons come from what GregTech already records. This button and the side overview sit in the left column, which has room.
- Machine flowcharts (`f056df85`, from `adff5f6b`): a multiblock's screen opens a panel laid out as inputs, controller and outputs, with each part's contents, the energy parts' stored EU and the controller's diagnosis. GTO draws a pannable, zoomable chart with per-recipe checks on its own UI framework; this one is a ModularUI panel.
- The structure preview's free camera (`e2ac7e8e`, from `b587e75d`): the movement keys fly the multiblock preview's view, in the recipe viewer and the terminal, with jump and sneak for up and down and sprint for speed. GregTech Modern 8's preview already turns, pans, zooms, picks layers, flips, sets slice counts, picks the block for each position and projects into the world.
- Not ported: GTO's build panel (`f7d7a958`, `51227826`) and its preview screen. They sit on GTO's replacement structure system. GregTech Modern 8's terminal already builds a structure from the inventory and a linked ME network with the blocks chosen in its preview.

### 5. Visuals and performance

Performance was profiled with the manual-only `Benchmark` GameTest batch (`e5a9c9e6`) under Java Flight Recorder. It runs 300 powered LV machines on cable and item pipe lines, with a fifth of them idle, 16 lone controllers and six running Large Chemical Reactors for 12,000 ticks. Structure checks and recipe search barely show: GregTech Modern 8 checks a structure only when a block in it changes, and idle machines search only when their inputs change. GTO's work on its own structure, recipe and tick systems does not apply.

Done, without changing behaviour. GregTech's machine ticking fell by about 18% in the benchmark:
- Item and energy nets keep their routes when only the contents at a route's end change (`f1cb49a4`). Every item entering a chest at the end of a pipe made each source on the net walk it again.
- Capability lookups on machines start from the cached trait lists instead of streaming every trait, and auto-output rechecks its neighbour only on the ticks it outputs (`f35d3d02`).
- A running recipe's per-tick contents are rolled once, not copied every tick, unless they are ranged (`5b8be0d5`).

Capability invalidation and caching, not from GTO:
- GregTech Modern 8 never invalidated its capabilities, so a `BlockCapabilityCache` held by another mod, such as an AE2 bus, kept the old output side, cover or shutter state until the chunk reloaded. GregTech now invalidates when a cover is placed or removed, a shutter opens or closes, a machine turns, an output side changes, input from the output side is toggled, and pipe connections or blocked sides change (`3c648519`). Filter covers are read on each transfer, so filter edits need no invalidation. Item pipe and cable handlers exist before their net forms and follow the pipe's current net. Other mods' caches on GregTech blocks see these invalidations.
- With that in place, GregTech caches the neighbours it transfers to on most ticks: item and energy route ends and their covers, auto-output sides, the sides buses and hatches push to or pull from, and the sides energy containers output to (`3d537730`). Server thread samples in the benchmark fell from 1,046 to 901, and capability lookups from 196 to 34. Laser and optical pipe handlers still appear only once their net forms; GregTech does not cache them.
- GTO's slower auto-output is the `autoIOInterval` option, noted in step 2. With the caches, setting it to 20 cuts the benchmark's auto-output samples from 160 to 107 but its server thread only from 901 to 881, as each cycle then moves more.

Datapack reload, not from GTO: `/reload` failed with "Trying to access unbound tag `c:acidic_osmium_solution`". In 26.1 a reload binds the tags it loads only after the recipe manager has applied its recipes, and GregTech's `c:<fluid>` tags are new on each reload, so they are unbound until then. GregTech regenerated its child recipes, such as the distillery recipes made from distillation tower ones, and filled its recipe lookups at the end of `RecipeManager.apply`, which reads tag contents. It now does that when the server finalizes the recipes, after binding the tags, on the first load and on every reload (`fa8ab8ef`). `DatapackReloadTest` reloads and checks a regenerated distillery recipe and the distillation tower lookup. A reload also generated GregTech's recipes and loot tables into its dynamic pack on top of the previous load's files. That logged every loot table as a duplicate and kept recipes removed since the previous load. Each load now starts from an empty pack (`a99e2a62`), and the test checks that a file from the previous load is gone.

Lenses without a gem, for GTO: `GENERATE_LENS` no longer requires a gem (`00991412`). GregTech's lathe lens recipes still skip materials without one, and GTO makes lenses from three gem-less glasses with its own recipes. Before, those materials logged a missing-property warning at every start.

Not ported: GTO's own tick scheduler (`97986473`, `34237414`), its structure memory and loading work (`9395cd84`, `85074828`, `35f2d398`), its recipe handler rewrite (`7a3454bc`, `cdaf49f5`) and its AE2-keyed material maps (`bf574e3b`) belong to systems GregTech Modern 8 replaced or lacks. Its binary components on the wire (`48bac095`) are already how 26.1 sends components. Its front-only energy output (`a0d48f52`) is not ported, by decision: GregTech Modern 8 looks up neighbours only on the sides that output, so it saves nothing, and it would stop machines without a front, and other mods' containers, outputting from their other sides.

Visuals:
- The Assembly Line beam colour is already GregTech Modern 8's `assemblyLineLaser` client option, with GTO's default.
- Recorded for later, by decision:
  - GTO's machine particle rings (`35f2d398`), drawn by its own shader renderer. They would be new effects written for 26.1's render pipelines.
  - Its UI colour schemes and texture packs (`591114ed`), made for its own UI framework. In GregTech Modern 8 a resource pack can override GregTech's ModularUI themes (`assets/<ns>/themes.json` and `themes/*.json`, over the themes in `GTGuiTheme`), without an in-game picker; GTO's Midnight and Condenser schemes would need rewriting as such themes. Untested.
  - The storage reskins (`817abd45`, `e77ba003`): a Casing Appearance tab on Super and Quantum Chests and Tanks and the creative chest and tank, whose ghost slot makes the casing use a chosen block's texture. They need a trait, a renderer and model work.

## Verification

Core's `gto_optical_grid` test exercises the fork's Network Switch with six bridged Stellar arrays and four switches. Each HPCA renews its computation budget on its own block tick. A switch must query its providers again after an empty request because another consumer can see fresh allocations later in the same server tick. The test also disconnects and restores power to one upstream switch.

- **GameTests:** `runGameTestServer` keeps passing (249 at `00991412`). Add a test for each mechanic in step 2.
- **Parity:** every remaining GTO-class difference in the report is listed here with its reason.
- **Pack:** `scripts/stage-pack.ps1 -BuildLocalMods` builds the branch, then the pack smoke test runs. [Pack smoke test](../../README.md#pack-smoke-test) It passed after step 2, with the GregTech jar from `8fe08a68`, and again with the jar from `fa8ab8ef`, including a datapack reload (`-Ppack_smoke_reload=true`).

## Licenses

The GTO edition uses LGPLv3, the same as upstream, and its README applies that license to the whole project. Ported code keeps LGPLv3 and credits the GTO edition in the fork's README.

The pack branch uses original LGPLv3 artwork for its additional GregTech items and controls. The [upstream contribution policy](../../mods/gregtech-modern/AI_POLICY.md) excludes AI-generated media from upstream submissions.
