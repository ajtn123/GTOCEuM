# Ore generation and the GTOCore port

The full pack has **182 GregTech veins across 18 dimensions** with default settings.
[GregTech Mineralogy](../../mods/gregtech-mineralogy/README.md) supplies all 182 definitions. It ships the
40 adapted GT8 defaults, 28 layered conversions of native deposits and 114 pack entries. The 28 conversions place the
original blocks so their drops stay available. The GregTech fork mounts its own 40 defaults only when an
addon does not supply them.

The GT grid normally makes one weighted choice per eligible pool every three chunks along each axis.
There are **27 layers in 26 pools**. Moon Cheese and ordinary lunar minerals share a pool so only the
cheese dike can replace Moon sand. The seven pools for converted deposits draw after the existing ones.
Terrain, height and exposure affect how many blocks actually appear. Fresh-world testing is still needed
for the new cluster sizes and densities.

## Mineral catalog

The [specimen catalog](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Specimens.java)
adds 167 mineral entries, 37 varieties or specimen names and one rock, Chert. GT8 gives these 205 materials
stone and deepslate ore blocks, with 105 gem and 100 dust entries. They have no assigned veins or surface
indicators. Iolite is the gem name for Cordierite. Broad families group related names without duplicating
their members as generic ores.

[Minerals](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Minerals.java) defines the two
deposits with dedicated processing. Their original slots, weights, heights, biome filters and densities stay
the same. The miners, vein essences, Botania Orechid and eight meteorite palettes also use the new ore IDs.

| Deposit | Where it occurs | Processing |
| --- | --- | --- |
| Wolframite · 黑钨矿 | Four Scheelite veins in the End, Ceres, Glacio and Mars | A chemical bath converts 12 dust and 4,000 mB hydrochloric acid to 14 tungstic acid dust, three manganese(II) chloride dust and 1,000 mB iron(II) chloride. |
| Phosphorite · 磷块岩 | Five Apatite veins in the Overworld, Barnarda C, Mars, Pluto and Titan | A centrifuge recovers three tricalcium phosphate dust and one calcite dust from four rock dust. The ore multiplier is four. |

Wolframite uses an equal mix of the iron and manganese end members for recipe accounting. Each Scheelite
vein still includes Lithium, and Wolframite keeps Lithium as a byproduct. Its bath no longer produces lithium
chloride. The original lithium tungstate bath remains available. Both industrial compounds retain regular,
small and tiny dusts. Their ore forms are disabled while Mineralogy is installed.

Ore forms of Salt, Rock Salt, Saltpeter and Yellow Limonite display as Halite, Sylvite, Niter and Limonite.
Their product IDs and labels are unchanged. Cooperite and Opal display as 硫铂矿 and 蛋白石. The two renamed
vein essences use the same Cooperite and Niter names as their deposits.

## Finding a vein

Open [veins](../../mods/gregtech-mineralogy/src/main/resources/veins) and choose a dimension. The path below
that root gives the registry ID. For example, [Mars iron](../../mods/gregtech-mineralogy/src/main/resources/veins/mars/iron.json)
is `gregtech_mineralogy:mars/iron` and competes with the other Mars veins. Overworld stone, deepslate,
crystals and titanium each get their own draw. Gradle selects the optional pack using
[resource-paths.json](../../mods/gregtech-mineralogy/gradle/resource-paths.json).
The JSON controls the dimension, layer, weight and biome filter.
Each `ore_vein.gregtech_mineralogy.<path>` translation serves the map, discovery message and recipe viewer.

The [extra gold vein](../../mods/gregtech-mineralogy/src/main/resources/veins/alfheim/botany/extra_gold.json)
only enters the draw in Golden Fields. GregTech samples the biome at Y=0 near the grid point before choosing
the final center for each layer. A vein can extend into another biome.

## Where the 114 came from

[`port-mineralogy`](../../scripts/port/mineralogy.py) writes all 114 files and the
[host lists](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/HostMaterials.java).
The [manifest](../../mods/gregtech-mineralogy/scripts/gtoceum.txt) lists 51 distinct names across 16 layers.
The converter reads [GTOOres.java at the LGPL revision 4c4e354d](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/4c4e354d2287be04f1f9ebe92234f104ac60ba3c/src/main/java/com/gtocore/common/data/GTOOres.java).
It expands 50 of the 51 source definitions into 113 entries. The remaining entry, Moon Cheese, has its own
implementation in the converter based on the pack's mining tests.

| Conversion path | Entries | Behavior |
| --- | ---: | --- |
| Planetary materials | 104 | Expand supported dimensions using GT8 generators. Pluto's custom Certus Quartz becomes a layered vein. |
| Moon Cheese | 1 | Mix the cheese material and storage block on Moon stone or sand. |
| Alfheim | 6 | Resolve magic materials in the pack namespace and use livingrock. |
| Ancient World | 1 | Keep the Anima Tree Leyline. |
| Overworld | 2 | Use Mineralogy's centered dike generator for the elemental crystals. |

