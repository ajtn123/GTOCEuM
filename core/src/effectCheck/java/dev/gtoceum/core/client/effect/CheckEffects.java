// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.effect;

import com.gregtechceu.gtceu.client.renderer.MachineLight;
import com.gregtechceu.gtceu.client.util.RenderBufferHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.imageio.ImageIO;
import java.io.IOException;

/** Feed the actual client meshes to a validating vertex sink. No mod loader, game window or GPU required. */
public final class CheckEffects {

    private CheckEffects() {}

    public static void main(String[] args) throws IOException {
        try (var in = CheckEffects.class.getResourceAsStream("/assets/gtceu/textures/misc/machine_light.png")) {
            require(in != null, "Missing machine light texture in the GregTech artifact");
            var white = ImageIO.read(in);
            for (int y = 0; y < white.getHeight(); y++) {
                for (int x = 0; x < white.getWidth(); x++) {
                    require(white.getRGB(x, y) == -1, "The shader texture changes the vertex tint");
                }
            }
        }

        var stack = new PoseStack();
        stack.mulPose(new Quaternionf().rotationXYZ(0.42F, 0.17F, -0.3F));
        for (var body : Surface.values()) {
            for (int row = 0; row <= body.rows; row++) {
                require(body.tint(body.index(row, 0), 0, 1) == body.tint(body.index(row, body.columns), 0, 1),
                        "Color discontinuity at the longitude seam");
            }
            Mesh nativeMesh = new Mesh(false);
            Shapes.sphere(stack.last(), new MachineLight.Strip(nativeMesh), 1, body, 0);
            nativeMesh.check(body.rows * (2 * body.columns + 4));
            Mesh shaderMesh = new Mesh(true);
            Shapes.sphere(stack.last(), new MachineLight.Strip(shaderMesh, true), 1, body, 0);
            shaderMesh.check(body.rows * body.columns * 4);
            Mesh later = new Mesh(true);
            Shapes.sphere(stack.last(), new MachineLight.Strip(later, true), 1, body, 2);
            later.check(shaderMesh.count);
            require(later.hash != shaderMesh.hash, "Static stellar surface or planet lighting");
        }

        int nativeCount = 0;
        for (boolean textured : new boolean[] { false, true }) {
            Mesh solid = new Mesh(textured);
            var strip = new MachineLight.Strip(solid, textured);
            for (var axis : Direction.Axis.values()) {
                solid.ringAxis = axis;
                RenderBufferHelper.renderRing(new PoseStack(), strip, 0, 0, 0, 6, 0.2F, 10, 64, 0.2F, 0.7F, 1, 1,
                        axis);
            }
            solid.check(3 * 64 * (textured ? 40 : 24));
            Mesh beams = new Mesh(textured);
            RenderBufferHelper.renderLine(textured ? new MachineLight(beams) : beams, stack,
                    new Vector3f(), new Vector3f(0, 1, 0), 0.03F, 0x801fa1fc);
            beams.check(24);
            require(beams.lastColor == 0x801fa1fc, "Assembly-line beam lost color or alpha");
            Mesh first = glow(stack, textured, 0);
            Mesh second = glow(stack, textured, 14.5F);
            first.check(second.count);
            second.check(first.count);
            if (textured) require(first.count * 2 == nativeCount, "Duplicate shader back faces");
            else nativeCount = first.count;
            require(first.hash != second.hash, "Unchanging field");
            System.out.printf("Checked %d %s glow vertices per sample%n", first.count, textured ? "textured" : "native");
        }
        System.out.println("Checked six rotating surfaces, fusion on three axes, light attributes and animated fields");
    }

    private static Mesh glow(PoseStack stack, boolean textured, float tick) {
        Mesh mesh = new Mesh(textured);
        VertexConsumer glow = textured ? new MachineLight(mesh) : mesh;
        PoseStack.Pose pose = stack.last();
        StellarEffects.corona(pose, glow, 1, 0x4090ff, tick * 0.04F);
        StellarEffects.trails(stack, glow, tick);
        StellarEffects.stars(pose, glow, new Quaternionf(), tick);
        StellarEffects.lens(pose, glow, tick);
        StellarEffects.accretion(pose, glow, tick);
        EnergyFields.plasma(pose, glow, 1, tick);
        EnergyFields.solar(pose, glow, 1, tick);
        EnergyFields.engraving(pose, glow, 0x3fa6fc, tick);
        EnergyFields.vortex(pose, glow, 1, tick);
        EnergyFields.fusion(pose, glow, 0x32daca, 4, 1, tick);
        EnergyFields.helix(pose, glow, 0x32daca, 1, tick);
        require(mesh.count % 4 == 0 && mesh.translucent > 0, "Invalid glow quads");
        return mesh;
    }

    private static void require(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }

    private static final class Mesh implements VertexConsumer {

        private final boolean textured;
        private int count, fields, hash, visible, translucent, lastColor;
        private Direction.Axis ringAxis;
        private final Vector3f position = new Vector3f();
        private final Vector3f radial = new Vector3f();

        Mesh(boolean textured) {
            this.textured = textured;
        }

        private void complete() {
            require(fields == (textured ? 31 : 1), "Incomplete or unexpected vertex attributes");
        }

        void check(int expected) {
            complete();
            require(count == expected && visible > 0, "Missing, uncolored or extra vertices");
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count > 0) complete();
            require(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z), "Invalid vertex position");
            position.set(x, y, z);
            count++;
            fields = 0;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return setColor(a << 24 | r << 16 | g << 8 | b);
        }

        @Override
        public VertexConsumer setColor(int color) {
            fields |= 1;
            lastColor = color;
            hash = hash * 31 + color;
            int alpha = color >>> 24;
            if (alpha >= 26 && (color & 0xffffff) != 0xffffff) visible++;
            if (alpha >= 26 && alpha < 255) translucent++;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            int i = (count - 1) & 3;
            require(u == (i < 2 ? 0.25F : 0.75F) && v == (i == 0 || i == 3 ? 0.25F : 0.75F),
                    "Incorrect quad UV winding");
            fields |= 2;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            require((u | v << 16) == OverlayTexture.NO_OVERLAY, "Unexpected overlay");
            fields |= 4;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            require((u | v << 16) == LightCoordsUtil.FULL_BRIGHT, "Dim light map");
            fields |= 8;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            require(Math.abs(x * x + y * y + z * z - 1) < 0.001F, "Invalid normal");
            if (ringAxis != null) {
                radial.set(position);
                switch (ringAxis) {
                    case X -> radial.x = 0;
                    case Y -> radial.y = 0;
                    case Z -> radial.z = 0;
                }
                // The vector from the vertex toward the centerline of the tube must oppose the face normal.
                require(radial.normalize(6).sub(position).dot(x, y, z) < -0.12F, "Inward fusion face");
            }
            fields |= 16;
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            throw new AssertionError("Unexpected line in a machine mesh");
        }
    }
}
