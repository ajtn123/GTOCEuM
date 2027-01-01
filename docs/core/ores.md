# Mineralogy and ore generation

[GregTech Mineralogy](../../mods/gregtech-mineralogy/README.md) supplies **157 grid veins and four special
deposits across 20 worlds** in the full pack. GregTech registers the selected blocks, generates the grid
and records discoveries. Its 40 standalone defaults load only when no addon supplies the catalog.
Far Orbits supplies the terrain.

## Mineral catalog

[minerals.json](../../mods/gregtech-mineralogy/src/main/catalog/minerals.json) classifies 407 named materials.
Some already have a GT8 or Core identity and some have no ore form. Groups are named sets of materials,
including subgroups and varieties. A family starts at a particular parent and includes its descendants.
There are 32 groups and 27 families. Empty groups such as Axinite reserve a name without creating a block.
The `silica_quartz` section includes Certus Quartz and Nether Quartz as special entries. Each has its
own processing route, separate from the family of Quartz varieties.

[Specimens](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Specimens.java) adds **213**
materials with distinct ore identities. These comprise 173 mineral species, 38 varieties, Amber as an
organic specimen and Chert as a rock. There are 109 gem entries and 104 dust entries. Iolite is the gem
name for Cordierite. The grid covers 206 specimens. Six more occur only in the Ancient
World features, and Schreibersite occurs only in meteorites in the Rings of Velis.

A variety retains its own ore, raw ore, crushed forms, impure and pure dusts and available gem grades.
All 38 new varieties use their parent's ore settings where available. Clean dust, small dust and tiny
dust come from the final parent. For example, Moss Agate descends through Agate and Chalcedony from
Quartz. Grinding it to clean dust yields Quartz dust. Aquamarine and Morganite both yield Beryl dust.
The 12 varieties already in GT8 or Core, including Emerald, Ruby and Amethyst, keep their own processing.

