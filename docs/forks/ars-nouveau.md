# Ars Nouveau

`mods/ars-nouveau` is Ars Nouveau 5.4.1 for Minecraft 26.1.2, with the gameplay of GregTech Odyssey's (GTO) edition. The pack uses the branch `26.1.2-gto`. The branch `26.1.2` is the plain port.

The rules are those of the [GregTech fork](gregtech-modern.md#rules): 5.4.1 stays as it is unless GTO changed something on purpose. GTO branched off at 4.12.7 (`2c74064b`). GTO's private libraries, old Ars Énergistique IDs and old worlds are left out. [Core](../core/magic.md) has the machines and recipes that use Source.

## Taken from GTO

| Area | What |
| --- | --- |
| Sourcelinks | A growing crop or a birth feeds the nearest Agronomic or Vitalic Sourcelink with room. Volcanic ones burn every 80 ticks with the same yield per fuel. |
| Source | 64-bit amounts. A transfer takes from the sender first and refunds what is left. A splitter divides its rate among its outputs. Warpers lose Source over distance, as the guidebook says. In 5.4.1 they never do. |
| Large Source Jar | 3×3×3 blocks with 1,080,000 Source per layer. Stacked layers share and fill from the bottom. A column counts as one jar and gives one layer's capacity per transfer. Breaking the middle keeps the Source by height. Core's [Laureril jars](../core/magic.md#larger-pools-and-jars) extend it. |
| Consumers | Machines look for jars first, and count a stacked column or an ME network once. Imbuement chambers can also be linked. |
| Scribe's Table | Takes from inventories first, then from an ME network nearby |
| Turrets | The Break spell drops equal items as one stack. The fake player's hands and inventory are emptied after Place Block, Exchange, Interact, Cut and Break, so the next spell cannot use or copy the items. |
| Remote Interact | Screens stay open on loaded targets in the same dimension, however far away. The client gets a temporary copy of the chunk. |
| Portals | Without a stored direction, travelers keep theirs. Riders are not teleported. |
| Tags | Axe, pickaxe and machine tags. Golems take `c:budding_blocks`. |
| ME Source | Storage and portable cells, a creative cell, the ME jar, converters to energy, buses, interfaces, and P2P tunnels for Source and spells |

- **ME values:** 16 AE per Source and a tunnel buffer of 1,000, set in `ars_nouveau-ae2.toml`. The mod also runs without AE2.
- **Ritual of Flight** is as in 5.4.1. GTO removed it once and brought it back. Its effect ends with milk, because it is an attribute here.
- **Left out:** GTO's changes to mana sync and particles, which only made its version faster and had side effects.

## The fork's own changes

- **Paths** of Starbuncles and Amethyst Golems use the game's own navigation. Upstream's code comes from MineColonies, whose GPL [does not go with core](../LICENSING.md#adding-a-file). Trips take about as long. Summons use roads, vines and drops of three blocks now, and a closed fence gate is a wall. The plain branch still has the old code.
- **Guidebook search** has the Chinese, Japanese and Korean fields of 5.14.0, and Just Enough Characters adds Pinyin. The index is rebuilt after a reload. The JAR must merge Lucene's service files, or the index does not open.
- **Chinese texts** are complete. We wrote those that 5.4.1 lacks, because newer versions reserve all rights to their translations. Do not copy texts from them or from I18nUpdateMod.
- **Recipes** are plain JSON in the resources. Machine recipes use item templates, because they load before item components exist.

## Asset terms

The art is that of 5.4.1 at `9f77918`. [The next commit](https://github.com/baileyholl/Ars-Nouveau/commit/ef7814a40f5992c99520b9e0733f5742f3aae739) reserved all rights to it, and [a later one](https://github.com/baileyholl/Ars-Nouveau/commit/838e8ed19cd3a0429df0bf5260e6d3649be5811b) took back the LGPL for the code. **Take nothing from newer versions**, apart from facts such as which fields the search has.

The fork is LGPL-3.0. Its [notice](../../mods/ars-nouveau/NOTICE.md) lists code of other projects. These parts were drawn for it:

- two masks for the colors of spawn eggs,
- the large jar, by [`tools/large-source-jar.mjs`](../../mods/ars-nouveau/tools/large-source-jar.mjs),
- the 17 textures of the ME devices. Cable parts use AE2's own models by ID.

## Tests

In `mods/ars-nouveau`, `.\gradlew.bat runGameTestServer` sends summons through 20 courses and Source between Warpers 30, 80 and 130 blocks apart. In the pack, `verify-pack` checks cells, jars, converters, buses and tunnels with a powered ME drive.
