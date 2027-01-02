# GregTech Modern

`mods/gregtech-modern` is GregTech Modern 8.0.0 for Minecraft 26.1.2, with the gameplay of GregTech Odyssey's (GTO) edition.

| Branch | Contents |
| --- | --- |
| `26.1.2` | Upstream's `1.21` at `d49b4309`, ported to 26.1.2 and NeoForge |
| `26.1.2-gto` | The same with GTO's gameplay and the hooks for core. The pack uses this one. |

## Rules

- **GregTech Modern 8 stays as it is** unless GTO changed something on purpose for gameplay. GTO branched off at 1.7.0 (`5c18ed93`), so read the commit behind each difference. Side effects of refactors, clashing recipe IDs and slips do not count. Upstream's changes since 1.7.0 stay.
- **Port behavior, not code.** Write it with GregTech Modern 8's machines, ModularUI, sync and recipe lookup. Copy GTO's code only where it fits. It is LGPL-3.0 and needs a credit in the [notice](../../mods/gregtech-modern/NOTICE.md).
- **GregTech holds what GTO changed inside GregTech.** GTOCore's content goes into core. The fork gets small hooks for what core needs.
- **None of GTO's libraries is used.** ModularUI replaces LDLib and its widgets, GregTech's own sync replaces DataSyncLib, JEI replaces EMI. GTOUtils and GTORenders are not needed, and FastCollection and RecipeSearch have no license.
- **Compare with data.** The [parity tools](../../scripts/parity/README.md) dump the recipes, items, machines and materials of upstream 1.7.0, GTO's edition and the fork, and sort each difference by who made it.

## What 26.1 changed

- **Bloom** draws its own meshes of the glowing faces, collected while sections compile in vanilla or Sodium, because 26.1 has a fixed set of chunk layers. The option `client.bloom.safe_mode` is gone. Bloom is off while a shader pack is on, as before.
- With Sodium, glowing faces keep their transparent texels, so bordered lamps glow more. That was so before.
- `neighborChanged` no longer gets the neighbor's position. `NeighborUpdateSource` records it, so pipes check only that side.
- Saved data is in `data/gtceu/<name>.dat` of each dimension.
- Item and fluid ports use NeoForge's [transactional transfers](../PORTING.md#moving-items-and-fluids). Sided ports enforce the machine's input and output rules. Recipes use the machine's own storage. A stocking bus or hatch draws from the live ME network at recipe execution.
- FE ports use NeoForge's `EnergyHandler`. Machines and cables keep their EU voltages and amperages. Item charging transfers whole EU at the [configured rate](../pack/configuration.md#energy-conversion). A cable pays for whole packets, and the receiver's adapter carries any leftover FE into the next transfer.
- Spoilage updates vanilla containers in place. For writable resource handlers it writes the new timestamp or spoilage result back to the slot.
- The circuit tags from UEV to MAX exist but are empty, because 26.1 rejects a recipe with a missing tag. Core fills them.
- 26.1 binds new tags only after the recipes. GregTech therefore makes its derived recipes and fills its lookups when the server finishes loading. Otherwise `/reload` fails with an unbound tag such as `c:acidic_osmium_solution`. Each reload starts from an empty dynamic pack. `DatapackReloadTest` covers this.
- KubeJS 8 has no recipe stages.
- **Integrations:** JEI, Jade, AE2, Curios, KubeJS, CC: Tweaked, Xaero's maps, ModernFix and FTB's mods work. EMI and Embeddium are removed. Create, Sable, JourneyMap, FTB Chunks, Argonauts and Heracles are excluded in `build.gradle`.
- **Connected textures** use the pack's [Fusion renderer](../pack/rendering.md#connected-textures) for casing faces, including the ones that replace machine parts. Fusion processes standard models directly. The fork only sends dynamically selected machine faces to Core. Without the pack renderer the fork displays individual casing faces. Upstream uses ConnectedTexturesMod, whose GPL [does not go with core](../LICENSING.md#adding-a-file).

## Taken from GTO

| Area | What |
| --- | --- |
| Hatches | Dual hatches from LV, buffers up to MAX and laser hatches at MAX, with GTO's sizes. The Machine Control Hatch. A switch per bus or hatch that turns off its recipe use. An anti-clog switch, off by default, that keeps an item to one input slot. The steam hatch holds 128 buckets. |
| Machines | A limit on overclocks, a recipe lock, the crate's sort button. A sterile cleanroom also counts as a plain one. An enchanted book slot on miners. Large turbines repair Mending rotors with experience fluid. |
| Covers and filters | Advanced Machine Controller, Recipe Handler Control, filters by item ID, component data, durability and fluid ID. Filter covers on output buses start in extract mode, so they do not block the output. |
| Storage | ULV Super Chest and Tank, capacities in powers of two, filling from the inventory. Drawer-like use with the option `superStorageInteraction`. |
| Equipment | Nano Saber I to IV, 16 A charging, coated rotors and the `MAGICAL` flag, the infinite spray can. Hydraulic, Nano-Fiber and Quark-Matter sets give 30, 45 and 60 armor and 20, 24 and 28 toughness respectively. All three leave maximum health unchanged. Modular armor supports cleansing, regeneration and mechanical assist modules. |
| Energy | Power takes the route with the least loss, then the fewest cables. The option `dualChamberPressurizationMode`. |
| Removed | Energy converters, passthrough hatches, long-distance pipelines, and pollution with its ducts. Material hazards stay. |
| Messages | A multiblock that is no longer formed when its chunk loads tells the owner's team where it is. `sendMultiblockErrorMessages` turns this off. |
| Screens | Tick time in Jade, part positions in the world, the tool setting key (J, with Shift for which setting), an overview of the six sides, a list of reasons why a machine stands still, a panel with inputs, controller and outputs, a free camera in the structure preview |

