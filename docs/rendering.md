# Item rendering and client compatibility

The pack uses normal Minecraft item models and animated atlas sprites. Shader packs are optional. Core does not ship Render Blender, an image library or upstream GTO artwork. The [asset and license notes](core-port.md) still apply to any later import.

## What the player sees

| Family | Appearance |
| --- | --- |
| 16 combined singularities | An orbit and a colored rim. The positions of up to four marks distinguish versions even when the colors look alike. |
| Neutron Coin, entangled and cosmic singularities, three catalysts | Individual animated cores, including the rotating entangled pair. |
| Cosmic material | Eleven forms use a material-colored silhouette and a star field. The secondary tint leaves the stars visible. |
| Active breeder rods, particle sources and excited targets | Green segmented halos. Hexagonal, square and diamond frames distinguish the three targets. Only the payload takes the isotope color, so the metal frame stays visible even on dark rods. Unexcited targets and depleted rods keep the unlit icon. |
| Other endgame materials, Microcosm and Atomic Archives | Animated rims behind the normal item model. The current pack applies shared rim models to 191 items, including the active nuclear forms. |
| Industrial parts, covers, casings, machine faces and fluids | Original drawings shared by family, native GT material shapes and a few vanilla parent models. Some machines share icons or a casing model. Custom moving parts and individual art can be improved separately. |

## Editing artwork

The [item converter](../scripts/core-port/port_items.py) owns the item definitions, GT shape aliases, halo layers and Cosmic models. The [block converter](../scripts/core-port/port_blocks.py) supplies the blockstates and block models. The [material converter](../scripts/core-port/port_materials.py) lists custom fluid sprites that have no item model.

The [Gradle artwork task](../core/gradle/artwork.gradle) runs [Artwork](../core/src/artwork/java/dev/gtoceum/artwork/Artwork.java) and [Effects](../core/src/artwork/java/dev/gtoceum/artwork/Effects.java) in a separate build source set. `processResources` adds the generated ZIP contents to the mod. A checked-in PNG under `core/src/main/resources/assets/gtoceum_core/textures/` takes precedence at build time. Add the matching `.png.mcmeta` alongside a hand-authored animation. Player resource packs can still override either file.

The current build produces 2,981 sprites. The 33 animated item forms and 11 shared rings each have 24 frames, three ticks per frame. [MaterialHalos](../core/src/main/java/dev/gtoceum/core/client/MaterialHalos.java) composes the baked layers again on a resource reload. It stores only IDs between reloads.

## Verification

1. Run `./dev.ps1 verify-pack` to stage the current forks. Run `./dev.ps1 verify-logins --1080p` for two real clients with Pastoral, CozyUI Modern, Sodium and ModernFix.
2. To include Iris, add `--shader path/to/pack.zip` with a local shader ZIP whose root contains `shaders/`. Only GridEast receives the ZIP and enables its defaults. GridWest stays unshaded. The fixture uses a low frame cap and short view distance. Use a separate instance for FPS measurements.
3. Inspect `local/dev/GridEast-survival-hud-1080p-shader.png`, `GridEast-item-effects-1080p-shader.png`, its `item-effects-next` frame and `GridEast-jei-nanites-1080p-shader.png`. Omit `-shader` for the default run. The test resolves sample models in GUI, first-person and dropped contexts, rejects missing core sprites, compares two captured frames and checks both clients through the ME exchange monitor.

With Complementary Reimagined r5.10.1, Iris 1.11.4 routes item cutout and translucent draws through entity shaders. The [overlay binding](../core/src/main/java/dev/gtoceum/core/mixin/IrisItemOverlayMixin.java) supplies the vanilla overlay sampler when shaders are active. This prevents the `Missing sampler Sampler1` crash when the exchange monitor starts displaying an item. Iris can still report a missing override for `entity_outline_blit` and the shader can warn about absent biome names. The tested clients completed the sequence. Other shader packs, distant multiblock culling and extended memory use need separate checks.
