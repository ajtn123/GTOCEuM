// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.GTCEu;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.mining.MinePlan;
import dev.gtoceum.core.api.mining.PitMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A bridge on two rails, a travelling winch and the head that made the last successful cut. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class PitRenderer {
    private static final int STEEL = 0xff475765, CABLE = 0xff222932, PAINT = 0xffe8a32e, LAMP = 0xffffedb7;
    private static final int FILL = 0xff54c7ae;
    private static final Map<UUID, Travel> ACTIVE = new HashMap<>();
    private static Travel outline;

    private PitRenderer() {}

    private record Travel(PitMotion motion, Vec3 from, long tick) {
        Vec3 at(double now) {
            double t = Math.clamp((now - tick) / 5.0, 0.0, 1.0);
            return from.lerp(Vec3.atCenterOf(motion.face()), t);
        }
    }

    public static void accept(PitMotion motion) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        var face = Vec3.atCenterOf(motion.face());
        if (motion.kind() == PitMotion.Kind.PIT_OUTLINE || motion.kind() == PitMotion.Kind.SHAFT_OUTLINE) {
            outline = new Travel(motion, face, now);
            return;
        }
        var last = ACTIVE.get(motion.id());
        var from = last == null || now - last.tick > 15 ? face : last.at(now);
        ACTIVE.put(motion.id(), new Travel(motion, from, now));
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        ACTIVE.clear();
        outline = null;
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        if (outline == null && ACTIVE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long tick = mc.level.getGameTime();
        if (outline != null && tick - outline.tick > 200) outline = null;
        ACTIVE.values().removeIf(travel -> tick - travel.tick > 30);
        double now = tick + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (outline != null) submit(event, outline, now, true);
        for (var travel : ACTIVE.values()) submit(event, travel, now, false);
    }

    private static void submit(SubmitCustomGeometryEvent event, Travel travel, double now, boolean preview) {
        var motion = travel.motion;
        var camera = event.getLevelRenderState().cameraRenderState.pos;
        var centre = Vec3.atCenterOf(motion.centre());
        var offset = centre.subtract(camera);
        if (Math.max(Math.abs(offset.x), Math.abs(offset.z)) > motion.radius() + 96) return;
        var stack = event.getPoseStack();
        stack.pushPose();
        stack.translate(offset);
        var delta = travel.at(now).subtract(centre);
        event.getSubmitNodeCollector().submitCustomGeometry(stack,
                RenderTypes.entityCutout(GTCEu.id("textures/misc/machine_light.png"), false), (pose, vertices) -> {
                    var draw = new Draw(pose, vertices);
                    if (preview) draw.outline(motion);
                    else draw.bridge(motion, delta, (float) (now % 360));
                });
        stack.popPose();
    }

    private static final Direction[] FACES = {Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN,
            Direction.EAST, Direction.WEST};
    private static final int[][] CORNERS = {{0, 2, 3, 1}, {4, 5, 7, 6}, {2, 6, 7, 3}, {0, 1, 5, 4},
            {1, 3, 7, 5}, {0, 4, 6, 2}};

    private static final class Draw {
        private final PoseStack stack = new PoseStack();
        private final VertexConsumer vertices;

        Draw(PoseStack.Pose pose, VertexConsumer vertices) {
            stack.last().set(pose);
            this.vertices = vertices;
        }

        void outline(PitMotion motion) {
            int height = motion.face().getY() - motion.centre().getY();
            int r = motion.radius();
            frame(r + 0.5f, 0.58f, FILL);
            if (motion.kind() == PitMotion.Kind.PIT_OUTLINE) {
                r -= Math.abs(height) / MinePlan.BENCH * MinePlan.SETBACK;
            }
            frame(r + 0.5f, height - 0.48f, PAINT);
            for (int side = -1; side <= 1; side += 2) {
                for (int end = -1; end <= 1; end += 2) {
                    box(side * (motion.radius() + 0.5f), 1.45f, end * (motion.radius() + 0.5f),
                            0.14f, 2, 0.14f, FILL);
                }
            }
        }

        void frame(float r, float y, int color) {
            for (int side = -1; side <= 1; side += 2) {
                box(side * r, y, 0, 0.09f, 0.09f, r * 2, color);
                box(0, y, side * r, r * 2, 0.09f, 0.09f, color);
            }
        }

        void bridge(PitMotion motion, Vec3 delta, float time) {
            float span = motion.radius() + 1;
            float x = (float) delta.x, y = (float) delta.y, z = (float) delta.z;
            boolean fill = motion.kind() == PitMotion.Kind.CHUTE;
            int paint = fill ? FILL : PAINT;
            for (int side = -1; side <= 1; side += 2) {
                float end = side * span;
                box(end, 0.6f, 0, 0.38f, 0.2f, span * 2, STEEL);
                box(end, 0.91f, z, 0.71f, 0.45f, 2.8f, CABLE);
                box(end, 2.12f, z, 0.6f, 2.26f, 1, paint);
                box(end, 3.7f, z, 0.68f, 0.23f, 1.3f, LAMP);
                box(0, 3.17f, z + side * 0.47f, span * 2 + 0.7f, 0.64f, 0.33f, STEEL);
                box(0, 3.52f, z + side * 0.47f, span * 2 + 0.7f, 0.1f, 0.39f, paint);
                box(x + side * 0.28f, (y + 3.6f) / 2, z, 0.065f, 2.1f - y, 0.065f, CABLE);
            }
            box(x, 3.8f, z, 1.8f, 0.59f, 1.67f, paint);
            box(x, 2.86f, z, 1.13f, 0.52f, 1.39f, CABLE);
            box(x, 4.25f, z, 1.04f, 0.35f, 1.2f, STEEL);
            box(x, 4.55f, z, 0.23f, 0.25f, 0.23f, LAMP);
            stack.translate(x, y + 0.74f, z);
            box(0, 0.35f, 0, 0.80f, 0.38f, 0.75f, paint);
            if (fill) {
                box(0, (2 - y) / 2, 0, 0.38f, 2 - y, 0.38f, STEEL);
                box(0, 0, 0, 1.15f, 0.45f, 1.15f, FILL);
                box(0, -0.28f, 0, 0.77f, 0.14f, 0.77f, CABLE);
            } else if (motion.kind() == PitMotion.Kind.WHEEL) {
                stack.mulPose(Axis.ZP.rotationDegrees(time * 9));
                box(0, 0, 0, 0.4f, 0.4f, 1.07f, STEEL);
                for (int blade = 0; blade < 8; blade++) {
                    box(0, 0.38f, 0, 0.14f, 0.69f, 0.32f, CABLE);
                    box(0, 0.71f, 0, 0.38f, 0.24f, 0.85f, PAINT);
                    box(0.17f, 0.81f, 0, 0.12f, 0.15f, 0.94f, STEEL);
                    stack.mulPose(Axis.ZP.rotationDegrees(45));
                }
            } else {
                float angle = 12 + (float) Math.sin(time * Math.PI / 10) * 12;
                for (int side = -1; side <= 1; side += 2) {
                    if (motion.kind() == PitMotion.Kind.SHOVEL && side == 1) continue;
                    stack.pushPose();
                    stack.mulPose(Axis.ZP.rotationDegrees(side * angle));
                    box(side * 0.32f, -0.12f, 0, 0.19f, 0.84f, 0.95f, STEEL);
                    box(side * 0.17f, -0.49f, 0, 0.50f, 0.17f, 0.95f, paint);
                    stack.popPose();
                }
            }
        }

        private void box(float x, float y, float z, float width, float height, float depth, int color) {
            var pose = stack.last();
            for (int i = 0; i < FACES.length; i++) {
                var normal = FACES[i];
                for (int corner : CORNERS[i]) {
                    vertices.addVertex(pose, x + ((corner & 1) - 0.5f) * width,
                                    y + ((corner >> 1 & 1) - 0.5f) * height,
                                    z + ((corner >> 2) - 0.5f) * depth)
                            .setColor(color).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(LightCoordsUtil.FULL_BRIGHT)
                            .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
                }
            }
        }
    }
}
