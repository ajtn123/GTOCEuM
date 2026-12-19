// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: the machine renderers in src/main/java/com/gtocore/client/renderer/machine and their effects in
//   src/main/java/com/gtocore/client/renderer/fx
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - One GregTech Modern 8 dynamic render draws all of them. Places, sizes and speeds are GTOCore's.
// - Stars and planets are coloured spheres instead of GTOCore's models and textures. The screen space shaders and GPU
//   particles are glowing meshes.
// - GTOCore's Spire spins faster the longer the world runs; here its speed is constant. The rainbow rings around the
//   Kerr-Newman Homogenizer are off upstream and are not ported.
package dev.gtoceum.core.client.effect;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.client.renderer.GTRenderTypes;
import com.gregtechceu.gtceu.client.renderer.block.FluidBlockRenderer;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRender;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRenderType;
import com.gregtechceu.gtceu.client.util.LevelTintGetter;
import com.gregtechceu.gtceu.client.util.RenderBufferHelper;
import com.gregtechceu.gtceu.client.util.RenderUtil;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.machine.generator.WindMillTurbineMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.AdvancedFusionReactorMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.PigmentMixerMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.miner.DigitalMiner;
import dev.gtoceum.core.common.machine.multiblock.noenergy.GodForgeMachine;
import dev.gtoceum.core.common.machine.multiblock.part.BallHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.water.WaterPurificationPlantMachine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** What a GTO machine shows around itself while it works. */
public final class MachineEffect extends DynamicRender<MetaMachine, MachineEffect> {

    public static final MapCodec<MachineEffect> CODEC =
            EffectKind.CODEC.fieldOf("effect").xmap(MachineEffect::new, effect -> effect.kind);
    public static final DynamicRenderType<MetaMachine, MachineEffect> TYPE = new DynamicRenderType<>(CODEC);

    private static final Map<MetaMachine, Fade> FADES = new WeakHashMap<>();

    private final EffectKind kind;

    public MachineEffect(EffectKind kind) {
        this.kind = kind;
    }

    /** The effect with a name, for machine definitions. */
    public static DynamicRender<?, ?> of(String kind) {
        return new MachineEffect(EffectKind.valueOf(kind.toUpperCase(Locale.ROOT)));
    }

    @Override
    public DynamicRenderType<MetaMachine, MachineEffect> getType() {
        return TYPE;
    }

    @Override
    public int getViewDistance() {
        return kind.viewDistance;
    }

    @Override
    public boolean shouldRenderOffScreen(MetaMachine machine) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(MetaMachine machine) {
        var area = machine instanceof DigitalMiner miner ? miner.shownArea() : null;
        return area != null ? area : new AABB(machine.getBlockPos()).inflate(kind.reach);
    }

    @Override
    public boolean shouldRender(MetaMachine machine, Vec3 cameraPos) {
        return (shown(machine) || FADES.containsKey(machine) || GodForgeRing.turning(machine)) &&
                super.shouldRender(machine, cameraPos);
    }

    private boolean shown(MetaMachine machine) {
        return switch (kind) {
            case SPIRE -> machine instanceof MultiblockControllerMachine spire && spire.isFormed();
            case MINING_AREA -> machine instanceof DigitalMiner miner && miner.isFormed() && miner.shownArea() != null;
            case LINK_RANGE -> machine instanceof WaterPurificationPlantMachine plant && plant.isFormed() &&
                    plant.isRangeShown();
            case WIND_MILL -> machine instanceof WindMillTurbineMachine mill && mill.blades() >= 0;
            case GRIND_BALLS -> machine instanceof BallHatchPartMachine hatch && hatch.isFormed();
            case FUSION, ELEVATOR, GREAT_ELEVATOR, ENGRAVING, SOLAR_STORM, PIGMENTS -> working(machine);
            default -> machine instanceof WorkableMultiblockMachine workable && workable.isFormed() &&
                    workable.isActive();
        };
    }

