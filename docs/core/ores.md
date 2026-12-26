# Ore generation and the GTOCore port

The full pack has **182 GregTech vein entries across 18 dimensions and 26 layers** with default settings.
[GregTech Mineralogy](../../mods/gregtech-mineralogy/README.md) supplies the original 40 GT8 IDs and 28
conversions of native deposits. Core supplies the 114 entries below. The conversion of the 28 uses existing
blocks and adds no ore block IDs.

The default GT grid selects one weighted vein per eligible layer every three chunks along each axis.
The 28 conversions occupy seven additional layers, drawn after the existing layers. A weight describes a
choice within one layer. Terrain, host tests, Y and exposure still affect how many blocks appear. The new
cluster sizes and densities need testing in fresh terrain.

## Where the 114 came from

All 114 JSON files and the [host material lists](../../core/src/main/java/dev/gtoceum/core/api/space/PlanetaryMaterials.java)
are reproducible from [port-space](../../scripts/port/space.py). **Zero vein files are hand-authored**.
The [output manifest](../../scripts/port/outputs/space.txt) lists 51 distinct vein names spread over 15 layers.
The same source definition can produce several registry entries. The reference is
[GTOCore's GTOOres.java at 89da3af6](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/89da3af61d72e972e49d77e904c4bf9ecc1a3224/src/main/java/com/gtocore/common/data/GTOOres.java).

| Conversion path | Entries | What the converter does |
| --- | ---: | --- |
| Planetary material veins | 104 | Expand supported dimensions using GT8 generators. Pluto's custom Certus Quartz pattern becomes a layered vein. |
| Moon Cheese | 1 | Read the two explicit targets and use the lunar stone and sand tag. The Far Orbits pack supplies both blocks. |
| Alfheim | 6 | Resolve magic materials in Core's namespace and use livingrock. |
| Ancient World | 1 | Keep the Anima Tree Leyline. |
| Overworld | 2 | Use Mineralogy's centered dike generator for the two elemental crystal veins. |

The two unused source names are `nether_quartz_vein` and `sky_stone_vein`. GT8 has Nether Quartz.
The [Ancient World code](../../core/src/main/java/dev/gtoceum/core/ae/AncientWorld.java) handles Certus Quartz,
suspicious Sky Stone and Sky Stone separately. The original Otherside assignments are omitted. The 18 current
Otherside entries come from World of Silence. The [planetary host rules](../../core/src/main/java/dev/gtoceum/core/api/space/PlanetaryOres.java)
and dimension registration are hand-written. Solar Surface blobs and Saturn Ring meteorites also use separate code.

Of the 114 entries, 86 share a GT8 name after removing a trailing `_vein`, 80 have the same set of ore
materials as a GT8 vein, and 53 have identical generator JSON. These comparisons are independent. For example,
lunar Bauxite shares materials with End Bauxite, whose generator also includes an End Stone layer.

## Which blocks already exist

**465 distinct eligible ore block IDs** include **409 that depend on Core**, **55 stock GT8 blocks** and
**one Far Orbits block**. Each material and host pair counts once. This is the set of allowed outputs.
Individual worlds can contain a subset. Surface indicators, processing items, fillers and blocks merely
registered for other rocks are excluded.

| Core layer | Veins | Require Core | Stock GT8 | Other mod |
| --- | ---: | ---: | ---: | ---: |
| Overworld | 2 | 45 | 0 | 0 |
| Ancient World | 1 | 36 | 0 | 0 |
| Alfheim | 6 | 18 | 0 | 0 |
| Moon | 8 | 21 | 0 | 1 |
| Mars | 12 | 42 | 0 | 0 |
| Venus | 9 | 29 | 0 | 0 |
| Mercury | 7 | 26 | 0 | 0 |
| Ceres | 9 | 31 | 0 | 0 |
| Io | 8 | 27 | 0 | 0 |
| Ganymede | 7 | 20 | 0 | 0 |
| Enceladus | 7 | 23 | 0 | 0 |
| Titan | 8 | 25 | 0 | 0 |
| Pluto | 8 | 24 | 0 | 0 |
| Glacio | 13 | 41 | 33 | 0 |
| Barnarda C | 9 | 1 | 22 | 0 |
| **Total** | **114** | **409** | **55** | **1** |

- **323 variants need new hosts.** Eleven planetary stones account for 305 and livingrock for 18.
  GT8 names a block using its material's namespace. For example, `gtceu:mars_stone_iron_ore` requires
  the Mars prefix even though iron is a stock material. Stellaris has a separate ID for Mars iron.
- **85 variants put Core materials in standard rocks.** The two Overworld dikes have five materials
  and the Ancient World leyline has four. Each accepts nine registered hosts via the stone and deepslate
  tags. Those are stone, granite, diorite, andesite, red granite, marble, deepslate, tuff and blackstone.
  This gives 81 variants. Glacio adds three deepslate variants and Barnarda C adds stone Calorite.
- **One more variant is deepslate Tungsten.** Core grants GT8's Tungsten an ore property. The Glacio
  stone version is already in the 323. The [material extensions](../../core/src/main/java/dev/gtoceum/core/common/data/material/GTMaterialExtend.java)
  also enable borax and titanium.
- The Moon Cheese dike directly places `stellaris_far_orbits:moon_cheese_ore` and the non-ore
  `stellaris_far_orbits:cheese_block` with weights 4 and 1.

### Materials and equivalent names

The veins reference **134 distinct ore materials**. Of these, 111 are GT8 materials and 23 are Core materials.
GT8 already has ore forms for 108, including 106 represented in its default veins. Cobalt and trona have
ore forms outside the defaults. Of the other 26, **four** have same-mineral ore blocks elsewhere.
Stellaris has titanium and desh. Masterful Botany has dragonstone and elementium. The remaining 22 have
no matching named ore in the scanned blockstates. A matching mineral alone does not guarantee the same drops,
processing, tool level or host. Moon Cheese uses explicit blocks outside the 134.

## Reproduce the counts

With the [reference checkout](../PORTING.md#references) and cached pack inputs, run
`.\dev.ps1 audit-ores --origins`. Add `--json` for the source path, matched GT8 veins, material IDs,
host variants and other named ores. Add `--built` to read the packaged GregTech and Mineralogy JARs.
The [audit](../../scripts/audit/vein_origins.py) compares the converter's output in memory, follows the pack's
host tags and checks the material declarations. It does not start Minecraft or change generated files.
