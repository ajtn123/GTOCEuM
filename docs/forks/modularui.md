# ModularUI source port

ModularUI is the GUI library GregTech Modern 8.0 uses in place of LDLib. The submodule in `mods/modularui` targets Minecraft 26.1.2, NeoForge 26.1.2.130, and Java 25. The fork started at `7ea7292` on `1.21.1`. Revision `fe161cc` includes upstream fixes through `5b2a6c8` adapted to the 26.1 schema renderer. See the [sync record](../UPSTREAM.md).

## Verification

| Check | Result |
| --- | --- |
| Compilation and unit tests | Compiles. All 8 unit tests pass, including the GUI atlas resource check. |
| GameTest server | Boots, and GregTech Modern's 250 GameTests pass with it. |
| Dedicated server | Loads with GregTech Modern. The client packet handler is initialized on the physical client only. Two clients passed the logout and rejoin check. |
| Client GUIs | GregTech Modern's machine screens, buttons, slots, and schema page work. |

## Port changes

| Area | Change |
| --- | --- |
| Rendering | 26.1 GUIs extract render state first and draw later, so `RenderSystem`, `BufferBuilder`, `Tesselator`, and stencil calls no longer work in GUIs. `GuiDraw.submit` records a `MuiRenderState` with the current pose and scissor. `MuiPipelines` registers fan, strip, and triangle pipelines through `RegisterRenderPipelinesEvent`. Shader color and texture are `GuiDraw` state. |
| GUI atlas | [Explicit sprites](../../mods/modularui/src/main/resources/assets/minecraft/atlases/gui.json) keep ModularUI's shared widgets and animated gradient in the atlas. A directory source for `gui` would also load every mod's backgrounds and entire sheets from resource packs. `GuiDraw.setupTexture` binds unlisted files on demand and keeps their original UVs. |
| Clipping | `Stencil` uses the GUI scissor stack. Rotated areas and custom shapes clip to their bounding box. A partial `CircularProgressDrawable` over a plain `UITexture` draws as a textured fan. |
| Poses | The GUI pose is a 2D `Matrix3x2fStack`. ModularUI keeps its 3D viewport matrices and projects them with `MatrixUtils.to2D`. |
| Screens | Panels are separated with `graphics.nextStratum()`. Container screens draw their background in `extractBackground` and use the vanilla carried-item and snapback hooks. |
| Access transformers | Remove `final` from `MutableComponent` so `ModularComponent` keeps its API, and from `AbstractContainerScreen.imageWidth` and `imageHeight`. |
| Schema renderer | `SchemaRenderer` draws through a picture-in-picture renderer with a perspective projection. GregTech Modern's multiblock previews use it. |
| Recipe access | The `WorldLoader` mixin hooks the head of `ReloadableServerResources.loadResources`, since clients have no recipe manager. |
| Text | `GuiDraw.drawText(String)` applies `§` formatting codes, as `Font.drawInBatch` did before 26.1. |
| JEI slots | A recipe viewer slot that JEI gave no slot, because it was created after the recipe layout, draws its first item and count. Upstream drew nothing there, which left GregTech Modern's multiblock parts list empty under JEI. |

Fluid slots still use NeoForge's deprecated `IFluidTank` and `IFluidHandler` API. Moving to the transfer API changes ModularUI's public API and is deferred.

## Excluded from compilation

| Feature | Reason |
| --- | --- |
| EMI integration | No 26.1 build. |
| REI integration | REI draws through its own compatibility `GuiGraphics` layer. |
| Embeddium and Sodium compatibility (`integration/embeddium`) | Embeddium is not in the pack, and the Sodium artifact nests the mod JAR. |

The build does not fetch the libraries of these integrations. Add them to `dependencies.gradle` again when you re-enable one.

## Local build

With JDK 25, run `.\dev.ps1 build-runtime` from the workspace root. This publishes `brachy.modularui:modularui-mc26.1.2:3.3.1` into `local/maven` before building GregTech Modern with the workspace init script. [GregTech Modern port](gregtech-modern.md)

## License

ModularUI uses LGPLv3. The fork keeps the upstream `LICENSE` and notices. [Pinned license](https://github.com/ajtn123/ModularUI-Modern/blob/dc7472d48c7f6376172d5b3c91c1d2bca8bf7083/LICENSE)
