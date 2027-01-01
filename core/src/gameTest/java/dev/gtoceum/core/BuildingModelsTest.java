// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.block.MaterialBlock;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.item.TagPrefixItem;
import com.gregtechceu.gtceu.client.color.GTItemTints;
import dev.gtoceum.core.client.CoreClientEvents;
import dev.gtoceum.core.common.building.BuildingBlocks;
import dev.gtoceum.core.common.building.BuildingFamily.Form;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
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
        checkMasonry(mc);
        checkGlassPlates();
        checkChromatic(mc, random);
        for (var entry : BuildingBlocks.entries()) {
            var id = entry.id();
            String[] faces = switch (entry.form()) {
                case BLOCK, STAIRS, SLAB, VERTICAL_SLAB, QUARTER_SLAB, WALL ->
                        entry.family().surface().contains(",") ? entry.family().surface().split(",") : null;
                default -> null;
            };
            boolean checkTread = switch (id.getPath()) {
                case "stone_quarter_slab", "glass_quarter_slab", "raw_iron_quarter_slab" -> true;
                default -> false;
            };
            if (models.getItemModel(id) instanceof MissingItemModel || !I18n.exists(entry.block().getDescriptionId())) {
                throw new AssertionError("Missing building item model or name for " + id);
            }
            var sprite = icon(mc, random, entry.block().asItem());
            if (entry.family().name().equals("chromatic_glass")) {
                checkAnimated(sprite, "block/chromatic_glass");
                checkName(mc, entry.block().getName().getString());
            }
            items++;
            if (entry.source() instanceof MaterialBlock source && entry.family().surface().equals("material")) {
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
                    for (var quad : part.getQuads(null)) checkQuad(quad, id.toString(), faces, state);
                    for (var side : Direction.values()) {
                        for (var quad : part.getQuads(side)) checkQuad(quad, id.toString(), faces, state);
                    }
                }
                states++;
            }
        }
        if (items == 0 || tints == 0) throw new AssertionError("No building models loaded");
        GtoceumCore.LOGGER.info("Verified {} building item models, {} block states and {} material tints", items, states, tints);
        mc.stop();
    }

    private static SpriteContents icon(Minecraft mc, RandomSource random, Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        var icon = new ItemStackRenderState();
        // The title screen has no server-bound component maps. The GameTest checks the real item model ID.
        var components = DataComponentMap.builder().set(DataComponents.ITEM_MODEL, id).build();
        var stack = new ItemStack(Holder.direct(item, components));
        mc.getItemModelResolver().updateForTopItem(icon, stack, ItemDisplayContext.GUI, null, null, 0);
        var particle = icon.pickParticleMaterial(random);
        if (icon.isEmpty() || particle == null || particle.sprite().contents().name().getPath().equals("missingno")) {
            throw new AssertionError("Missing inventory texture for " + id);
        }
        return particle.sprite().contents();
    }

    /** Compare the actual atlas pixels, including polished parents, caps and animated frames. */
    private static void checkMasonry(Minecraft mc) {
        var atlas = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        var surfaces = new HashMap<Identifier, String[]>();
        var checked = new HashSet<Identifier>();
        for (var entry : BuildingBlocks.entries()) {
            var family = entry.family();
            if (entry.form() != Form.BLOCK) {
                if (!family.forms().contains(Form.BLOCK)) {
                    surfaces.computeIfAbsent(family.source(), key -> family.surface().split(","));
                }
                continue;
            }
            String[] targets = family.surface().split(",");
            surfaces.put(entry.id(), targets);
            String name = family.name();
            if (!targets[0].startsWith("gtoceum_core:block/building/")) continue;
            boolean weathered = name.startsWith("cracked_") || name.startsWith("mossy_");
            for (int i = 0; i < targets.length; i++) {
                var id = Identifier.parse(targets[i]);
                if (mc.getResourceManager().getResource(SpriteSource.TEXTURE_ID_CONVERTER.idToFile(id)).isPresent()) continue;
                if (!checked.add(id)) continue;
                String[] originals = surfaces.get(family.source());
                if (originals == null || originals.length != targets.length) throw new AssertionError("Missing faces " + name);
                var base = atlas.getSprite(Identifier.parse(originals[i])).contents();
                var result = atlas.getSprite(id).contents();
                var before = base.getOriginalImage();
                var after = result.getOriginalImage();
                if (!id.equals(result.name()) || before.getWidth() != after.getWidth() || before.getHeight() != after.getHeight()
                        || base.width() != result.width() || base.height() != result.height()
                        || !base.getUniqueFrames().equals(result.getUniqueFrames())) {
                    throw new AssertionError("Mismatched masonry sprite " + id + " on " + base.name());
                }
                if (Boolean.getBoolean("gtoceum.verify.pastoral")) PastoralModelsTest.checkPaint(mc, base, result);
                int changed = 0;
                for (int y = 0; y < before.getHeight(); y++) {
                    for (int x = 0; x < before.getWidth(); x++) {
                        int a = before.getPixel(x, y), b = after.getPixel(x, y);
                        if (ARGB.alpha(a) != ARGB.alpha(b)) throw new AssertionError("Opacity changed " + id);
                        if (name.startsWith("mossy_") && ARGB.blue(b) > Math.max(115, ARGB.blue(a))) {
                            throw new AssertionError("Moss color overflow " + id);
                        }
                        if (a != b) changed++;
                    }
                }
                if (changed == 0 || (weathered && changed * 2 > before.getWidth() * before.getHeight())) {
                    throw new AssertionError("Unexpected coverage on " + id + ", changed pixels " + changed);
                }
            }
        }
        if (checked.isEmpty()) throw new AssertionError("No masonry sprites found");
        GtoceumCore.LOGGER.info("Verified {} masonry sprites and their parent textures", checked.size());
    }

    private static void checkGlassPlates() {
        String key = "gtoceum_core.building.glass_plate";
        if (!I18n.exists(key)) throw new AssertionError("Missing glass plate tooltip");
        for (String id : List.of("gtceu:glass_plate", "gtoceum_core:chromatic_glass_plate",
                "gtoceum_core:mana_glass_plate", "gtoceum_core:elf_glass_plate",
                "minecraft:glass_pane", "gtoceum_core:chromatic_glass_pane")) {
            var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow();
            var stack = new ItemStack(Holder.direct(item, DataComponentMap.EMPTY));
            var lines = new ArrayList<Component>();
            CoreClientEvents.onTooltip(new ItemTooltipEvent(stack, null, lines, TooltipFlag.NORMAL, Item.TooltipContext.EMPTY));
            if (lines.stream().anyMatch(c -> c.getString().equals(I18n.get(key))) != id.endsWith("_plate")) {
                throw new AssertionError("Incorrect glass plate tooltip for " + id);
            }
        }
    }

    private static void checkChromatic(Minecraft mc, RandomSource random) {
        var glass = GTOMaterials.ChromaticGlass.value();
        var base = BuiltInRegistries.BLOCK.getValue(GtoceumCore.id("chromatic_glass_block"));
        checkName(mc, base.getName().getString());
        var surface = icon(mc, random, base.asItem());
        checkAnimated(surface, "block/chromatic_glass");
        checkGlassPixels(surface);
        var parts = new ArrayList<BlockStateModelPart>();
        var state = base.defaultBlockState();
        mc.getModelManager().getBlockStateModelSet().get(state)
                .collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, random, parts);
        for (var face : Direction.values()) {
            var quad = parts.getFirst().getQuads(face).getFirst();
            checkQuad(quad, "gtoceum_core:chromatic_glass_block", null, state);
        }
        int count = 0;
        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof TagPrefixItem form) || form.material != glass) continue;
            checkName(mc, form.getDescription().getString());
            checkAnimated(icon(mc, random, item), "item/" + BuiltInRegistries.ITEM.getKey(item).getPath() + "_layer0");
            count++;
        }
        if (count == 0) throw new AssertionError("Missing chromatic glass material items");
        for (var key : List.of(FluidStorageKeys.LIQUID, FluidStorageKeys.PLASMA)) {
            var fluid = glass.getFluid(key);
            checkName(mc, fluid.getFluidType().getDescription().getString());
            var model = mc.getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
            var expected = "block/chromatic_glass_" + (key == FluidStorageKeys.LIQUID ? "liquid" : "plasma");
            checkAnimated(model.stillMaterial().sprite().contents(), expected);
            checkAnimated(model.flowingMaterial().sprite().contents(), expected);
        }
        GtoceumCore.LOGGER.info("Verified chromatic glass, {} material items, liquid and plasma in {}",
                count, mc.getLanguageManager().getSelected());
    }

    private static void checkName(Minecraft mc, String name) {
        if (mc.getLanguageManager().getSelected().equals("zh_cn") && !name.contains("虹彩玻璃")) {
            throw new AssertionError("Unexpected chromatic glass translation: " + name);
        }
    }

    private static void checkAnimated(SpriteContents sprite, String expected) {
        if (!sprite.name().equals(GtoceumCore.id(expected)) || !sprite.isAnimated() || sprite.getUniqueFrames().size() < 6) {
            throw new AssertionError("Expected animated " + expected + ", got " + sprite);
        }
    }

    /** Confirm that the generated frames change hue without filling in the clear parts of GT's glass mask. */
    private static void checkGlassPixels(SpriteContents sprite) {
        var image = sprite.getOriginalImage();
        boolean clear = false, changes = false;
        for (int y = 0; y < sprite.height(); y++) {
            for (int x = 0; x < sprite.width(); x++) {
                int pixel = image.getPixel(x, y);
                if (ARGB.alpha(pixel) == 0) clear = true;
                for (int frame : sprite.getUniqueFrames()) {
                    int current = image.getPixel(x, y + frame * sprite.height());
                    if (ARGB.alpha(pixel) != ARGB.alpha(current)) throw new AssertionError("Glass opacity changed");
                    if (ARGB.alpha(pixel) > 0 && pixel != current) changes = true;
                }
            }
        }
        if (!clear || !changes) throw new AssertionError("Expected a transparent, color-changing glass sprite");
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

    private static void checkQuad(BakedQuad quad, String id, String[] faces, BlockState state) {
        var material = quad.materialInfo();
        var sprite = material.sprite().contents().name().toString();
        if (sprite.equals("minecraft:missingno")) {
            throw new AssertionError("Missing face texture for " + id);
        }
        if (faces != null) {
            // The vanilla stair blockstate flips the entire model for the upper half.
            boolean flipped = state.hasProperty(StairBlock.HALF) && state.getValue(StairBlock.HALF) == Half.TOP;
            String expected = switch (quad.direction()) {
                case UP -> faces[flipped ? 2 : 1];
                case DOWN -> faces[flipped ? 1 : 2];
                default -> faces[0];
            };
            if (!sprite.equals(expected)) {
                throw new AssertionError(state + " " + quad.direction() + " expected " + expected + ", got " + sprite);
            }
        }
        if (id.startsWith("gtoceum_core:chromatic_glass_")) {
            checkAnimated(material.sprite().contents(), "block/chromatic_glass");
        }
        if ((sprite.equals("minecraft:block/glass") || sprite.endsWith("_stained_glass")
                || sprite.equals("gtoceum_core:block/chromatic_glass"))
                && !material.layer().translucent()) {
            throw new AssertionError("Expected a translucent glass face for " + id);
        }
    }
}
