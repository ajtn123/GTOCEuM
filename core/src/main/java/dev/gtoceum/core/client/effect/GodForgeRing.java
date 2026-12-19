// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/GodForgeMachine.java and
//   src/main/java/com/gtocore/client/renderer/machine/GodforgeRenderer.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The ring's mesh is taken from the placed blocks instead of a copy of the structure. A stopped ring turns on
//   to the next half turn instead of back.
package dev.gtoceum.core.client.effect;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.client.util.RenderUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.machine.multiblock.noenergy.GodForgeMachine;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The spinning ring of a running God Forge. The ring is the part of the structure at least {@link #FIRST} blocks behind
 * the controller. While it turns, this client draws it as a mesh and shows air in its place; the blocks on the server
 * stay where they are, and come back on the client when the ring stops.
 */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class GodForgeRing {

    static final int FIRST = 59, LAST = 185, CENTER = (FIRST + LAST) / 2;
    private static final int ROWS = 13, COLUMNS = 63;
    /** The blocks of the ring in god_forge.mbs. */
    public static final int BLOCKS = 6045;

    private static final Map<BlockPos, GodForgeRing> RINGS = new HashMap<>();
    /** When to look for the blocks of a ring again that was not fully loaded. */
    private static final Map<BlockPos, Long> RETRY = new HashMap<>();

    private final Level level;
    private final Direction back;
    private final LongArrayList positions = new LongArrayList();
    private final List<BlockState> states = new ArrayList<>();
    /** For each quad: its normal, then four times x, y, z, u, v. */
    private final FloatArrayList mesh = new FloatArrayList();
    private final List<Integer> colors = new ArrayList<>();
    private int angle;
    private boolean moving = true;

    private GodForgeRing(Level level, Direction back) {
        this.level = level;
        this.back = back;
    }

    static boolean turning(MetaMachine machine) {
        return machine instanceof GodForgeMachine && RINGS.containsKey(machine.getBlockPos());
    }

    /** How many rings turn now, for tests. */
    public static int turning() {
        return RINGS.size();
    }

    static void draw(GodForgeMachine machine, float partialTick, PoseStack stack, MultiBufferSource buffer) {
        var ring = RINGS.get(machine.getBlockPos());
        if (ring == null) {
            if (machine.isFormed() && machine.isActive()) start(machine);
            return;
        }
        ring.draw(partialTick, stack, buffer);
    }

    private static Set<Block> blocks() {
        Set<Block> blocks = new HashSet<>(List.of(GTOBlocks.SINGULARITY_REINFORCED_STELLAR_SHIELDING_CASING.get(),
                GTOBlocks.CELESTIAL_MATTER_GUIDANCE_CASING.get(),
                GTOBlocks.BOUNDLESS_GRAVITATIONALLY_SEVERED_STRUCTURE_CASING.get(),
                GTOBlocks.TRANSCENDENTALLY_AMPLIFIED_MAGNETIC_CONFINEMENT_CASING.get(),
                GTOBlocks.STELLAR_ENERGY_SIPHON_CASING.get(),
                GTOBlocks.SPATIALLY_TRANSCENDENT_GRAVITATIONAL_LENS_BLOCK.get()));
        for (var modulator : BlockMap.GRAVITONFLOWMAP.values()) blocks.add((Block) modulator.get());
        return blocks;
    }

    private static void start(GodForgeMachine machine) {
        var level = machine.getLevel();
        var origin = machine.getBlockPos();
        if (level == null || level != Minecraft.getInstance().level ||
                level.getGameTime() < RETRY.getOrDefault(origin, 0L)) return;
        var ring = new GodForgeRing(level, MachineEffect.relative(machine, RelativeDirection.BACK));
        var up = MachineEffect.relative(machine, RelativeDirection.UP);
        var left = MachineEffect.relative(machine, RelativeDirection.LEFT);
        var blocks = blocks();
        for (int depth = FIRST; depth <= LAST; depth++) {
            for (int row = -ROWS; row <= ROWS; row++) {
                for (int column = -COLUMNS; column <= COLUMNS; column++) {
                    var pos = origin.relative(ring.back, depth).relative(up, row).relative(left, column);
                    var state = level.getBlockState(pos);
                    if (!blocks.contains(state.getBlock())) continue;
                    ring.positions.add(pos.asLong());
                    ring.states.add(state);
                }
            }
        }
        // A part of it lies in chunks this client has not received.
        if (ring.states.size() < BLOCKS) {
            RETRY.put(origin.immutable(), level.getGameTime() + 100);
            return;
        }
        RETRY.remove(origin);
        ring.build(origin.relative(ring.back, CENTER));
        ring.hide();
        RINGS.put(origin.immutable(), ring);
    }

    private void build(BlockPos center) {
        var inside = new LongOpenHashSet(positions);
        var random = RandomSource.create();
        List<BlockStateModelPart> parts = new ArrayList<>();
        for (int i = 0; i < states.size(); i++) {
            var pos = BlockPos.of(positions.getLong(i));
            var state = states.get(i);
            var offset = pos.subtract(center);
            parts.clear();
            random.setSeed(state.getSeed(pos));
            RenderUtil.getBlockStateModel(state).collectParts(Minecraft.getInstance().level, pos, state, random, parts);
            for (var part : parts) {
                for (var quad : part.getQuads(null)) add(quad, offset);
                for (var side : Direction.values()) {
                    if (inside.contains(pos.relative(side).asLong())) continue;
                    for (var quad : part.getQuads(side)) add(quad, offset);
                }
            }
        }
    }

    private void add(BakedQuad quad, BlockPos offset) {
        var normal = quad.direction().getUnitVec3i();
        mesh.add(normal.getX());
        mesh.add(normal.getY());
        mesh.add(normal.getZ());
        for (int vertex = 0; vertex < 4; vertex++) {
            var at = quad.position(vertex);
            mesh.add(at.x() + offset.getX() - 0.5F);
            mesh.add(at.y() + offset.getY() - 0.5F);
            mesh.add(at.z() + offset.getZ() - 0.5F);
            mesh.add(UVPair.unpackU(quad.packedUV(vertex)));
            mesh.add(UVPair.unpackV(quad.packedUV(vertex)));
            colors.add(quad.bakedColors().color(vertex));
        }
    }

    private void draw(float partialTick, PoseStack stack, MultiBufferSource buffer) {
        stack.pushPose();
        stack.translate(0.5F + back.getStepX() * CENTER, 0.5F + back.getStepY() * CENTER,
                0.5F + back.getStepZ() * CENTER);
        stack.mulPose(new org.joml.Quaternionf().rotationAxis(
                (float) Math.toRadians(angle + (moving ? partialTick : 0)), back.getStepX(), back.getStepY(),
                back.getStepZ()));
        var pose = stack.last();
        var quads = buffer.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        var normal = new Vector3f();
        var point = new Vector3f();
        float[] data = mesh.elements();
        for (int at = 0, quad = 0; at < mesh.size(); at += 23, quad++) {
            pose.transformNormal(data[at], data[at + 1], data[at + 2], normal);
            pose.pose().transformPosition(data[at + 3], data[at + 4], data[at + 5], point);
            // The camera is at the origin, so this face shows its back.
            if (normal.dot(point) >= 0) continue;
            for (int vertex = 0; vertex < 4; vertex++) {
                int from = at + 3 + vertex * 5;
                if (vertex > 0)
                    pose.pose().transformPosition(data[from], data[from + 1], data[from + 2], point);
                quads.addVertex(point.x, point.y, point.z, colors.get(quad * 4 + vertex), data[from + 3],
                        data[from + 4], OverlayTexture.NO_OVERLAY, LightCoordsUtil.FULL_BRIGHT, normal.x, normal.y,
                        normal.z);
            }
        }
        stack.popPose();
    }

    private void hide() {
        for (int i = 0; i < states.size(); i++) {
            var pos = BlockPos.of(positions.getLong(i));
            if (level.getBlockState(pos) == states.get(i))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private void show() {
        for (int i = 0; i < states.size(); i++) {
            var pos = BlockPos.of(positions.getLong(i));
            if (level.isLoaded(pos) && level.getBlockState(pos).isAir())
                level.setBlock(pos, states.get(i), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            RINGS.clear();
            RETRY.clear();
            return;
        }
        if (minecraft.isPaused()) return;
        var rings = RINGS.entrySet().iterator();
        while (rings.hasNext()) {
            var entry = rings.next();
            var ring = entry.getValue();
            if (ring.level != minecraft.level) {
                rings.remove();
                continue;
            }
            var machine = MetaMachine.getMachine(ring.level, entry.getKey()) instanceof GodForgeMachine forge ? forge :
                    null;
            boolean formed = machine != null && machine.isFormed();
            if (formed && (machine.isActive() || ring.angle % 180 != 0)) {
                ring.angle = (ring.angle + 1) % 360;
                // Chunks that came back brought their blocks with them.
                if (ring.level.getGameTime() % 40 == 0) ring.hide();
            } else {
                ring.show();
                rings.remove();
            }
        }
    }
}
