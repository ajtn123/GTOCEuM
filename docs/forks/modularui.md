# ModularUI

`mods/modularui` is the library behind GregTech's screens. The fork is based on upstream's `1.21.1` at `7ea7292` with its fixes up to `5b2a6c8`.

## What 26.1 changed

| Area | Change |
| --- | --- |
| Rendering | 26.1 collects a screen first and draws it later. `GuiDraw.submit` records a `MuiRenderState` with the pose and clipping, and `MuiPipelines` registers the pipelines. |
| GUI atlas | Only the [listed sprites](../../mods/modularui/src/main/resources/assets/minecraft/atlases/gui.json) go into the atlas. Listing the whole `gui` folder would load every background of every mod and resource pack and make the atlas 16 times as large. `GuiDraw.setupTexture` loads other files when they are used. |
| Clipping | `Stencil` uses the clipping stack, so rotated and odd shapes clip to their box. |
| Poses | The pose is 2D now. `MatrixUtils.to2D` projects the 3D matrices. |
| Access | `MutableComponent` and the size of container screens are no longer final. |
| Multiblock previews | `SchemaRenderer` draws them as a picture in a picture. |
| Recipes | The mixin hooks `ReloadableServerResources.loadResources`, because clients have no recipes. |
| JEI | A slot that JEI does not know draws its first item itself. Without this, the parts list of multiblocks is empty. |

## Item and fluid slots

Slots use NeoForge's `ResourceHandler<ItemResource>` and `ResourceHandler<FluidResource>`.
For direct menu updates, pass a `StacksResourceHandler`, a [SlotStorage](../../mods/modularui/src/main/java/brachy/modularui/utils/handlers/SlotStorage.java)
or an explicit `IndexModifier`. When a menu changes the stack returned by `ModularSlot.getItem()`,
call `setChanged()` to write the copy back.

[FluidSlotSyncHandler](../../mods/modularui/src/main/java/brachy/modularui/value/sync/FluidSlotSyncHandler.java)
restricts each slot to its tank index. The server moves the cursor's container contents and the fluid in one
transaction per container. Only a phantom filter can accept a fluid selection directly from the client.

## Build

EMI, REI, Embeddium and Sodium support are excluded from the build. To bring one back, add its library to `dependencies.gradle`.

`.\dev.ps1 build-runtime` publishes the library to `local/maven` before it builds GregTech. It is LGPL-3.0, with EvalEx inside. [Notice](../../mods/modularui/NOTICE.md)
