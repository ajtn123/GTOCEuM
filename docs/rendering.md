# Item rendering and client compatibility

The pack uses normal Minecraft item models and animated atlas sprites. Shader packs are optional. Core does not ship Render Blender, an image library or upstream GTO artwork. The [asset and license notes](core-port.md) still apply to any later import.

## Pastoral Compat

[Pastoral Compat](../resources/pastoral-compat/README.md) supplies modded ores, stonework, planetary surfaces, trees and crops. GregTech applies material tints to the ore masks. Stellaris titanium uses the active stone and deepslate textures behind the deposit. [Preview the textures](../resources/pastoral-compat/preview.png).

Fresh clients load the companion above [Pastoral](https://modrinth.com/resourcepack/pastoral). For an existing profile, open **Options → Resource Packs**, enable both packs and place **Pastoral Compat** above **Pastoral**. Staging preserves the player's selection.

Run `./scripts/build-pastoral-compat.ps1` to create `local/dev/pastoral-compat.zip` directly from the submodule. Normal staging does the same for client profiles. Prism downloads Pastoral separately and installs the companion from the client overrides in the `.mrpack`. Dedicated servers receive neither pack.

The companion ships with its [credits](../resources/pastoral-compat/NOTICE.md) and [CC BY-NC-SA 4.0 license](../resources/pastoral-compat/LICENSE). These terms also apply to its drawing code.

## Where the artwork lives

The mod that owns a block or item supplies its default artwork. Disabling Pastoral leaves the industrial parts, machine faces and Source jars intact.

| Owner | Contents | How to rebuild |
| --- | --- | --- |
| [Ars Nouveau pack fork](../mods/ars-nouveau/tools/large-source-jar.mjs) | Large Source Jar texture, blockstate, stack sections and inventory model. The regular Source Jar keeps its Ars artwork. | In `mods/ars-nouveau`, run `node tools/large-source-jar.mjs`. |
| [GregTech pack fork](../mods/gregtech-modern/tools/gto-sprites.mjs) | 21 textures for filters, controller covers, buttons, infinite spray can and four nano saber tiers, plus four animation files. | In `mods/gregtech-modern`, run `node tools/gto-sprites.mjs`. Append `--check` to verify without writing. |
| [Core](../core/src/artwork/java/dev/gtoceum/artwork/) | The pack's inventory sprites, Laureril jar bands, industrial blocks, machine faces and their glow layers. | In `core`, run `./gradlew checkArtwork` with JDK 25. |
| [Pastoral Compat](../resources/pastoral-compat/) | Optional terrain and vegetation overrides. | Build the companion separately as described above. |

The Large Source Jar fits a 3×3×3 unit. The centre column draws the base, glass and lid. Stacking replaces the intervening lid and base with glass and one joining band. The Source renderer still fills the column from the bottom. The Laureril variant reuses the same sections and adds [clamps](../core/src/main/resources/assets/gtoceum_core/models/block/large_laureril_jar_bands.json). Both [inventory layers](../core/src/main/resources/assets/gtoceum_core/items/large_laureril_source_jar.json) use three-quarter scale about the centre of the unit.

## What the player sees

| Family | Appearance |
| --- | --- |
| 16 combined singularities | An orbit and a colored rim. The positions of up to four marks distinguish versions even when the colors look alike. |
| Neutron Coin, entangled and cosmic singularities, three catalysts | Individual animated cores, including the rotating entangled pair. |
| Cosmic material | Eleven forms use a material-colored silhouette and a star field. The secondary tint leaves the stars visible. |
| Active breeder rods, particle sources and excited targets | Green segmented halos. Hexagonal, square and diamond frames distinguish the three targets. Only the payload takes the isotope color, so the metal frame stays visible even on dark rods. Unexcited targets and depleted rods keep the unlit icon. |
| Other endgame materials, Microcosm and Atomic Archives | Animated rims behind the normal item model. The current pack applies shared rim models to 191 items, including the active nuclear forms. |
| Industrial parts, tools, drones and samples | Original silhouettes. Rod count shows the bundle size and a diagonal stripe marks spent fuel. Stacked boards show the industrial component size. Essence colors still depend on the stored affix or enchantment. |
| Casings, panels and coils | The 425 textures include 33 cutouts and 49 glow layers. Each glow layer follows the face beneath it, including gaps for fasteners. |
| Machine faces | 61 shared sets, each with front, side, back, top and bottom faces in idle, active and paused states. Each face has a matching glow mask. The generator's energy port stays on the front and its machine symbol is on the back. |

## Machine effects

Machines that GTOCore animates have a dynamic render on their model, through GregTech Modern 8's `dynamic_renders`. Other machines keep their casing and overlay models.

| Render | Machines |
| --- | --- |
| [`gtoceum_core:effect`](../core/src/main/java/dev/gtoceum/core/client/effect/MachineEffect.java) | Cosmic Celestial Spire, God Forge, Eye of Harmony, Advanced Hyper Reactor, Annihilate Generator, both space elevators, Dimensional Focus Engraving Array, Hyperdimensional Plasma Fusion Core, Stellar Forge, Solar Storm Aggregation Reactor, Kerr-Newman Homogenizer, Kuangbiao fusion reactor, Pigment Mixer, Digital Miner, wind mills, Grind Ball Hatch |
| GregTech's fusion ring | UHV and UEV fusion reactors |
| GregTech's assembly line beams | Advanced Assembly Line |
| GregTech's recipe fluid | Digestion Tank, Dissolving Tank, Clarifier |

The effects follow GTOCore's positions, sizes and timing. Their shapes are simpler, since core ships none of GTOCore's art and needs no shader library:

- Screen shaders and GPU particles are glowing meshes, and star and planet models are noise-colored spheres.
- The Spire turns at one speed.
- With a shader pack, glowing shapes are bright see-through quads. Photon, which the pack turns on, paints additive ones white.
- The God Forge's ring leaves the world on the client while it turns. When the forge stops, the ring spins on to its next half turn, then the blocks return.
- The rainbow rings of the Kerr-Newman Homogenizer, which GTOCore has turned off, are left out.

The Digital Miner's settings have a button that shows its mining area. The Water Purification Plant has one that shows how far it links units.

Add an effect in [EffectKind](../core/src/main/java/dev/gtoceum/core/client/effect/EffectKind.java) with its view distance and reach. Converted machines take theirs from the `EFFECTS` table in the [machine converter](../scripts/core-port/port_machines.py). Hand-written machines call `.effect("name")`.

`./dev.ps1 verify-effects` (add `--reuse` for a staged pack, `--only fusion,vortex` for some effects) stages the pack, builds each of these machines in a disposable client world, makes the client believe they work and saves a screenshot of each to `local/dev/verify-effects-*.png`. Look at the pictures: the command only fails when a machine does not form, the client stops, the God Forge's ring does not turn or a model does not load.

## Editing artwork

The [item converter](../scripts/core-port/port_items.py) owns the item definitions, GT shape aliases, halo layers and Cosmic models. The [block converter](../scripts/core-port/port_blocks.py) supplies the blockstates and block models. The [material converter](../scripts/core-port/port_materials.py) lists custom fluid sprites that have no item model.

The [Gradle artwork task](../core/gradle/artwork.gradle) runs [Artwork](../core/src/artwork/java/dev/gtoceum/artwork/Artwork.java) and [Effects](../core/src/artwork/java/dev/gtoceum/artwork/Effects.java) in a separate build source set. `processResources` adds the generated ZIP contents to the mod. A checked-in PNG under `core/src/main/resources/assets/gtoceum_core/textures/` takes precedence at build time. Add the matching `.png.mcmeta` alongside a hand-authored animation. Player resource packs can still override either file.

The current build produces 3,103 sprites. The 33 animated item forms and 11 shared rings each have 24 frames, three ticks per frame. [MaterialHalos](../core/src/main/java/dev/gtoceum/core/client/MaterialHalos.java) composes the baked layers again on a resource reload. It stores only IDs between reloads.

[Workshop](../core/src/artwork/java/dev/gtoceum/artwork/Workshop.java), [Materials](../core/src/artwork/java/dev/gtoceum/artwork/Materials.java), [Optics](../core/src/artwork/java/dev/gtoceum/artwork/Optics.java), [Specimens](../core/src/artwork/java/dev/gtoceum/artwork/Specimens.java) and [Relics](../core/src/artwork/java/dev/gtoceum/artwork/Relics.java) draw the new item families. Add a drawing when a new item has no matching family. [MachineFaces](../core/src/artwork/java/dev/gtoceum/artwork/MachineFaces.java) draws the sided overlays and voltage markings. [IndustrialBlocks](../core/src/artwork/java/dev/gtoceum/artwork/IndustrialBlocks.java) draws the underlying surfaces.

## Verification

The headless [artwork check](../core/src/artwork/java/dev/gtoceum/artwork/CheckArtwork.java) reads the generated PNGs, checks dimensions, empty drawings, duplicate pixels, the opening for GregTech's generator ports and the alignment of glow masks. It skips the arcade's shared backplates, isotope tint layers and animated effects. To run with a warm cache and a single worker, use `./gradlew --offline --max-workers=1 checkArtwork` in `core`.

For a client check with world rendering and resource reloads, follow the steps below.

1. Run `./dev.ps1 verify-pack` to stage the current forks. Run `./dev.ps1 verify-logins --1080p` for two real clients with Pastoral, CozyUI Modern, Sodium and ModernFix.
2. To include Iris, add `--shader path/to/pack.zip` with a local shader ZIP whose root contains `shaders/`. Only GridEast receives the ZIP and enables its defaults. GridWest stays unshaded. The fixture uses a low frame cap and short view distance. Use a separate instance for FPS measurements.
3. Inspect `local/dev/GridEast-survival-hud-1080p-shader.png`, `GridEast-item-effects-1080p-shader.png`, its `item-effects-next` frame and `GridEast-jei-nanites-1080p-shader.png`. Omit `-shader` for the default run. The test resolves sample models in GUI, first-person and dropped contexts, rejects missing core sprites, compares two captured frames and checks both clients through the ME exchange monitor.

With Complementary Reimagined r5.10.1, Iris 1.11.4 routes item cutout and translucent draws through entity shaders. The [overlay binding](../core/src/main/java/dev/gtoceum/core/mixin/IrisItemOverlayMixin.java) supplies the vanilla overlay sampler when shaders are active. This prevents the `Missing sampler Sampler1` crash when the exchange monitor starts displaying an item. Iris can still report a missing override for `entity_outline_blit` and the shader can warn about absent biome names. The tested clients completed the sequence. Other shader packs, distant multiblock culling and extended memory use need separate checks.