    private static boolean working(MetaMachine machine) {
        return machine instanceof WorkableMultiblockMachine workable && workable.isFormed() &&
                workable.getRecipeLogic().isWorking();
    }

    @Override
    public void render(MetaMachine machine, float partialTick, PoseStack stack, MultiBufferSource buffer, int light,
                       int overlay) {
        float tick = machine.getOffsetTimer() % 1728000 + partialTick;
        stack.pushPose();
        switch (kind) {
            case SPIRE -> spire(machine, tick, stack, buffer);
            case GOD_FORGE -> godForge((GodForgeMachine) machine, tick, partialTick, stack, buffer);
            case EYE_OF_HARMONY -> eyeOfHarmony(machine, tick, stack, buffer);
            case BLUE_STAR -> {
                move(machine, stack, 18, 7.75F);
                star(stack, buffer, Surface.BLUE_STAR, 7.4F, 0x4090ff, 1, 1, 0, tick * 4);
            }
            case STAR -> {
                move(machine, stack, 39, 36);
                star(stack, buffer, Surface.STAR, 33.3F, 0xff8020, 0, 1, 1, tick);
            }
            case ELEVATOR -> elevator(stack, buffer, machine, tick, 0.3F, 360, 0.6F);
            case GREAT_ELEVATOR -> elevator(stack, buffer, machine, tick, 0.8F, 600, 1.5F);
            case ENGRAVING -> engraving(machine, tick, stack, buffer);
            case PLASMA_COLUMN -> plasmaColumn(machine, tick, stack, buffer);
            case VORTEX -> vortex(machine, tick, stack, buffer);
            case SOLAR_STORM -> solarStorm(machine, tick, stack, buffer);
            case BLACK_HOLE -> blackHole(machine, tick, stack, buffer);
            case FUSION -> fusion((AdvancedFusionReactorMachine) machine, tick, stack, buffer);
            case PIGMENTS -> pigments((PigmentMixerMachine) machine, stack, buffer, overlay);
            case MINING_AREA -> miningArea((DigitalMiner) machine, stack, buffer);
            case LINK_RANGE -> linkRange(stack, buffer);
            case WIND_MILL -> windMill((WindMillTurbineMachine) machine, partialTick, stack, buffer);
            case GRIND_BALLS -> grindBalls((BallHatchPartMachine) machine, tick, stack, buffer);
        }
        stack.popPose();
    }

    // Places

    static Direction relative(MetaMachine machine, RelativeDirection direction) {
        var flipped = machine instanceof MultiblockControllerMachine controller && controller.isFlipped();
        return direction.getRelativeFacing(machine.getFrontFacing(), machine.getUpwardsFacing(), flipped);
    }

    /** Moves the origin to a place behind and above the middle of the controller. */
    private static void move(MetaMachine machine, PoseStack stack, float back, float up) {
        var b = relative(machine, RelativeDirection.BACK);
        var u = relative(machine, RelativeDirection.UP);
        stack.translate(0.5F + b.getStepX() * back + u.getStepX() * up, 0.5F + b.getStepY() * back + u.getStepY() * up,
                0.5F + b.getStepZ() * back + u.getStepZ() * up);
    }