Use `#gregtech_mineralogy:families/beryl/gems` to accept regular Beryl, Aquamarine, Heliodor, Morganite,
Red Beryl and Emerald gems together. Use `#gregtech_mineralogy:groups/feldspar/gems` for a wider group.
Each quality has its own tag. An exact `#c:gems/beryl` recipe still requires Beryl. The
[Java API](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/MineralCatalog.java)
exposes group and family membership independently of item form. Resource packs can use the same
hierarchy for [mineral textures](../pack/rendering.md#mineral-textures), including individual varieties.

### Collectible pockets

Three veins can contain a small cluster of an optional gem. The chance applies once to the whole
vein, regardless of its size or how many chunks it crosses.

| Gem | World | Look inside | Chance per vein |
| --- | --- | --- | ---: |
| Red Beryl | Nether | [Beryllium Root](../../mods/gregtech-mineralogy/src/main/resources/veins/nether/beryl.json) | 1 in 64 |
| Taaffeite | Pelara | [Corundum Belt](../../mods/gregtech-mineralogy/src/main/resources/veins/overworld/sapphire.json) | 1 in 128 |
| Grandidierite | Alfheim | [Mana Tourmalines](../../mods/gregtech-mineralogy/src/main/resources/veins/alfheim/mana.json) | 1 in 256 |

A successful roll targets **two to four face-connected blocks** inside the main ore or bands. The
[generator](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/GemPocket.java) skips
the pocket if it cannot fit. Host rock and exposure checks can reduce the final yield. These gems
are optional for progression. Red Beryl refines to Beryl dust. The other two are independent species.

### Field clues

- In Dripstone Caves, White Cliffs and White Mesa, look for a Zincite indicator above the
  [Fluorescent Zinc Lens](../../mods/gregtech-mineralogy/src/main/resources/veins/overworld/franklinite.json).
  The biome sample is at Y 32. Six of the Zinc Replacement Front's 36 local tickets go to the lens.
  Franklinite and Willemite form the main body, with bands of Calcite and Zincite.
- Use a GregTech [Blacklight](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Blacklight.java)
  on exposed ore for a brief flash and a reading. Willemite fluoresces green, Calcite orange-red and
  Fluorite violet. Look for Fluorite in the Oxidised Lead Contact.
- In Alfheim's Dreamwood Forest, follow the green agate pods to their tips for Amazonite. Hover over
  the minerals in the vein recipe viewer for field clues and regional requirements.
- Pelara Tin Pegmatites also carry Rose Quartz. Garnet Contacts carry Magnesio-hornblende.
  Look for Watermelon Tourmaline in Alfheim's Mana Tourmalines, Pigeonite in Lunea's Dark Mare
  Flows and Rutile in Viridia's Heavy Black Sands.

### Industrial deposits

[Minerals](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Minerals.java) defines two
replacement deposits and supplies Fluorite as a shared calcium fluoride material for Core.

| Deposit | Where it occurs | Processing |
| --- | --- | --- |
| Fluorite · 萤石 | Oxidised Lead Contact on Pelara | An electrolyzer converts three dust into one calcium dust and 2,000 mB of fluorine in 72 ticks at 60 EU/t, matching Lepidolite's power requirement. |
| Wolframite · 黑钨矿 | Tungsten veins in the End, Lithen, Glacio and Ravia | A chemical bath converts 12 dust and 4,000 mB hydrochloric acid to 14 tungstic acid dust, three manganese(II) chloride dust and 1,000 mB iron(II) chloride. |
| Phosphorite · 磷块岩 | Phosphate veins on Pelara, Viridia, Ravia, Noxara and Ambrin | A centrifuge recovers three tricalcium phosphate dust and one calcite dust from four rock dust. The ore multiplier is four. |

Wolframite uses an equal mix of the iron and manganese end members for recipe accounting. Each tungsten
vein includes Lithium, and Wolframite keeps Lithium as a byproduct. Its bath no longer produces lithium
chloride. The original lithium tungstate bath remains available. Both industrial compounds retain regular,
small and tiny dusts. Their ore forms are disabled while Mineralogy is installed.

Ore forms of Salt, Rock Salt, Saltpeter and Yellow Limonite display as Halite, Sylvite, Niter and Limonite.
Their product IDs and labels are unchanged. Cooperite and Opal display as 硫铂矿 and 蛋白石. Recipes for the former vein essences have been retired.

## Distribution

| World | Veins | Pools | Features | Eligible for large deposits |
| --- | ---: | ---: | ---: | ---: |
| [Pelara](../../mods/gregtech-mineralogy/src/main/resources/veins/overworld) | 34 | 4 | 0 | 11 |
| [Nether](../../mods/gregtech-mineralogy/src/main/resources/veins/nether) | 14 | 2 | 0 | 5 |
| [The End](../../mods/gregtech-mineralogy/src/main/resources/veins/end) | 7 | 1 | 0 | 4 |
| [Alfheim](../../mods/gregtech-mineralogy/src/main/resources/veins/alfheim) | 11 | 2 | 0 | 2 |
| [Ancient World](../../mods/gregtech-mineralogy/src/main/resources/veins/ancient_world) | 1 | 1 | 2 | 0 |
| [Otherside](../../mods/gregtech-mineralogy/src/main/resources/veins/otherside) | 11 | 3 | 0 | 0 |
| [Lunea](../../mods/gregtech-mineralogy/src/main/resources/veins/moon) | 8 | 2 | 0 | 3 |
| [Ravia](../../mods/gregtech-mineralogy/src/main/resources/veins/mars) | 7 | 1 | 0 | 3 |
| [Vespera](../../mods/gregtech-mineralogy/src/main/resources/veins/venus) | 7 | 1 | 0 | 3 |
| [Ardis](../../mods/gregtech-mineralogy/src/main/resources/veins/mercury) | 5 | 1 | 0 | 2 |
| [Lithen](../../mods/gregtech-mineralogy/src/main/resources/veins/ceres) | 5 | 1 | 0 | 2 |
| [Pyren](../../mods/gregtech-mineralogy/src/main/resources/veins/io) | 5 | 1 | 0 | 3 |
| [Neris](../../mods/gregtech-mineralogy/src/main/resources/veins/ganymede) | 6 | 1 | 0 | 3 |
| [Nivelle](../../mods/gregtech-mineralogy/src/main/resources/veins/enceladus) | 6 | 1 | 0 | 3 |
| [Ambrin](../../mods/gregtech-mineralogy/src/main/resources/veins/titan) | 7 | 1 | 0 | 3 |
| [Noxara](../../mods/gregtech-mineralogy/src/main/resources/veins/pluto) | 6 | 1 | 0 | 2 |
| Rings of Velis | 0 | 0 | 1 | 0 |
| [Glacio](../../mods/gregtech-mineralogy/src/main/resources/veins/glacio) | 9 | 1 | 0 | 3 |
| Lumen Surface | 0 | 0 | 1 | 0 |
| [Viridia](../../mods/gregtech-mineralogy/src/main/resources/veins/barnarda_c) | 8 | 1 | 0 | 3 |
| **Total** | **157** | **26** | **4** | **55** |

Each eligible grid point has one weighted draw per pool. The default grid spacing is three chunks on
each axis. The 27 layers share 26 pools because the Lunea Cheese dike competes with minerals on Lunea.
Only the cheese layer can replace Lunea sand. A separate Lunea draw chooses a native iron, titanium
or desh seam with relative weights 16, 10 and 6.

[VeinPools](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/VeinPools.java)
uses a repeatable horizontal center for each pool. It samples biomes there at Y 80 by default,
Y 96 on Lunea and Y 48 in the Nether and End. Cave rules can sample other heights. Fifteen
veins require a matching biome. Eleven more gain weight in matching biomes. For example, in the
Badlands the [oxidised copper cap](../../mods/gregtech-mineralogy/src/main/resources/veins/overworld/oxide.json)
takes 35 of the shelf's 1,000 tickets from the regular copper vein. Golden Fields adds five harvest
tickets to the native Alfheim pool. A deposit can cross biome boundaries after selection.

The [shape generator](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/OreBody.java)
plans 140 deposits as beds, folded beds, lenses, forks, pods, bars, pans, vugs, pipes and arcs. The
main minerals, bands and traces occupy different parts of each body. Seven centered dikes, one
cuboid and nine layered seams cover the other 17 veins. Size, density and mix describe the planned
body. Height bounds, host rocks and air exposure can reduce the actual yield. Adding a candidate
does not add a draw. Widening a body can increase GregTech's search radius for every chunk.

Nine definitions use vugs. [The generator](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/DepositGenerator.java)
checks the interior and a solid one-block wall before opening the cavity. Noxara's violet vein can
grow [budding Certus Quartz](ae2.md#growing-certus-quartz) there. Other vugs keep their empty cores.

**Large deposits** reuse 55 of the grid definitions in 16 worlds. Each 768 × 768 cell rolls once
for a larger body. The eligible minerals come from the main and band lists, excluding specimens and
pockets. [District generation](../../mods/gregtech-mineralogy/README.md#industrial-deposits) evaluates
only the part inside the current chunk. [Mining and surveys](mining.md) describes how to find them.

The four [features](../../mods/gregtech-mineralogy/src/main/resources/deposits) have their own placement
rules. The Ancient World adds silica around Certus and amphiboles around Sky Stone. Meteorites in the Rings of Velis
receive attached metal nodules. On the surface of Lumen, the refractory rim can replace lava
next to Tartarite in its sea biome. These additions depend on a successful parent placement.

### Planetary pack

The [Stellaris pack](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/VeinPack.java)
requires Core, Stellaris and Far Orbits. It contains 80 veins. One replaces Pelara titanium, eight
generate on Lunea, seven on Ravia and 64 in Far Orbits worlds. The same pack enables Lunea cheese
recipes, meteorites in the Rings of Velis, Lumen Surface Tartarite and the Stellaris placement removals.
When any dependency is absent, Stellaris keeps its own generation.

## Ore blocks and other sources

The [catalog compiler](../../mods/gregtech-mineralogy/gradle/catalog.gradle) reads the authored vein files,
[special deposits](../../mods/gregtech-mineralogy/src/main/resources/deposits),
[managed hosts](../../mods/gregtech-mineralogy/src/main/catalog/hosts.json) and pack rules.
The full pack requests **935 distinct GT ore blocks** across 371 ore materials. The grid and features
use 858 pairs of host and material. All 332 pairs in the industrial meteorite recipes occur in those
deposits. Processing and machine recipes keep 77 more stone forms. A specimen only gets the hosts it uses.
The map and recipe viewer can show an ore even when its stone form does not exist.

The [replacement rules](../../mods/gregtech-mineralogy/src/main/resources/replacements) remove 52 direct
placements at default settings. Eighteen veins represent 28 of those placements using the original
blocks from Minecraft, Stellaris, Masterful Botany and World of Silence. The rest are ordinary vanilla
ore features and Terralith's extra cave coal. The large copper and iron noise veins have a separate GT
switch. Structures, terrain, drops and crystal growth can still supply materials.

[IndustrialOre](../../core/src/main/java/dev/gtoceum/core/api/space/IndustrialOre.java) supplies the Eye
of Harmony with the industrial share of unrestricted grid veins. It omits collectibles, biome-only veins
and explicit native targets. Physical miners can recover any actual ore in the work area, subject to
their filters. See [mining](mining.md) for the elevator and meteorite exceptions.

## Editing and verification

Edit the [veins](../../mods/gregtech-mineralogy/src/main/resources/veins) directly. Each path below
`veins/` becomes its ID under `gregtech_mineralogy`. For example, [Ravia iron](../../mods/gregtech-mineralogy/src/main/resources/veins/mars/iron.json)
registers as `gregtech_mineralogy:mars/iron`. [Pack rules](../../mods/gregtech-mineralogy/gradle/resource-paths.json)
control when a definition loads. The [port script](../../scripts/port/mineralogy.py) generates only the
36 pack material declarations. Rebuild Mineralogy after changing the catalog or the required hosts.

Run `.\dev.ps1 check-tools` for distribution and tool tests. With the [reference checkout](../PORTING.md#references)
and cached pack inputs, run `.\dev.ps1 audit-ores --origins` for source counts. Add `--json` for the
inventory and `--built` to compare packaged definitions and host permissions. Fresh-world tests are
needed to measure actual yields, terrain coverage and chunk generation time.
