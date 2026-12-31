// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.block.MaterialBlock;
import com.gregtechceu.gtceu.client.color.GTItemTints;
import dev.gtoceum.core.common.building.BuildingBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** A real client bake check. Run with -Pverify_building=true, without opening or changing a world. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class BuildingModelsTest {
    private static boolean enabled = Boolean.getBoolean("gtoceum.verify.building");

    private BuildingModelsTest() {}

    @SubscribeEvent
    public static void check(ClientTickEvent.Post event) {
        if (!enabled) return;
        var mc = Minecraft.getInstance();
        if (!mc.isGameLoadFinished() || mc.getOverlay() != null) return;
        enabled = false;
        var models = mc.getModelManager();
        var blocks = models.getBlockStateModelSet();
        var random = RandomSource.create(7);
        var parts = new ArrayList<BlockStateModelPart>();
        Set<BlockStateModelPart> checked = Collections.newSetFromMap(new IdentityHashMap<>());
        int states = 0, items = 0, tints = 0;
        for (var entry : BuildingBlocks.entries()) {
            var id = entry.id();
            boolean checkTread = switch (id.getPath()) {
                case "stone_quarter_slab", "glass_quarter_slab", "raw_iron_quarter_slab" -> true;
                default -> false;
            };
            if (models.getItemModel(id) instanceof MissingItemModel || !I18n.exists(entry.block().getDescriptionId())) {
                throw new AssertionError("Missing building item model or name for " + id);
            }
            var icon = new ItemStackRenderState();
            // The title screen has no server-bound component maps. The GameTest checks the real item model ID.
            var components = DataComponentMap.builder().set(DataComponents.ITEM_MODEL, id).build();
            var stack = new ItemStack(Holder.direct(entry.block().asItem(), components));
            mc.getItemModelResolver().updateForTopItem(icon, stack, ItemDisplayContext.GUI, null, null, 0);
            var particle = icon.pickParticleMaterial(random);
            if (icon.isEmpty() || particle == null || particle.sprite().contents().name().getPath().equals("missingno")) {
                throw new AssertionError("Missing inventory texture for " + id);
            }
            items++;
            if (entry.source() instanceof MaterialBlock source) {
                var tint = mc.getBlockColors().getTintSource(entry.block().defaultBlockState(), 0);
                int expected = GTItemTints.opaqueIfRGB(source.material.getLayerARGB(0));
                if (tint == null || tint.color(entry.block().defaultBlockState()) != expected ||
                        GTItemTints.get(entry.block().asItem()) == null) {
                    throw new AssertionError("Missing material color for " + id);
                }
                tints++;
            }
            for (var state : entry.block().getStateDefinition().getPossibleStates()) {
                var model = blocks.get(state);
                if (model == blocks.missingModel()) throw new AssertionError("Missing block state " + state);
                parts.clear();
                model.collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, random, parts);
                if (checkTread) checkTread(state, parts);
                for (var part : parts) {
                    if (!checked.add(part)) continue;
                    for (var quad : part.getQuads(null)) checkQuad(quad, id.toString());
                    for (var side : Direction.values()) {
                        for (var quad : part.getQuads(side)) checkQuad(quad, id.toString());
                    }
                }
                states++;
            }
        }
        if (items == 0 || tints == 0) throw new AssertionError("No building models loaded");
        GtoceumCore.LOGGER.info("Verified {} building item models, {} block states and {} material tints", items, states, tints);
        mc.stop();
    }

    /** Compare the rendered footprint of each rotated corner with the four cells it can occupy. */
    private static void checkTread(BlockState state, List<BlockStateModelPart> parts) {
        float top = state.getValue(StairBlock.HALF) == Half.BOTTOM ? 0.5F : 1.0F;
        var boxes = state.getCollisionShape(BlockAndTintGetter.EMPTY, BlockPos.ZERO).toAabbs();
        for (float x : new float[] {0.25F, 0.75F}) {
            for (float z : new float[] {0.25F, 0.75F}) {
                boolean solid = boxes.stream().anyMatch(b -> b.contains(x, top - 0.25F, z));
                boolean visible = false;
                for (var part : parts) {
                    for (var side : new Direction[] {null, Direction.UP}) {
                        for (var quad : part.getQuads(side)) {
                            if (quad.direction() != Direction.UP) continue;
                            var a = quad.position0();
                            var b = quad.position2();
                            if (Math.abs(a.y() - top) < 0.001 && x > Math.min(a.x(), b.x()) && x < Math.max(a.x(), b.x())
                                    && z > Math.min(a.z(), b.z()) && z < Math.max(a.z(), b.z())) visible = true;
                        }
                    }
                }
                if (solid != visible) throw new AssertionError("Quarter slab mismatch at " + x + "," + z + " for " + state);
            }
        }
    }

    private static void checkQuad(BakedQuad quad, String id) {
        var material = quad.materialInfo();
        var sprite = material.sprite().contents().name().toString();
        if (sprite.equals("minecraft:missingno")) {
            throw new AssertionError("Missing face texture for " + id);
        }
        if ((sprite.equals("minecraft:block/glass") || sprite.endsWith("_stained_glass"))
                && !material.layer().translucent()) {
            throw new AssertionError("Expected a translucent glass face for " + id);
        }
    }
}