    private static Quaternionf toUp(Direction direction) {
        return new Quaternionf().rotationTo(0, 1, 0, direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    private static Quaternionf toSouth(Direction direction) {
        return new Quaternionf().rotationTo(0, 0, 1, direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    private static void spin(PoseStack stack, float x, float y, float z, float degrees) {
        float length = Mth.sqrt(x * x + y * y + z * z);
        stack.mulPose(new Quaternionf().rotationAxis(degrees % 360 * Mth.DEG_TO_RAD, x / length, y / length,
                z / length));
    }

    private static Quaternionf camera() {
        return new Quaternionf(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
    }

    // Stars

    private static void star(PoseStack stack, MultiBufferSource buffer, Surface surface, float radius, int glow,
                             float x, float y, float z, float degrees) {
        stack.pushPose();
        stack.mulPose(camera());
        stack.mulPose(Axis.XP.rotationDegrees(90));
        Shapes.glowDisc(stack.last(), Glow.buffer(buffer), radius * 0.95F, radius * 1.4F, 0,
                5, 48, (along, around) -> Shapes.color(glow, 0.7F * (1 - along) * (1 - along)));
        stack.popPose();
        stack.pushPose();
        spin(stack, x, y, z, degrees);
        Shapes.sphere(stack.last(), buffer.getBuffer(GTRenderTypes.lightRing()), radius, surface);
        stack.popPose();
    }

    private static void godForge(GodForgeMachine machine, float tick, float partialTick, PoseStack stack,
                                 MultiBufferSource buffer) {
        GodForgeRing.draw(machine, partialTick, stack, buffer);
        if (!machine.isFormed() || !machine.isActive()) return;
        int tint = (int) (255 * (1 - 0.1F * machine.gravitonTier()));
        var back = relative(machine, RelativeDirection.BACK);
        move(machine, stack, 61, 0);
        stack.pushPose();
        stack.mulPose(toUp(back));
        Shapes.tube(stack.last(), buffer.getBuffer(GTRenderTypes.lightRing()), 0.5F, 2, 61, 10,
                0xff0000ff | tint << 16 | tint << 8);
        stack.popPose();
        float rest = GodForgeRing.CENTER - 61;
        stack.translate(back.getStepX() * rest, back.getStepY() * rest, back.getStepZ() * rest);
        star(stack, buffer, Surface.NEUTRON_STAR, 44.4F, 0x70b8ff, 0, 1, 1, tick);
    }

    private static final Surface[] PLANETS = { Surface.NETHER, Surface.OVERWORLD, Surface.END };

    private static void eyeOfHarmony(MetaMachine machine, float tick, PoseStack stack, MultiBufferSource buffer) {
        move(machine, stack, 16, 0);
        star(stack, buffer, Surface.STAR, 1.48F, 0xff8020, 0, 1, 1, tick / 2);
        for (int a = 1; a <= 3; a++) {
            float scale = 0.007F + 0.003F * a;
            float orbit = (a * 100 + 160) * scale, turn = tick * a / 80 + 0.4F;
            stack.pushPose();
            spin(stack, 1, 0, 1, tick * 1.5F / a);
            stack.translate(orbit * Mth.sin(turn), 0, orbit * Mth.cos(turn));
            Shapes.sphere(stack.last(), buffer.getBuffer(GTRenderTypes.lightRing()), 74 * scale, PLANETS[a - 1]);
            stack.popPose();
        }
        // The stars of the space around them
        var right = new Vector3f(1, 0, 0).rotate(camera());
        var up = new Vector3f(0, 1, 0).rotate(camera());
        var glow = Glow.buffer(buffer);
        for (int star = 0; star < 400; star++) {
            float height = 1 - 2 * (star + 0.5F) / 400, turn = star * 2.3999632F;
            float out = Mth.sqrt(1 - height * height) * 12.95F;
            float shine = 0.55F + 0.45F * Mth.sin(tick / 20 + star * 1.7F);
            Shapes.spark(stack.last(), glow, out * Mth.cos(turn), height * 12.95F, out * Mth.sin(turn), right, up,
                    0.03F + 0.04F * (star * 7 % 10) / 10, Shapes.color(0xdfe8ff, shine));
        }
    }

    private static void blackHole(MetaMachine machine, float tick, PoseStack stack, MultiBufferSource buffer) {
        move(machine, stack, 34, 0);
        var glow = Glow.buffer(buffer);
        Shapes.sphere(stack.last(), buffer.getBuffer(GTRenderTypes.lightRing()), 2.5F, 24, 48, 0xff000000);
        stack.pushPose();
        stack.mulPose(camera());
        stack.mulPose(Axis.XP.rotationDegrees(90));
        Shapes.glowDisc(stack.last(), glow, 2.5F, 3.3F, 0, 4, 48,
                (along, around) -> Shapes.color(0xffd8a0, 0.9F * (1 - along)));
        stack.popPose();
        spin(stack, 1, 0, 0.4F, 18);
        Shapes.glowDisc(stack.last(), glow, 2.6F, 4.5F, 0, 8, 72, (along, around) -> {
            float stripe = 0.7F + 0.3F * Mth.sin(Mth.TWO_PI * (around * 3 - along * 2) + tick * 0.25F);
            return Shapes.color(Shapes.mix(along, 0xfff0c8, 0xff5a10), stripe * (1 - along * along));
        });
    }

    // Beams and fields

    private static void engraving(MetaMachine machine, float tick, PoseStack stack, MultiBufferSource buffer) {
        int rgb = 0xffffff;
        if (machine instanceof CoilWorkableElectricMultiblockMachine coils && coils.getCoilType().getMaterial() != null)
            rgb = coils.getCoilType().getMaterial().value().getMaterialRGB();
        float wave = Math.abs(tick % 100 - 50) / 50;
        int color = Shapes.mix(0.1F + wave * wave, rgb, 0xffffff);
        move(machine, stack, 22, -18);
        for (var direction : Direction.values()) {
            stack.pushPose();
            stack.mulPose(toUp(direction));
            Shapes.tube(stack.last(), buffer.getBuffer(GTRenderTypes.lightRing()), 0.5F, 0.5F, 8, 10, color);
            stack.popPose();
        }
    }

    private static final float[] FIELD_RADIUS = { 2.12F, 4.2F, 6.8F }, FIELD_ALPHA = { 0.75F, 0.3F, 0.14F };

    private void plasmaColumn(MetaMachine machine, float tick, PoseStack stack, MultiBufferSource buffer) {
        float strength = fade(machine, tick, 20, 20).level;
        move(machine, stack, 7, 7);
        stack.mulPose(toUp(relative(machine, RelativeDirection.UP)));
        var glow = Glow.buffer(buffer);
        Shapes.tube(stack.last(), buffer.getBuffer(GTRenderTypes.lightRing()), 0.9F * strength, 0.9F * strength, 71, 16,
                0xfff6ecff);
        for (int layer = 0; layer < 3; layer++) {
            float alpha = strength * FIELD_ALPHA[layer];
            float speed = 0.35F - 0.08F * layer;
            int turns = 2 + layer;
            Shapes.glowTube(stack.last(), glow, FIELD_RADIUS[layer], 71, 48, 24, (along, around) -> {
                float wave = 0.65F + 0.35F * Mth.sin(Mth.TWO_PI * (along * 9 + around * turns) - tick * speed);
                float ends = Math.min(1, 8 * Math.min(along, 1 - along));
                return Shapes.color(Shapes.mix(wave, 0x5a20ff, 0xd09cff), alpha * wave * ends);
            });
        }
    }

    private void vortex(MetaMachine machine, float tick, PoseStack stack, MultiBufferSource buffer) {
        float strength = fade(machine, tick, 40, 20).level;
        move(machine, stack, 2, 31);
        stack.mulPose(toUp(machine.getFrontFacing()));
        Shapes.glowDisc(stack.last(), Glow.buffer(buffer), 0.5F, 48, 0, 24, 96,
                (along, around) -> {
                    // Whole up to 32 blocks, gone at 48
                    float edge = Mth.clamp((1 - along) * 3, 0, 1);
                    float arm = 0.5F + 0.5F * Mth.sin(Mth.TWO_PI * (around * 4 + along * 3.5F) - tick * 0.12F);
                    return Shapes.color(Shapes.mix(along * 1.6F, 0xffe8b0, 0x7030ff),
                            strength * edge * (0.12F + 0.6F * arm * arm));
                });
        star(stack, buffer, Surface.STAR, 2.2F * strength, 0xffb050, 0, 1, 1, tick * 2);
    }

    private void solarStorm(MetaMachine machine, float tick, PoseStack stack, MultiBufferSource buffer) {
        float strength = fade(machine, tick, 20, 20).level;
        move(machine, stack, 5, -4.5F);
        var upright = toUp(relative(machine, RelativeDirection.UP));
        stack.mulPose(upright);
        var glow = Glow.buffer(buffer);
        Shapes.tube(stack.last(), buffer.getBuffer(GTRenderTypes.lightRing()), 0.8F * strength, 0.8F * strength, 256.5F,
                12, 0xfffff4d0);
        Shapes.glowTube(stack.last(), glow, 2.2F, 256.5F, 64, 20, (along, around) -> {
            float wave = 0.6F + 0.4F * Mth.sin(along * 120 - tick * 0.5F);
            return Shapes.color(0xffa030, strength * wave * 0.7F * (1 - along * along));
        });
        var facing = new Quaternionf(upright).conjugate().mul(camera());
        var right = new Vector3f(1, 0, 0).rotate(facing);
        var up = new Vector3f(0, 1, 0).rotate(facing);
        for (int ring = 0; ring < 8; ring++) {
            // A ring takes 72 seconds from the top of the machine to the mouth of the cone.
            float rise = Mth.frac(tick / 1440 + ring / 8F);
            float shine = strength * Math.min(1, 6 * Math.min(rise, 1 - rise));
            for (int particle = 0; particle < 192; particle++) {
                float seed = ((ring * 192 + particle) * 7919 & 1023) / 1023F;
                float turn = Mth.TWO_PI * particle / 192 + tick * 0.004F;
                float out = 60 * rise + 3.2F * (seed * 2 - 1) * Mth.sin(tick * 0.03F + seed * 40);
                float height = 65 + 72 * rise + 3.2F * Mth.sin(tick * 0.02F + seed * 90);
                Shapes.spark(stack.last(), glow, out * Mth.cos(turn), height, out * Mth.sin(turn), right, up,
                        0.3F + 0.3F * seed, Shapes.color(Shapes.mix(seed, 0xff7a18, 0xffe890), shine));
            }
        }
    }

    private void fusion(AdvancedFusionReactorMachine machine, float tick, PoseStack stack, MultiBufferSource buffer) {
        var fade = fade(machine, tick, 30, 60);
        if (working(machine)) {
            var fluid = RenderUtil.getRecipeFluidToRender(machine.getRecipeLogic().getLastUnrolledRecipe());
            int tint = fluid == null ? -1 : RenderUtil.getFluidTint(fluid);
            fade.color = (tint & 0xffffff) == 0xffffff ? 0xffa040 : tint & 0xffffff;
        }
        int color = fade.color;
        float strength = fade.level;
        move(machine, stack, 19, 6);
        stack.mulPose(toUp(relative(machine, RelativeDirection.UP)));
        var glow = Glow.buffer(buffer);
        int core = Shapes.color(Shapes.mix(0.7F, color, 0xffffff), strength);
        Shapes.glowCoil(stack.last(), glow, 8, 0.5F, 0, 1, 64, 8, (along, around) -> core);
        float speed = 0.2F * (1 + 0.2F * machine.highEnergyModules());
        Shapes.glowCoil(stack.last(), glow, 8, 1.4F, 0, 1, 96, 12, (along, around) -> {
            float wave = Mth.sin(Mth.TWO_PI * (along * 10 + around * 2) - tick * speed);
            return Shapes.color(Shapes.mix(0.3F * wave, color, 0xffffff), strength * (0.45F + 0.3F * wave));
        });
        if (machine.highEnergyModules() < 4) return;
        stack.translate(0, 8, 0);
        Shapes.glowCoil(stack.last(), glow, 4.6F, 0.45F, 18.3F, 3, 120, 8, (along, around) -> {
            float wave = 0.6F + 0.4F * Mth.sin(Mth.TWO_PI * along * 12 - tick * 0.35F);
            return Shapes.color(Shapes.mix(0.4F, color, 0xffffff),
                    strength * wave * Math.min(1, 10 * Math.min(along, 1 - along)));
        });
    }

    // Moving parts

    private static void spire(MetaMachine machine, float tick, PoseStack stack, MultiBufferSource buffer) {
        if (machine.getLevel() == null) return;
        boolean active = machine instanceof WorkableMultiblockMachine workable && workable.isActive();
        float turn = tick * (active ? 1.6F : -0.4F);
        var center = machine.getBlockPos().relative(relative(machine, RelativeDirection.BACK), 5)
                .relative(relative(machine, RelativeDirection.UP), 8);
        move(machine, stack, 5, 8);
        spin(stack, 1, 1, 1, turn);
        spin(stack, -1, 2, 0, turn * 0.7F);
        spin(stack, -2, -1, 3, turn / 2);
        stack.translate(-0.5F, -0.5F, -0.5F);
        var level = LevelTintGetter.of(machine.getLevel());
        BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("botania", "bifrost_perm"))
                .ifPresent(bifrost -> RenderUtil.drawBlock(level, center, bifrost.defaultBlockState(),
                        buffer, stack));
        BlockState lens = GTOBlocks.THE_SOLARIS_LENS.get().defaultBlockState();
        for (var side : Direction.values()) {
            stack.pushPose();
            stack.translate(side.getStepX(), side.getStepY(), side.getStepZ());
            RenderUtil.drawBlock(level, center, lens, buffer, stack);
            stack.popPose();
        }
    }

    private static void elevator(PoseStack stack, MultiBufferSource buffer, MetaMachine machine, float tick,
                                 float radius, float height, float size) {
        move(machine, stack, 1, 1.5F);
        Shapes.tube(stack.last(), buffer.getBuffer(GTRenderTypes.lightRing()), radius, radius, height, 10, 0xff16161c);
        float middle = height / 2;
        stack.translate(0, middle + (middle - 8) * Mth.sin(tick / 160), 0);
        stack.scale(size, size, size);
        var quads = buffer.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        var hull = sprite(Blocks.IRON_BLOCK);
        int light = LightCoordsUtil.FULL_BRIGHT;
        Shapes.box(stack.last(), quads, hull, light, -1.5F, -1.5F, -1.5F, 1.5F, 1.5F, 1.5F);
        Shapes.box(stack.last(), quads, sprite(Blocks.YELLOW_CONCRETE), light, -1.6F, -0.3F, -1.6F, 1.6F, 0.3F, 1.6F);
        Shapes.box(stack.last(), quads, hull, light, -0.8F, 1.5F, -0.8F, 0.8F, 2.6F, 0.8F);
        Shapes.box(stack.last(), quads, hull, light, -0.8F, -2.6F, -0.8F, 0.8F, -1.5F, 0.8F);
    }

    private static void windMill(WindMillTurbineMachine machine, float partialTick, PoseStack stack,
                                 MultiBufferSource buffer) {
        var back = machine.getFrontFacing().getOpposite();
        int light = light(machine, back);
        var quads = buffer.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        var blade = sprite(switch (machine.blades()) {
            case 0 -> Blocks.OAK_PLANKS;
            case 3 -> Blocks.COAL_BLOCK;
            default -> Blocks.IRON_BLOCK;
        });
        stack.translate(0.5F, 0.5F, 0.5F);
        stack.mulPose(toSouth(back));
        stack.translate(0, 0, 0.5F);
        stack.mulPose(Axis.ZP.rotationDegrees(machine.bladeAngle(partialTick)));
        Shapes.box(stack.last(), quads, sprite(Blocks.IRON_BLOCK), light, -0.18F, -0.18F, 0, 0.18F, 0.18F, 0.3F);
        for (int i = 0; i < 3; i++) {
            stack.pushPose();
            stack.mulPose(Axis.ZP.rotationDegrees(120 * i));
            stack.translate(0, 0, 0.16F);
            stack.mulPose(Axis.YP.rotationDegrees(-30));
            Shapes.box(stack.last(), quads, blade, light, -0.16F, 0.12F, -0.02F, 0.16F, 1.62F, 0.02F);
            stack.popPose();
        }
    }

    private static void grindBalls(BallHatchPartMachine machine, float tick, PoseStack stack,
                                   MultiBufferSource buffer) {
        int light = light(machine, machine.getFrontFacing());
        var quads = buffer.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        var plate = sprite(Blocks.IRON_BLOCK);
        var ball = sprite(Blocks.POLISHED_DEEPSLATE);
        stack.translate(0.5F, 0.5F, 0.5F);
        stack.mulPose(toSouth(machine.getFrontFacing()));
        stack.translate(0, 0, 0.5F);
        if (machine.isWorking()) stack.mulPose(Axis.ZP.rotationDegrees(tick * 14 % 360));
        for (int i = 0; i < 4; i++) {
            stack.pushPose();
            stack.mulPose(Axis.ZP.rotationDegrees(22.5F * i));
            Shapes.box(stack.last(), quads, plate, light, -1.1F, -1.1F, 0.01F, 1.1F, 1.1F, 0.05F + 0.005F * i);
            stack.popPose();
        }
        for (int i = 0; i < 8; i++) {
            stack.pushPose();
            stack.mulPose(Axis.ZP.rotationDegrees(45 * i));
            stack.translate(0, 0.95F, 0.1F);
            stack.mulPose(Axis.ZP.rotationDegrees(30));
            Shapes.box(stack.last(), quads, ball, light, -0.2F, -0.2F, -0.1F, 0.2F, 0.2F, 0.14F);
            stack.popPose();
        }
        Shapes.box(stack.last(), quads, ball, light, -0.3F, -0.3F, 0.05F, 0.3F, 0.3F, 0.2F);
    }

    private static int light(MetaMachine machine, Direction side) {
        return machine.getLevel() == null ? LightCoordsUtil.FULL_BRIGHT :
                LevelRenderer.getLightCoords(machine.getLevel(), machine.getBlockPos().relative(side));
    }

    private static TextureAtlasSprite sprite(Block block) {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet()
                .getParticleMaterial(block.defaultBlockState()).sprite();
    }

    // Pools and areas

    private static final FluidBlockRenderer POOLS = FluidBlockRenderer.Builder.create()
            .setFaceOffset(-0.125F).setForcedLight(LightCoordsUtil.FULL_BRIGHT).getRenderer();

    private static void pigments(PigmentMixerMachine machine, PoseStack stack, MultiBufferSource buffer, int overlay) {
        pool(machine.cyan(), GTMaterials.DyeCyan.value().getFluid(), stack, buffer, overlay);
        pool(machine.magenta(), GTMaterials.DyeMagenta.value().getFluid(), stack, buffer, overlay);
        pool(machine.yellow(), GTMaterials.DyeYellow.value().getFluid(), stack, buffer, overlay);
        pool(machine.black(), GTMaterials.DyeBlack.value().getFluid(), stack, buffer, overlay);
        pool(machine.white(), GTMaterials.DyeWhite.value().getFluid(), stack, buffer, overlay);
    }

    private static void pool(Set<BlockPos> cells, @Nullable Fluid fluid, PoseStack stack, MultiBufferSource buffer,
                             int overlay) {
        if (cells.isEmpty() || fluid == null) return;
        POOLS.drawBlocks(cells, stack, buffer.getBuffer(RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)),
                fluid, RenderUtil.FluidTextureType.STILL, overlay, LightCoordsUtil.FULL_BRIGHT);
    }

    private static void miningArea(DigitalMiner machine, PoseStack stack, MultiBufferSource buffer) {
        var area = machine.shownArea();
        if (area == null) return;
        var pos = machine.getBlockPos();
        var box = area.move(-pos.getX(), -pos.getY(), -pos.getZ()).inflate(-0.02);
        RenderBufferHelper.renderColorCube(stack, Glow.tinted(buffer), box, 0.3F, 0.6F, 0.3F, 0.12F,
                false);
        var lines = buffer.getBuffer(RenderTypes.lines());
        for (int axis = 0; axis < 3; axis++) {
            for (int edge = 0; edge < 4; edge++) {
                for (int end = 0; end < 2; end++) {
                    var corner = corner(box, axis, edge, end == 1);
                    lines.addVertex(stack.last(), corner.x, corner.y, corner.z).setColor(0xcc00ff00)
                            .setNormal(stack.last(), axis == 0 ? 1 : 0, axis == 1 ? 1 : 0, axis == 2 ? 1 : 0)
                            .setLineWidth(3);
                }
            }
        }
    }

    /** Where the plant links units: controllers closer than its range, drawn as circles on the sphere around it. */
    private static void linkRange(PoseStack stack, MultiBufferSource buffer) {
        float range = (float) WaterPurificationPlantMachine.LINK_RANGE;
        stack.translate(0.5F, 0.5F, 0.5F);
        var lines = buffer.getBuffer(RenderTypes.lines());
        for (int meridian = 0; meridian < 4; meridian++) {
            float turn = Mth.PI * meridian / 4;
            circle(stack, lines, range, new Vector3f(Mth.cos(turn), 0, Mth.sin(turn)), new Vector3f(0, 1, 0), 0);
        }
        for (int parallel = -1; parallel <= 1; parallel++) {
            circle(stack, lines, range * Mth.cos(parallel * Mth.PI / 4), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1),
                    range * Mth.sin(parallel * Mth.PI / 4));
        }
    }

    private static void circle(PoseStack stack, com.mojang.blaze3d.vertex.VertexConsumer lines, float radius,
                               Vector3f a, Vector3f b, float height) {
        int steps = 64;
        for (int i = 0; i < steps; i++) {
            var from = onCircle(radius, a, b, height, Mth.TWO_PI * i / steps);
            var to = onCircle(radius, a, b, height, Mth.TWO_PI * (i + 1) / steps);
            var along = new Vector3f(to).sub(from).normalize();
            for (var point : new Vector3f[] { from, to }) {
                lines.addVertex(stack.last(), point.x, point.y, point.z).setColor(0xcc40a0ff)
                        .setNormal(stack.last(), along.x, along.y, along.z).setLineWidth(3);
            }
        }
    }

    private static Vector3f onCircle(float radius, Vector3f a, Vector3f b, float height, float angle) {
        return new Vector3f(a).mul(radius * Mth.cos(angle)).add(new Vector3f(b).mul(radius * Mth.sin(angle)))
                .add(0, height, 0);
    }

    private static Vector3f corner(AABB box, int axis, int edge, boolean end) {
        boolean first = (edge & 1) != 0, second = (edge & 2) != 0;
        boolean x = axis == 0 ? end : first;
        boolean y = axis == 1 ? end : axis == 0 ? first : second;
        boolean z = axis == 2 ? end : second;
        return new Vector3f((float) (x ? box.maxX : box.minX), (float) (y ? box.maxY : box.minY),
                (float) (z ? box.maxZ : box.minZ));
    }

    // Fading in and out

    private static final class Fade {
        float tick, level;
        int color = 0xffa040;
    }

    /** How strongly a machine's effect shows. It rises while the machine runs and then falls, both over some ticks. */
    private Fade fade(MetaMachine machine, float tick, float rise, float fall) {
        boolean on = shown(machine);
        var fade = FADES.computeIfAbsent(machine, m -> {
            var created = new Fade();
            created.tick = tick;
            return created;
        });
        float passed = Mth.clamp(tick - fade.tick, 0, 20);
        fade.tick = tick;
        fade.level = Mth.clamp(fade.level + (on ? passed / rise : -passed / fall), 0, 1);
        if (!on && fade.level <= 0) FADES.remove(machine);
        return fade;
    }
}