GT8 already has Nether Quartz, the one omitted name in the LGPL source. The newer
[pack reference](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/89da3af61d72e972e49d77e904c4bf9ecc1a3224/src/main/java/com/gtocore/common/data/GTOOres.java)
also names Sky Stone and Moon Cheese. [AncientDeposit](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/AncientDeposit.java)
handles Certus Quartz, suspicious Sky Stone and Sky Stone separately. The 18 Otherside entries come from
World of Silence. The [host registration](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/OreLayers.java),
Solar Surface blobs and Saturn Ring meteorites use separate Java code.

Of the 114 entries, 88 share a short filename with one of the 40 adapted defaults, 80 have the same set of ore
materials as a default and 53 have identical generator JSON. These comparisons are independent. For example,
lunar Bauxite shares materials with End Bauxite, whose generator also includes an End Stone layer.

## Which blocks already exist

The 114 entries can place **465 distinct ore block IDs**. **53** exist in stock GT8 and **412** require
Mineralogy. GT8 registers each selected material and host pair. The counts exclude indicators, processing
items, fillers, the edible cheese storage block and variants registered only for other rocks.

| Destination | Veins | Require Mineralogy | Stock GT8 |
| --- | ---: | ---: | ---: |
| Overworld | 2 | 45 | 0 |
| Ancient World | 1 | 36 | 0 |
| Alfheim | 6 | 18 | 0 |
| Moon | 8 | 22 | 0 |
| Mars | 12 | 42 | 0 |
| Venus | 9 | 29 | 0 |
| Mercury | 7 | 26 | 0 |
| Ceres | 9 | 31 | 0 |
| Io | 8 | 27 | 0 |
| Ganymede | 7 | 20 | 0 |
| Enceladus | 7 | 23 | 0 |
| Titan | 8 | 25 | 0 |
| Pluto | 8 | 24 | 0 |
| Glacio | 13 | 42 | 32 |
| Barnarda C | 9 | 2 | 21 |
| **Total** | **114** | **412** | **53** |

- **323 variants use the ported hosts.** Eleven planetary stones account for 305 and livingrock for 18.
  GT8 uses the material's namespace. For example, `gtceu:mars_stone_iron_ore` needs the Mars prefix
  even though iron is a stock material. Stellaris has a separate ID for Mars iron.
- **85 variants put pack materials in standard rocks.** The two Overworld dikes have five materials
  and the Ancient World leyline has four. Each accepts nine registered hosts via the stone and deepslate
  tags. These include stone, granite, diorite, andesite, red granite, marble, deepslate, tuff and blackstone.
  That gives 81 variants. Glacio adds three deepslate variants and Barnarda C adds stone Calorite.
- **One variant is deepslate Tungsten.** [OreProperties](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/OreProperties.java)
  enables the ore property on GT8's Tungsten. Glacio stone Tungsten is already among the 323.
- **Two variants use Mineralogy deposits in standard rocks.** Glacio has deepslate Wolframite and
  Barnarda C has stone Phosphorite. Their planetary rock variants are already among the 323.
- **One variant is Moon Cheese.** GT8 combines `moon_stone` and `gregtech_mineralogy:cheese` to create
  `gregtech_mineralogy:moon_stone_cheese_ore`. It drops edible cheese. The dike's weights are four for
  the ore and one for `gregtech_mineralogy:cheese_block`.

### Materials and equivalent names

The veins reference **135 ore materials**. Of these, 109 belong to GT8, 23 use the pack namespace,
and Wolframite, Phosphorite and Cheese belong to Mineralogy. GT8 already has ore forms for 106, including
104 represented in its default veins. Cobalt and trona have ore forms outside the defaults. Of the other 29,
**four** have same-mineral ore blocks elsewhere. Stellaris has titanium and desh. Masterful Botany has
dragonstone and elementium.
Comparing names alone cannot establish identical drops, processing, tool levels or host rocks.

### Planetary pack

The [Stellaris pack](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/VeinPack.java) loads when
GTOCEuM Core, Stellaris and Far Orbits are all installed. It contains **109 veins**. The converter generates
105 entries. The other four replace Stellaris's Overworld
titanium and lunar desh, iron and titanium. Their [biome modifier](../../mods/gregtech-mineralogy/src/main/resources/replacements/stellaris.json)
loads with the replacements. When the pack is disabled, Stellaris keeps its own ore generation.

The pack also supplies the host tags, Moon Cheese recipes and loot, Saturn Ring meteorites and Solar Surface
Tartarite. Core loads its two bedrock fluid packs separately.

## Reproduce the counts

With the [reference checkout](../PORTING.md#references) and cached pack inputs, run
`.\dev.ps1 audit-ores --origins`. Add `--json` for the source path, matched GT8 veins, material IDs,
host variants and other named ores. Add `--built` to read the packaged GregTech, Mineralogy and Far Orbits JARs.
The [audit](../../scripts/audit/vein_origins.py) compares the converter's output in memory, follows the active
host tags and checks the 36 material bindings. It leaves Minecraft closed and generated files unchanged.
