// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gtoceum.core.integration.magic.LargeManaPool;
import dev.gtoceum.core.integration.magic.LargeManaPoolEntity;
import dev.gtoceum.core.integration.magic.ManaPools;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.jspecify.annotations.Nullable;
import velrondevs.botania.api.BotaniaClientCapabilities;
import velrondevs.botania.api.mana.PoolOverlayProvider;
import velrondevs.botania.client.core.handler.ClientTickHandler;
import velrondevs.botania.client.core.helper.RenderHelper;
import velrondevs.botania.client.render.block_entity.BotaniaBlockEntityRenderer;
import velrondevs.botania.client.render.block_entity.ManaPoolBlockEntityRenderer;
import velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import velrondevs.botania.common.helper.VecHelper;
import velrondevs.botania.common.item.material.MysticalPetalItem;

import java.util.List;

/** Water, dyes and the wand display of the core's mana pools. Loaded only with Botania installed. */
final class ManaPoolClient {
    private ManaPoolClient() {}

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ManaPools.LARGE_ENTITY.get(), context -> new Water());
        event.registerBlockEntityRenderer(ManaPools.LAURERIL_ENTITY.get(), ManaPoolBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ManaPools.FLUIX_ENTITY.get(), ManaPoolBlockEntityRenderer::new);
    }

    static void displays(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(BotaniaClientCapabilities.WAND_HUD, ManaPools.LAURERIL_ENTITY.get(),
                (pool, context) -> new ManaPoolBlockEntity.WandHud(pool));
        event.registerBlockEntity(BotaniaClientCapabilities.WAND_HUD, ManaPools.FLUIX_ENTITY.get(),
                (pool, context) -> new ManaPoolBlockEntity.WandHud(pool));
        event.registerBlockEntity(BotaniaClientCapabilities.WAND_HUD, ManaPools.LARGE_ENTITY.get(), (pool, context) -> {
            var core = pool.core();
            return core == null ? null : new ManaPoolBlockEntity.WandHud(core);
        });
    }

    static void dyes(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return -1;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return level.getBlockEntity(pos) instanceof ManaPoolBlockEntity pool ? pool.getColor()
                        .map(color -> ARGB.opaque(MysticalPetalItem.getPetalLikeColor(color))).orElse(-1) : -1;
            }
        }), ManaPools.LAURERIL.get(), ManaPools.FLUIX.get(), ManaPools.LARGE.get(), ManaPools.LARGE_LAURERIL.get());
    }

    /** Draws the water of one unit from its center, and the catalyst's mark over the center. */
    private static final class Water extends BotaniaBlockEntityRenderer<LargeManaPoolEntity> {
        private final TextureAtlasSprite water = RenderHelper.blockSprite(Identifier.parse("botania:block/mana_water"));

        @Override
        public AABB getRenderBoundingBox(LargeManaPoolEntity pool) {
            return new AABB(pool.getBlockPos()).inflate(1, 0, 1);
        }

        @Override
        protected void render(@Nullable LargeManaPoolEntity pool, float partialTicks, PoseStack pose,
                              MultiBufferSource buffers, SubmitNodeCollector collector, int light, int overlay) {
            if (pool == null || pool.getLevel() == null || !LargeManaPool.isCore(pool.getBlockState())) return;
            var level = pool.getLevel();
            var core = pool.getBlockPos();
            if (level.getBlockState(core.below()).getBlock() instanceof PoolOverlayProvider catalyst) {
                float alpha = (float) ((Math.sin((ClientTickHandler.ticksInGame + partialTicks) / 20) + 1) * 0.3 + 0.2);
                layer(pose, 0, 0, LargeManaPoolEntity.surface(0), () -> RenderHelper.renderIconCropped(pose,
                        buffers.getBuffer(RenderHelper.ICON_OVERLAY), 0, 0, 16, 16,
                        RenderHelper.blockSprite(catalyst.getIcon(level, core)), 0xFFFFFF, alpha, light));
            }
            float fill = pool.fill();
            if (fill <= 0) return;
            for (var cell : LargeManaPool.cells(core)) {
                var state = level.getBlockState(cell);
                if (!state.is(pool.getBlockState().getBlock())) continue;
                int dx = cell.getX() - core.getX(), dz = cell.getZ() - core.getZ();
                boolean x = state.getValue(LargeManaPool.MERGED_X), z = state.getValue(LargeManaPool.MERGED_Z);
                int rim = LargeManaPool.RIM;
                layer(pose, dx, dz, LargeManaPoolEntity.surface(fill), () -> RenderHelper.renderIconCropped(pose,
                        buffers.getBuffer(RenderHelper.MANA_POOL_WATER),
                        dx < 0 && !x ? rim : 0, dz < 0 && !z ? rim : 0, dx > 0 && !x ? 16 - rim : 16, dz > 0 && !z ? 16 - rim : 16,
                        water, 0xFFFFFF, 1, light));
            }
        }

        private static void layer(PoseStack pose, int dx, int dz, float height, Runnable draw) {
            pose.pushPose();
            pose.translate(dx, height, dz);
            pose.mulPose(VecHelper.rotateX(90));
            draw.run();
            pose.popPose();
        }
    }
}