GTOCore has the recipes of the Machine Control Hatch, the Advanced Machine Controller, the ULV storage, the coatings, the spray can and sabers II to IV, so they are in core.

These differ from GTO on purpose:

- The Machine Control Hatch leaves its machine alone while redstone mode is off.
- Output every 5 ticks as in GregTech 8 instead of 20. `autoIOInterval` changes it.
- Fortune stays with the loot tables instead of being rolled on every drop. The Large Miner's crushed ore keeps Fortune 5 unless the book is better.
- The memory card copies a bus's distinct mode, as GTO's data stick does.
- GTO's four-fold faster distillery and its changed glass block recipe were accidents, so they are left out.

## Taken from upstream since the base

Of upstream's `1.21` up to `cf314e5c0`:

| Commit | Change |
| --- | --- |
| `aa41a5245` | The ZPM large pipe component is iridium. |
| `2b8ba6f6b`, `d7f5df8f5`, `7af74d1a0` | Machines handle spoilage only while it is on. |
| `d88f86dcc` | HPCA tooltips work without a controller. |
| `ebc90d21c` | A pattern with an empty predicate names its symbol. |
| `504357436` | Empty veins stay marked on the maps. |
| `ea07991b0` | Potions keep their effect through a brewery. |
| `50dc3d38c` | Blast furnace and smoker recipes are made as such. |
| `7da8bc9a5` | Combined energy hatches work past 32 bits. |
| `cf314e5c0` | Demagnetizing recipes have IDs of their own. |

Left out: the KubeJS events and bindings, the EMI fix, Russian texts, the new language files and bloom colors with Sodium.

## The fork's own changes

- **Recipe time:** the options `recipeDurationMultiplier` and `generatorDurationMultiplier`, both 1.
- **Capabilities:** a cover, shutter, turned machine or changed output side now invalidates them, so other mods notice. GregTech caches its own neighbors with this.
- **Speed:** item and energy nets keep their routes when only contents change, and a running recipe does not copy its contents every tick. The manual `Benchmark` GameTests measure 300 machines.
- [ChemistryProvider](../../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/api/addon/ChemistryProvider.java) allows a GT addon to select the chemical recipe groups. GT8 uses its original groups when the provider is absent. Material fluids can supply custom blocks, sprites and flow properties. Potion contents stay on the individual stack.
- The default deposit pack includes the eight base fluid reservoirs. The ore provider replaces the defaults and base air collection recipes together when Mineralogy is installed.
- **Ore veins** are searched by their real size. The widest cluster no longer widens the search everywhere.
- **Material tags** keep a fixed order. [Wildcard patterns](../core/ae2.md#terminals-and-patterns) take the first item.
- **Lenses** need no gem. The recipes for them skip materials without one.
- **Dual hatches** keep their color when a screwdriver turns them, and a spray can stops at a different machine.
- **Energy totals** stop at the largest 64-bit number. A buffer of huge batteries charges until each is full.
- **Network switches** ask again after an empty request, because another consumer can find new computation later in the same tick. `gto_optical_grid` covers this.
- **Hooks for core:** tick rates in mana with `MANAt`, other steams in steam multiblocks (`createSteamEnergy`), miners for other targets than ore (`IMiner`), JEI catalysts per recipe category, `getDisplayEUt()` for Jade, a third tank in the mixer, a second fluid in the chemical bath, and parts that clean their machine beside a cleanroom around it (`setPartProvider`).
- **Art:** [`tools/gto-sprites.mjs`](../../mods/gregtech-modern/tools/gto-sprites.mjs) draws the textures of the added items and buttons. `MachineLight` draws [glowing effects](../pack/rendering.md#shader-compatibility) with and without shaders.

## Not taken from GTO

| What | Why |
| --- | --- |
| Turbine rotors as one item per material, GTO's armor sets | GregTech 8's items do the same. |
| Energy reserve in multiblocks (`7f49130b`) | No faster here, empties hatches early and is lost with the controller |
| Round-robin in energy and fluid nets (`8fd14b2b`), output only at the front (`a0d48f52`) | Would change how existing factories run |
| GTO's scheduler, structure, recipe and computation internals | GregTech 8 has its own. |
| Build panel and preview screen | GregTech 8's terminal builds from the inventory and ME. |
| World accelerator removal (`2db40f17`), the removed prospection command | GregTech 8 keeps both. |
| Stronger furnaces (`eb71b727`), recipes for the filters (`86f5dda8`), clearing filter fields with right-click (`21f8237f`), vein search on the world map (`9dfa935c`) | Not reviewed yet |
| Storage that looks like a chosen block (`817abd45`, `e77ba003`), color schemes (`591114ed`) | Cosmetic. A resource pack can already replace ModularUI's themes. |

## Building and tests

`.\dev.ps1 build-runtime` builds ModularUI and then GregTech. In `mods/gregtech-modern`, these use the ModularUI of the workspace:

```powershell
.\gradlew.bat -I ../../scripts/workspace-maven.init.gradle runGameTestServer
.\gradlew.bat -I ../../scripts/workspace-maven.init.gradle runData
```

`runData` writes `src/generated/resources`. Registrate comes from `maven.gegy.dev`.

Upstream does not accept AI-made media, so nothing of this art can go back there.
