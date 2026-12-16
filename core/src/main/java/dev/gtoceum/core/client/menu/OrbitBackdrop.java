// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.menu;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class OrbitBackdrop {
    private static final long START = System.nanoTime();
    private static final RenderPipeline ORBIT = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(GtoceumCore.id("pipeline/orbit"))
            .withFragmentShader(GtoceumCore.id("core/orbit"))
            .build();

    private OrbitBackdrop() {}

    @SubscribeEvent
    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(ORBIT);
    }

    public static void draw(GuiGraphicsExtractor graphics) {
        // World time stops in menus. Pass a shared 12-minute clock in the quad's RGB bytes.
        int millis = (int) (((System.nanoTime() - START) / 1_000_000L) % 720_000);
        graphics.fill(ORBIT, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xff000000 | millis);
    }
}
