# ModularUI source port

ModularUI is the GUI library GregTech Modern 8.0 uses in place of LDLib. The submodule in `mods/modularui` targets Minecraft 26.1.2, NeoForge 26.1.2.130, and Java 25. GTOCEuM pins the fork's `26.1.2` branch at `dc7472d`, which starts from upstream `1.21.1` at `7ea7292` (ModularUI 3.3.1). [Fork commit](https://github.com/ajtn123/ModularUI-Modern/commit/dc7472d48c7f6376172d5b3c91c1d2bca8bf7083) · [Upstream base](https://github.com/brachy84/ModularUI-Modern/tree/7ea7292ffca915bb2f52a39fb0d3f71bb6ab10be)

## Verification

| Check | Result |
| --- | --- |
| Compilation and unit tests | Compiles. The 7 unit tests pass. |
| GameTest server | Boots, and GregTech Modern's 178 GameTests pass with it. |
| Dedicated server | Loads with GregTech Modern. The client packet handler is initialized on the physical client only. Two clients passed the logout and rejoin check. |
| Client GUIs | GregTech Modern's machine screens, buttons, slots, and schema page work. |

## Port changes

| Area | Change |
| --- | --- |
| Rendering | 26.1 GUIs extract render state first and draw later, so `RenderSystem`, `BufferBuilder`, `Tesselator`, and stencil calls no longer work in GUIs. `GuiDraw.submit` records a `MuiRenderState` with the current pose and scissor. `MuiPipelines` registers fan, strip, and triangle pipelines through `RegisterRenderPipelinesEvent`. Shader color and texture are `GuiDraw` state. |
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

## Local build

With JDK 25, run `gradlew.bat publishToMavenLocal` from the submodule. It publishes `brachy.modularui:modularui-mc26.1.2:3.3.1`, which the GregTech Modern build resolves from `mavenLocal()`. [GregTech Modern port](gregtech-modern.md)

## License

ModularUI uses LGPLv3. The fork keeps the upstream `LICENSE` and notices. [Pinned license](https://github.com/ajtn123/ModularUI-Modern/blob/dc7472d48c7f6376172d5b3c91c1d2bca8bf7083/LICENSE)
