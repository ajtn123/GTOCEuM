# Artwork and client rendering

The pack uses normal Minecraft item models and animated atlas sprites. Shader packs are optional. Core draws its own textures while it is built and uses [none of GTO’s](../LICENSING.md#sources).

## Connected textures

The staged client includes [Fusion](../../pack/mods/fusion-connected-textures.pw.toml).
On each resource reload, [ConnectedSprites](../../core/src/main/java/dev/gtoceum/core/client/ConnectedSprites.java)
assembles two layouts from the active packs. Texture authors can keep the original sprite paths.

- GregTech uses Fusion's `pieced` layout. Keep the single face and its `gtceu.connection_texture` metadata.
  The companion image holds four tiles per frame in a 2×2 grid. The top row contains the interior and
  vertical strip, the bottom row the horizontal strip and corners. Animated strips run downwards.
  The neighbor must have the same apparent block state and a visible face. An opaque block hiding the
  neighbor can therefore end the border even if it uses a different casing material.
- AE2 uses the `simple` layout for the borders of both Quartz Glass and Vibrant Quartz Glass.
  Keep all 15 `quartz_glass_frameXXXX` sprites at the same resolution. A fully surrounded face needs
  no border. AE2 still chooses the random glass surface and suppresses faces between adjacent blocks.

Fusion handles regular GregTech blocks directly. [The client renderer](../../core/src/main/java/dev/gtoceum/core/client/FusionFaces.java)
passes dynamic machine faces to Fusion after GregTech substitutes the casing of a formed multiblock.
It preserves the texture keys and render layers. The same renderer handles AE2 glass borders.
GregTech uses individual faces when the pack renderer is absent or a connection sheet cannot be built.
AE2 retains its own border renderer for those cases.

With Pastoral Compat enabled, Fusion mounts the companion's
[`fusion/` folder](../../resources/pastoral-compat/fusion/). The [generator](../../resources/pastoral-compat/src/fusion.mjs)
converts Pastoral's 35 compact glass and pane rules into 18 `pieced` sheets and its two landscape
rules into `overlay` sheets. It also draws 36 modded glass sheets. For tempered, laminated, cleanroom
and fusion glass, the companion provides the GT layouts and a native Fusion strip. This lets Iris
read the layout from the colour resource when splitting the material maps. Even when several materials use
one tinted sprite, only matching blocks with exposed faces join. Fusion's pane culling fix covers
61 pane types. Grass follows the biome on unsnowed tops. Dirt can wrap around the sides.
Paths and farmland have separate 15-pixel models. The landscape rules extend to 210 modded stone,
cobble and brick blocks. Without Fusion the normal square sprites and material maps remain available.

Fusion 1.3.18 deduplicates both Iris passes by the colour sprite ID. With both mods installed,
[FusionPbrMixin](../../core/src/main/java/dev/gtoceum/core/mixin/FusionPbrMixin.java) uses the actual
`_n` or `_s` ID for each pass. Recheck this workaround when updating Fusion. Both maps must skip
exactly the same empty tiles as the colour sheet.

Terrain edges sit just above their supporting faces and keep the same footprint. This lets Xaero's
map sample the top surface instead of a fringe. For generated brick finishes, [XaeroMasonryMixin](../../core/src/main/java/dev/gtoceum/core/mixin/XaeroMasonryMixin.java)
samples the first frame of the stitched sprite on the render thread. The map still reads any
explicit PNG supplied by a resource pack.

Run `runClient -Pgame_run_root=<staged pack directory> -Pverify_fusion=true` to check the live block atlas
and model output without entering a world. With both Pastoral packs installed, add
`-Pverify_pastoral=true -Pverify_building=true` to check terrain transitions, glass neighbourhoods,
the real Iris atlases, animated masonry, building models and tints.

## Pastoral Compat

[Pastoral Compat](../../resources/pastoral-compat/README.md) supplies modded ores, stonework, planetary surfaces, trees and crops. GregTech applies material tints to the ore masks. Stellaris titanium uses the active stone and deepslate textures behind the deposit. [Preview the textures](../../resources/pastoral-compat/preview.png).

Fresh clients load the companion above [Pastoral](https://modrinth.com/resourcepack/pastoral). For an existing profile, open **Options → Resource Packs**, enable both packs and place **Pastoral Compat** above **Pastoral**. Staging preserves the player's selection.

The reference release is [Pastoral Beta 1.6.5](https://modrinth.com/resourcepack/pastoral/version/9MqUkMLk).
Keep both packs together when switching styles. The companion includes selected samples, derived surfaces
and model corrections for this release. It covers all 402 Core finish designs and 586 live masonry faces.
[MasonrySprites](../../core/src/main/java/dev/gtoceum/core/client/building/MasonrySprites.java) looks for optional
strokes at `assets/gtoceum_core/masonry/<face>.png`. Each 16×16 mask uses RGB for paint and alpha for
coverage. Core applies it to the current parent on every animation frame and keeps the parent's alpha.
Polishing precedes cracks and moss. A complete colour replacement under `textures/block/building/`
takes precedence. Without strokes Core draws its own finishes.

After changing `families.tsv` or `finishes.tsv`, refresh the companion's
[drawing list and references](../../resources/pastoral-compat/README.md#drawing-and-checking-the-pack).
Use the pinned Pastoral ZIP only for that import. Ordinary pack builds use the checked-in assets.

Run `.\dev.ps1 pastoral-compat` to create `local/dev/pastoral-compat.zip` from the submodule. Normal staging does the same for client profiles. Prism downloads Pastoral separately and installs the companion from the client overrides in the `.mrpack`. Dedicated servers receive neither pack.

The companion ships with its [credits](../../resources/pastoral-compat/NOTICE.md) and [CC BY-NC-SA 4.0 license](../../resources/pastoral-compat/LICENSE). These terms also apply to its drawing code.

## Surface lighting

Fresh clients start without shaders. Selecting [Photon](configuration.md#photon) enables normal and specular mapping
and leaves parallax at its default of off.
Existing profiles keep their shader settings. In **Shader Pack Settings → Materials**, enable **Normal Mapping** and
**Specular Mapping** and keep **Resource Pack Settings → Texture Format** on **labPBR**. Turn both maps off to compare
lighting on the original color textures. Iris can allocate two additional texture atlases with these settings.

| Artwork | Material maps | What to check |
| --- | --- | --- |
| Pastoral Beta 1.6.5 | 639 pairs for the base pack's own tiles | Stone, deepslate, planks, concrete, metals, glass and ores. The companion supplies matching material maps. |
| Pastoral Compat | 2,612 pairs for modded block surfaces | Includes 2,026 standalone sprites and 586 live masonry faces. Mineral facets continue across both tint masks and highlights. Animated maps follow their colour sheet. |
| Pastoral Compat with Fusion | 56 sheet pairs | 54 replace individual glass maps and two add terrain edges. Non-emissive specular tiles use LabPBR's alpha 255 sentinel so Fusion keeps them in the sheet. |
| Core industrial blocks | 3,498 normal and specular pairs plus 3,004 emissive masks | Casing edges catch the light. A controller's symbol sits under flat glass. Status marks and coil lights follow their existing cutouts. |
| [Chemistry](../../mods/gregtech-chemistry/src/main/resources/assets/gregtech_chemistry/textures/block) | 44 normal and specular pairs | Casings and hatch faces retain their relief. Glass panels stay flat. |

The [companion generator](../../resources/pastoral-compat/src/pbr.mjs) and [Core artwork generator](../../core/src/artwork/java/dev/gtoceum/artwork/BlockMaterials.java)
write LabPBR 1.3 siblings next to each color sprite. In `_n.png`, red and green give the tangent direction,
blue gives occlusion and alpha stays at full height so the ore and host line up. In `_s.png`, red controls
smoothness, green controls reflectance or selects a metal, blue controls porosity or scattering and alpha
controls emission. Keep RGB intact at zero alpha. Light-only machine decals use a flat normal and need just
`_s.png`. No material maps are added to item icons, fluid sheets or GUI sprites.

## Mineral textures

Pastoral Compat uses [Mineralogy's existing artwork groups](../../mods/gregtech-mineralogy/RESOURCE_PACKS.md).
Its [83 designs](../../resources/pastoral-compat/src/facets.mjs) cover every registered host for
**326 materials**, including all 213 specimens. The other 45 materials use the shared GT patterns.
GT supplies the rock and material colors. Each design has two layouts that vary by block position.
The inventory shows the first layout. Five designs give seven dark ore and rock combinations
brighter edges on Echo Slade, Blackstone and Deepslate. Fluorescence still requires the Blacklight.

In the Tropical Bauxite Cap, rounded nodules mark Bauxite, ochre bands mark Limonite and branching
green cracks mark Garnierite. The Anima Leylines use amber cores, broken arcs, lavender blades and
violet stars for the four glowing ores. On the Moon, silver grains with dark edges distinguish
Cassiterite Sand from the rock. The Cheese Stratum uses Mineralogy's `moon_stone_cheese_ore`.

The [32 inventory icons](../../resources/pastoral-compat/src/specimen-items.mjs) cover 14 raw pieces,
12 gems and the flawless and exquisite cuts of Red Beryl, Taaffeite and Grandidierite.
Only the exquisite cuts have a moving reflection. Other grades and processing stages keep their usual models.

Run `.\dev.ps1 pastoral-compat --gallery` to build the ZIP, verify the artwork and create
`local/dev/pastoral-compat.html`. The offline gallery needs Node.js 22.2 or newer to build and a current
Mineralogy catalog from `compileMineralCatalog` or the mod JAR. Search by mineral, family or group,
filter by host rock and select **With item art** to compare the grades. The vanilla rock samples are
illustrations. In game, the active resource packs supply those textures.
Select a rock or an ore in the gallery to view its normal map, smoothness and emission or move a light across it.
The offline preview reads the exported maps and uses a single light. Check shadows, reflections and glow in a client.

## Where the artwork lives

The mod that owns a block or item supplies its default artwork. Disabling Pastoral leaves the industrial parts, machine faces and Source jars intact.

| Owner | Contents | How to rebuild |
| --- | --- | --- |
| [Ars Nouveau pack fork](../../mods/ars-nouveau/tools/large-source-jar.mjs) | Large Source Jar texture, blockstate, stack sections and inventory model. The regular Source Jar keeps its Ars artwork. | In `mods/ars-nouveau`, run `node tools/large-source-jar.mjs`. |
| [GregTech pack fork](../../mods/gregtech-modern/tools/gto-sprites.mjs) | 22 textures for filters, covers, buttons, infinite spray can, four nano saber tiers and the machine lighting surface, plus four animation files. | In `mods/gregtech-modern`, run `node tools/gto-sprites.mjs`. Append `--check` to verify without writing. |
| [Far Orbits](../../mods/stellaris-far-orbits/scripts/draw_skies.mjs) | 14 sky bodies and 12 altitude bars. | In `mods/stellaris-far-orbits`, run `node scripts/draw_skies.mjs --check`. |
| [Core](../../core/src/artwork/java/dev/gtoceum/artwork/) | Icons, equipment, industrial blocks, covers, machine faces, basins, arcade cabinets and fluid animations. | In `core`, run `./gradlew checkArtwork checkEffects` with JDK 25. |
| [Pastoral Compat](../../resources/pastoral-compat/) | Building surfaces, terrain, vegetation, minerals, Fusion and inventory icons. | In `resources/pastoral-compat`, run `node draw.mjs` after editing the drawings. Then build the companion as described above. |

The Large Source Jar fits a 3×3×3 unit. The centre column draws the base, glass and lid. Stacking replaces the intervening lid and base with glass and one joining band. The Source renderer still fills the column from the bottom. The Laureril variant reuses the same sections and adds [clamps](../../core/src/main/resources/assets/gtoceum_core/models/block/large_laureril_jar_bands.json). Both [inventory layers](../../core/src/main/resources/assets/gtoceum_core/items/large_laureril_source_jar.json) use three-quarter scale about the centre of the unit.

## What the player sees

| Family | Appearance |
| --- | --- |
| 16 combined singularities | An orbit and a colored rim. The positions of up to four marks distinguish versions even when the colors look alike. |
| Neutronium Coin, entangled and cosmic singularities, three catalysts | Individual animated cores, including the rotating entangled pair. |
| Cosmic material | Eleven forms use a material-colored silhouette and a star field. The secondary tint leaves the stars visible. |
| Active breeder rods, particle sources and excited targets | Green segmented halos. Hexagonal, square and diamond frames distinguish the three targets. Only the payload takes the isotope color, so the metal frame stays visible even on dark rods. Unexcited targets and depleted rods keep the unlit icon. |
| Other endgame materials, Microcosm and Atomic Archives | Animated rims behind the normal item model. The current pack applies shared rim models to 191 items, including the active nuclear forms. |
| Industrial parts, tools, drones and samples | Original silhouettes. Rod count shows the bundle size and a diagonal stripe marks spent fuel. Stacked boards show the industrial component size. Essence colors still depend on the stored affix or enchantment. |
| Casings, panels and coils | The 425 textures include 33 cutouts and 49 glow layers. Each glow layer follows the face beneath it, including gaps for fasteners. |
| AE equipment | The Standard Issue Crafting Terminal icon shows a crafting grid and five cell sockets. The four ME interface tiers share their markings with the matching cable parts. Mana cells retain a separate status LED. The four speed cards share a base model. Core draws the tier over the icon. |
| Covers and protection | 28 receiver plates show voltage tier and amperage. The Steam Pump has separate import and export plates. Heat insulation has independent worn and inventory artwork. |
| Circuits, crystals and cultures | Board stacks, chip layouts, mineral cuts and colony shapes distinguish variants. Planet data chips and rocket drives have their own destination or tier marks. |
| Mana pools and arcade | Pool rims surround the fill surface. Cabinets retain their individual game displays and inventory transforms. |
| Fluids | 31 fluids use 43 animated sheets. 12 have separate still and flowing animations. The remaining 19 are custom GregTech material sprites. |
| Machine families | 81 sets across 215 machines, each with front, side, back, top and bottom faces in idle, working, waiting and suspended states. Each face has a matching glow mask. The generator's energy port stays on the front and its machine symbol is on the back. |
| Individual controllers | 286 distinct front symbols and 46 additional panels on the 21 machines with side, top, bottom or rear fittings. Each panel has four states and matching glow masks. |
| Machine parts | 100 face designs across 611 machines. Mana uses a drop, Source a cut gem, item buses a parcel and fluid hatches a drop above a chute. Filters and tag filters have different symbols. |
| Recessed parts | Six optical assemblies have stepped apertures. Six instruments have inset displays, eleven data holders have deep slots and four vents have grille bars in front of the fan or coolant lines. |
| Recipe progress | 101 sheets of 20×40 pixels for 104 types. Process illustrations replace 91 explicit arrows and four defaults. A pickaxe marks orbital mining and station construction. A spiral bit marks drilling. The three furnaces share an electric arc. The unpacker, recycler and mass fabricator each have their own symbol. |
| Recipe marks | 22 symbols for [the viewer](../core/recipes.md#recipe-viewer), including catalysts, electrodes, samples, radiation, spools and ions. Slot backgrounds use 40% opacity. |

### Reading a controller

The centre symbol identifies the process. For example, the Dyson receiver has a dish under the Sun, the Greenhouse has a sprout under glass and the ME Energy Monitor has a lightning bolt on a screen. All 501 machine fronts show the state GregTech reports in the lower right. The two steam vacuum pumps read the state from multipart conditions. The other models use variants.

| Mark | State |
| --- | --- |
| Blue dash | Idle |
| Green triangle | Working |
| Amber hourglass | Waiting |
| Coral pause bars | Suspended |

On tiered panels the lower left strip counts voltage levels, starting at one light for ULV and ending at fifteen for MAX. Other panels use the five lights as a second indication of state. They do not measure recipe progress.

### Reading a power hatch

The top strip counts voltage tiers from ULV through MAX. Read it in rows of five lights. The strip stays on the hatch when a formed multiblock replaces its casing. Inward cyan arrows mean input and outward orange arrows mean output. On an ME hatch, follow the arrows from the multiblock's point of view. On a standalone interface, follow the GT cable connection. The MAX generator interface hatch sends power out to the ME grid.

The centre symbol identifies the connection. ME hatches have a purple crystal, laser hatches a red lens and cable interfaces a bolt. The lower strip shows the current rating. Each step corresponds to one available rating, starting at 2 A, 4 A, 16 A and 64 A. Large labels use powers of two so even the largest number fits without rounding. **1 KiA = 1,024 A** and **1 MiA = 1,048,576 A**. The final 16 MiA mark means 16,777,216 A. The strip shows capacity, independent of the current load.

## Machine effects

Machines that GTOCore animates have a dynamic render on their model, through GregTech Modern 8's `dynamic_renders`. Other machines keep their casing and overlay models.

| Render | Machines |
| --- | --- |
| [`gtoceum_core:effect`](../../core/src/main/java/dev/gtoceum/core/client/effect/MachineEffect.java) | Cosmic Celestial Spire, God Forge, Eye of Harmony, Advanced Hyper Reactor, Artificial Star, both space elevators, Dimensional Focus Engraving Array, Hyperdimensional Plasma Fusion Core, Stellar Forge, Solar Storm Aggregation Reactor, Kerr-Newman Homogenizer, Kuangbiao fusion reactor, Pigment Mixer, Digital Miner, wind mills, Grinding Ball Hatch |
| GregTech's fusion ring | UHV and UEV fusion reactors |
| GregTech's assembly line beams | Advanced Assembly Line |
| GregTech's recipe fluid | Leaching Tank, Clarifier |

The effects use the original machine positions, sizes and timing. Core supplies its own geometry and colors.

- [Stellar surfaces](../../core/src/main/java/dev/gtoceum/core/client/effect/Surface.java) combine precomputed terrain with animated temperature or day and night lighting. [Stellar effects](../../core/src/main/java/dev/gtoceum/core/client/effect/StellarEffects.java) add prominences, orbital trails and a camera-facing rim around the black hole.
- [Energy fields](../../core/src/main/java/dev/gtoceum/core/client/effect/EnergyFields.java) draw the vortex, plasma filaments, scanning bands and fusion strands. The recipe determines the fusion color. Four high-energy modules unlock the upper helix.
- The Spire turns at one speed.
- The God Forge's ring leaves the world on the client while it turns. When the forge stops, the ring spins on to its next half turn, then the blocks return.
- The rainbow rings of the Kerr-Newman Homogenizer, which GTOCore has turned off, are left out.

### Shader compatibility

[MachineLight](../../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/client/renderer/MachineLight.java) in the GregTech pack fork handles both Core and GregTech draws. Without shaders it uses additive quads and opaque triangle strips. Photon makes lightning geometry white and uses flat tint on basic geometry. While Iris reports an active pack, light uses translucent emissive entity quads and solid surfaces use textured entity quads with face normals. Both sample a neutral white texture bundled with GregTech. The assembly line retains its configured color and the fusion fade advances once per frame. Toggling shaders does not require restarting the pack.

The Digital Miner's settings have a button that shows its mining area. The Water Purification Plant has one that shows how far it links units.

Add an effect in [EffectKind](../../core/src/main/java/dev/gtoceum/core/client/effect/EffectKind.java) with its view distance and reach. Converted machines take theirs from the `EFFECTS` table in the machine converter. Hand-written machines call `.effect("name")`.

`.\dev.ps1 verify-effects` stages the pack, builds the machines in a disposable world and presents them as running to the client. The default run uses the pinned Photon ZIP and the pack's shipped material settings. It ignores personal shader options. `--shaders off` disables shaders for that run. `--shaders both` runs the two clients in sequence. Each run checks the Iris state and GregTech render path at capture time and requires a screenshot for each selected machine.

For a focused comparison, use `.\dev.ps1 verify-effects --shaders both --only "star,eye_of_harmony,black_hole,fusion,fusion_ring,vortex,assembly_beams"`. Add `--reuse` only when the current mods are already staged. Compare `local/dev/verify-effects-<name>.png` with `local/dev/verify-effects-off-<name>.png`. Check that the beam keeps its blue tint, the star has surface detail, and the ring and vortex have no seams. A passing capture cannot certify those visual details.

### Chemistry windows

After loading the [local environment](../DEVELOPMENT.md#setup), run the gallery in a fresh flat world.

```bash
uv run scripts/dev.py verify-effects --shaders off --only window_chemistry_jei,window_reactor_ulv,window_reactor_lv,window_reactor_large,window_chemical_plant,window_chemical_complex,window_plant_restart
```

The JEI check reads twelve recipes in seven categories. The three reactor windows each edit the next charge to 320 K and 300 kPa and then reset both controls. The ULV acetylene recipe has fixed conditions. At LV and in the lined Large Chemical Reactor, the paused charge must stay at 293 K and 600 kPa. The quote for the next charge should change from 640 ticks at 30 EU/t to 870 ticks at 20 EU/t before overclocking, then return to the original quote.

The gallery waits for a rendered frame of the requested window. Each reactor
screenshot shows the edit before reset. Look for the recipe page in the JEI
screenshot, the fixed-condition notice at ULV and separate readings for the
current and next charges on the two adjustable reactors.

The gallery pauses the Plant and Complex, sets circuit 2 and fills each inlet with 2,500 mB of nitrogen dioxide. Both panels should show that a single 2,000 mB charge would leave 500 mB.

The client opens chamber B on the Plant and rear chamber I on the Complex. It locks the matching reaction, clears it and locks it again. At 340 K and 250 kPa the price should change from 640 ticks at 30 EU/t to 960 ticks at 15 EU/t. The two-batch preview should request 300 mB of high-pressure nitrogen. The server checks the edited chamber, all untouched chambers and the remaining feed before the screenshot.

Check the lock and preview for clipping in `local/dev/verify-effects-off-window_chemical_plant.png` and `local/dev/verify-effects-off-window_chemical_complex.png`. The Plant closes its shared inlet. The Complex closes its shared outlet and should show a pinned large reactor drawing from chamber A. Editing the paused machines must leave all 2,500 mB and 10,000 EU in place.

The chamber letter and port color stay above the scrolling controls. The gallery
checks that the close button is clear and that the text rows fit the list after
the next charge has changed and again when the saved Plant reopens.

`window_plant_restart` adds a save and reopen check. The player leaves the
Plant's chunk. Minecraft can stop returning the chunk from its cache before
the old controller unloads. The [client test](../../core/src/gameTest/java/dev/gtoceum/core/api/pattern/PlantRestartClient.java)
waits until the chunk is absent and the original controller has been removed.
On return, a different controller must attach its ports. The test then closes
the integrated server, opens the same world again and captures the paused
Plant before releasing either order. A and B must each deliver once.

On reopening, chamber A should read **Paused** with two paid charges at 600 kPa.
The panel should show 0 of 1,000 mB of high-pressure nitrogen reserved and
1,000 mB required to resume. The 100 kPa setting and low-pressure warning
belong to the next charge.

## Editing artwork

The item converter owns the item definitions, GT shape aliases, halo layers and Cosmic models. The block converter supplies the blockstates and block models. The material converter lists custom fluid sprites that have no item model.

The [machine converter](../../scripts/port/machine_models.py) reads each controller's recipe state from variants or multipart conditions. It assigns a drawing to each fitted face and leaves the casing, rotation and dynamic effects in place. Edit the [front symbols](../../core/src/artwork/resources/controllers.txt) and [other panels](../../core/src/artwork/resources/controller_fittings.txt) to change the illustrations. [ControllerFaces](../../core/src/artwork/java/dev/gtoceum/artwork/ControllerFaces.java) draws each 10×9 design at two texels per cell inside a 32×32 overlay. Editing an existing drawing only requires rebuilding Core.

The [part converter](../../scripts/port/part_art.py) selects the front textures and generates six shared model templates. It preserves GregTech's rotation, dynamic renderers and casing texture slots. The four recessed templates keep their inner quads on the base layer because GregTech projects higher layers onto the outer block face. [PartFaces](../../core/src/artwork/java/dev/gtoceum/artwork/PartFaces.java) dispatches the drawings. [PowerFaces](../../core/src/artwork/java/dev/gtoceum/artwork/PowerFaces.java) shares voltage and current strips between ports.

[ProgressBars](../../core/src/artwork/java/dev/gtoceum/artwork/ProgressBars.java) draws the empty and full states in the upper and lower halves of each sheet. [ProgressBarTextures](../../core/src/main/java/dev/gtoceum/core/common/data/ProgressBarTextures.java) binds them to GregTech's usual recipe widget. The [recipe type converter](../../scripts/port/recipe_types.py) selects the illustration. [RecipeGlyph](../../core/src/artwork/java/dev/gtoceum/artwork/RecipeGlyph.java) paints the [processes](../../core/src/artwork/resources/processes.txt) and [slot marks](../../core/src/artwork/resources/recipe_marks.txt). The drawing must stay inside the slot rim and keep its silhouette distinct when the colours are removed.

The [Gradle artwork task](../../core/gradle/artwork.gradle) runs [Artwork](../../core/src/artwork/java/dev/gtoceum/artwork/Artwork.java) and [Effects](../../core/src/artwork/java/dev/gtoceum/artwork/Effects.java) in a separate build source set. `processResources` adds the generated ZIP contents to the mod. A checked-in PNG under `core/src/main/resources/assets/gtoceum_core/textures/` takes precedence at build time. Add the matching `.png.mcmeta` alongside a hand-authored animation. Player resource packs can still override either file.

The current build produces 7,587 sprites. Each fluid sheet has 16 frames at two ticks per frame. The 33 animated item forms and 11 shared rings each have 24 frames, three ticks per frame. [MaterialHalos](../../core/src/main/java/dev/gtoceum/core/client/MaterialHalos.java) composes the baked layers again on a resource reload. It stores only IDs between reloads.

[Artwork](../../core/src/artwork/java/dev/gtoceum/artwork/Artwork.java) dispatches items to the appropriate drawing class. Unknown item IDs fail generation. Add a drawing to the matching family before introducing a new standalone icon. [MachineFaces](../../core/src/artwork/java/dev/gtoceum/artwork/MachineFaces.java) draws the sided overlays and voltage markings. [IndustrialBlocks](../../core/src/artwork/java/dev/gtoceum/artwork/IndustrialBlocks.java) draws the underlying surfaces. [FluidArt](../../core/src/artwork/java/dev/gtoceum/artwork/FluidArt.java) supplies the still and flowing animations. The cover and armor textures that bypass the model graph are indexed in the Gradle task.

## Verification

Run `./gradlew --offline --max-workers=1 checkArtwork checkEffects` in `core` after publishing the local forks. Neither check starts Minecraft.

- [CheckArtwork](../../core/src/artwork/java/dev/gtoceum/artwork/CheckArtwork.java) checks PNG dimensions, duplicate item models, empty sprites, generator ports, glow alignment and animation frames. It checks progress in each interior column of the recipe bar and tests standalone inventory icons, mounted plates, controller faces and masks, AE faces and assembled machine parts at four 16-pixel sampling offsets. Recessed panels must cover the entire opening. Isotope payloads can share a mask because their material tint is supplied at runtime.
- The [controller tests](../../scripts/tests/test_controller_art.py) check all four model bindings, voltage markings, and the silhouettes of the drawings with the color and frame removed.
- [CheckEffects](../../core/src/effectCheck/java/dev/gtoceum/core/client/effect/CheckEffects.java) checks the GregTech texture, real mesh output, three fusion orientations, assembly beam tint, surface seams and required vertex attributes in both formats. GPU shader compilation, blending, post-processing and culling still require a live client.

### Client checks

Check the hourglass against the working triangle on a shared machine, a steam vacuum pump and an individual controller. In JEI, scroll to the last Cosmos Simulation product, change overclock on a catalyst recipe, and compare a fuel half with a storage half. Check tooltips in both languages and confirm that transfers skip the display-only coils, spools and resonance pulses. Listen for smooth loops, attenuation and clean stops on the press, plasma forge and collider.

1. Run `.\dev.ps1 verify-pack` to stage the current forks. Run `.\dev.ps1 verify-logins --1080p` for two real clients with Pastoral, CozyUI Modern, Sodium and ModernFix.
2. To include Iris, add `--shader path/to/pack.zip` with a local shader ZIP whose root contains `shaders/`. Only GridEast receives the ZIP and enables its defaults. GridWest stays unshaded. The fixture uses a low frame cap and short view distance. Use a separate instance for FPS measurements.
3. Inspect `local/dev/GridEast-survival-hud-1080p-shader.png`, `GridEast-item-effects-1080p-shader.png`, its `item-effects-next` frame and `GridEast-jei-nanites-1080p-shader.png`. Omit `-shader` for the default run. The test resolves sample models in GUI, first-person and dropped contexts, rejects missing core sprites, compares two captured frames and checks both clients through the ME exchange monitor.

With Complementary Reimagined r5.10.1, Iris 1.11.4 routes item cutout and translucent draws through entity shaders. The [overlay binding](../../core/src/main/java/dev/gtoceum/core/mixin/IrisItemOverlayMixin.java) supplies the vanilla overlay sampler when shaders are active. This prevents the `Missing sampler Sampler1` crash when the exchange monitor starts displaying an item. Iris can still report a missing override for `entity_outline_blit` and the shader can warn about absent biome names. The tested clients completed the sequence. Other shader packs, distant multiblock culling and extended memory use need separate checks.
