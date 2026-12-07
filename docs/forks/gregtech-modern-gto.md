# GregTech Modern GTO Edition port plan

Rebuild the gameplay of GregTech Modern GTO Edition on the `26.1.2-gto` branch of `mods/gregtech-modern`, which starts from `26.1.2` at `216c8ca6`. Gameplay must match the GTO edition that GregTech Odyssey ships. The architecture and the implementation are free to differ: the work is written against GregTech Modern 8, not replayed from GTO's 581 commits. [GregTech Modern port](gregtech-modern.md)

## References

| Reference | Use |
| --- | --- |
| GTO edition 26.10.70 at `da69c5d3` | Behavior reference. GregTech Odyssey 0.6.0-dev21 pins this build (pack commit `2f00258`). [Source](https://github.com/GregTech-Odyssey/GregTech-Modern/tree/da69c5d36) |
| GTO edition 26.11.29, `gto` head at `8b8b8acd` | Later fixes and features. GTOCore-Main pins it. Take changes made after 26.10.70 only when the GTOCEuM core needs them. |
| Upstream 1.7.0 at `5c18ed93` | GTO's branch point. Diff against it to separate GTO's changes from upstream's. |
| `26.1.2` at `216c8ca6` | Base: upstream 8.0.0 ported to 26.1.2. |

## Approach

- **Port behavior, not code.** Each GTO change is written against GregTech Modern 8's systems: ModularUI, GregTech's own sync and save code, Registrate 26.1 and GregTech's recipe lookup. GTO code is copied only where it fits as is. Copied code keeps LGPLv3 and credits the GTO edition.
- **Check parity with data.** A dump tool exports the same data from the reference and from `26.1.2-gto`. Every difference is a port item, an accepted difference listed in this file, or a bug.
- **Split the work with the GTOCEuM core.** GregTech keeps what GTO changed inside GregTech. Content GTOCore owns stays with the core port. GregTech adds the hooks the core needs, designed from what the core does rather than from GTO's API. 384 of the 643 GregTech classes GTOCore-Main imports do not exist in GregTech Modern 8.
- **One feature per commit or short series** on `26.1.2-gto`, using Conventional Commits. Rebase the branch onto `26.1.2` when the base moves.

## Dependencies

None of GTO's libraries is ported. Each is replaced or dropped.

| GTO dependency | Use in the GTO edition | Plan |
| --- | --- | --- |
| LDLib 1, GTO's `uipro` and `uiwidgets`, Taffy | Every screen | ModularUI. Rebuild the controls that carry gameplay first and the convenience views after. |
| DataSyncLib (LGPLv3) | Sync and saving, 198 files | GregTech Modern 8's own sync and save code. |
| `com.gto.registrate` | Bundled copy of Registrate | Registrate `MC26.1-1.5.7`, already used. |
| GTOUtils (PolyForm Noncommercial) | Tick scheduler, `LoadedChunks`, `LevelStore` | Not needed for gameplay. Profile first and write our own code if needed. |
| GTORenders (PolyForm Noncommercial) | Ring and particle effects | Cosmetic. Our own effects later, on 26.1's render pipelines. |
| FastCollection, RecipeSearch | Collections and recipe lookup | No license, so they cannot be used. Use fastutil and GregTech Modern 8's lookup. |
| Duplicationless | `RegistryEntry` helper | Not needed. |
| AE2 keys as GregTech container storage | Internal inventories | Keep GregTech Modern 8's handlers. AE2 access uses the existing AE2 integration. |
| EMI pages | Recipe and multiblock views | JEI, which the pack uses. Add JEI equivalents of GTO's EMI features where they matter. |

## Port order

### 0. Setup and parity dump

Add a dump that writes these as sorted JSON:
- registries: blocks, items, machines with tier, amperage and slot counts, covers;
- materials, with flags and properties;
- recipes, by ID, with inputs, outputs, EU/t, duration, chances and conditions;
- tags and config defaults.

Run it on `26.1.2-gto` and on a 1.20.1 server that has the 26.10.70 jar and only the libraries it needs, without GTOCore. Commit the reference dump under `local/` and a script that diffs the two.

### 1. Content set and IDs

| Group | Plan |
| --- | --- |
| Removed by GTO and re-added by GTOCore: 21 GCYM large machines, the Alloy Blast Smelter, Mega Blast Furnace, Mega Vacuum Freezer, parallel hatches and ME parts | Keep them in GregTech until the core port has its own versions. Then a GregTech option skips registering them. Which side owns them is the core port's decision. |
| Removed by GTO with no replacement: energy converters, passthrough hatches, ducts, long-distance pipelines | Remove them and their recipes. |
| `turbine_rotor` | GTO replaced the single item, which kept its material in NBT, with one rotor item per material. Do the same. |
| Added by upstream after 1.7.0 and absent from GTO: spoolers, welders, wireless chargers, monitors, spoilage, hydraulic armour, the Rotary Hearth Furnace, the equipment foundry, pipe casting molds, the wireless transmitter cover, composite and smart filters | Hide them and remove their recipes, unless the core port uses them. Turn spoilage off by default. |
| Armour IDs: GTO kept `nanomuscle_*` and `quarktech_*`; GregTech Modern 8 renamed them `nano_fiber_*` and `quark_matter_*` | Keep the GregTech Modern 8 IDs and add the mapping to the conversion tables. Add GTO's `advanced_*` pieces as new items. |

### 2. Mechanics

The highest priority. Verify each mechanic with a GameTest and the parity dump.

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
| Removed systems | Pollution and environmental hazards, prospection data sharing. Bedrock fluid veins moved to GTOCore. | `c49d9ac2`, `b5b1dff2`, `c22426989` |
| Config defaults | Match the reference, for example `shouldWeatherOrTerrainExplosion = true` | From the dump |

The commit hashes point to where to read GTO's behavior. Search the history for each area as its work starts.

### 3. Hooks for the GTOCEuM core

Add the extension points the core port needs, such as recipe modifiers, recipe handler search, machine traits and multiblock part hooks, as the core's systems are ported. Keep them small and documented, and do not recreate GTO's API names.

### 4. Screens

Build the ModularUI screens for the controls from step 2: hatch and bus settings, cover settings, storage modes and the maintenance hatch. Then add GTO's convenience views:
- machine flowcharts;
- the side overview;
- highlighting a multiblock's parts in the world;
- the structure preview with a free camera and the build panel;
- run diagnostics;
- tick time in Jade.

### 5. Visuals and performance

These come last. Visuals: the Assembly Line beam colour (`assemblyLineLaser`), machine particles and GTO's colour schemes. Optimize only what profiling shows is slow: ticking, structure checks and recipe search.

## Verification

- **GameTests:** `runGameTestServer` keeps passing. Add a test for each mechanic in step 2.
- **Parity:** the dump diff is empty, apart from the accepted differences listed here.
- **Pack:** `scripts/stage-pack.ps1 -BuildLocalMods` builds the branch, then the pack smoke test runs. [Pack smoke test](../../README.md#pack-smoke-test)

## Licenses

The GTO edition uses LGPLv3, the same as upstream, and its README applies that license to the whole project. Ported code keeps LGPLv3 and credits the GTO edition in the fork's README.

GTO added 52 textures between `5c18ed93` and `da69c5d3`. GregTech Odyssey's pack README licenses the pack's own textures under CC BY-NC-SA 4.0. Ask GTO which terms apply to these textures before shipping them, and list them with their source.
