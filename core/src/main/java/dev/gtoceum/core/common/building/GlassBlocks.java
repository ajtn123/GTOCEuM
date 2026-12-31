// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import com.gregtechceu.gtceu.api.block.MaterialBlock;
import com.gregtechceu.gtceu.api.data.chemical.material.event.PostMaterialEvent;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import dev.gtoceum.core.common.building.BuildingFamily.Form;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Glass shapes are decorative. A cut casing never joins the industrial glass tier map. */
final class GlassBlocks {
    private GlassBlocks() {}

    /** Keep GT's storage block ID, material item, unification and drops. Only this material uses our glass model. */
    static void configureMaterial(PostMaterialEvent event) {
        var storage = TagPrefix.block.value();
        var original = storage.blockConstructor();
        storage.blockConstructor((properties, prefix, material) -> {
            if (material != GTOMaterials.ChromaticGlass.value()) return original.create(properties, prefix, material);
            return new MaterialBlock(glass(properties), prefix, material) {
                @Override protected boolean propagatesSkylightDown(BlockState state) { return true; }
                @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1; }
                @Override protected boolean skipRendering(BlockState state, BlockState other, Direction face) {
                    return other.is(this) || super.skipRendering(state, other, face);
                }
                @Override protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos,
                                                               CollisionContext context) {
                    return Shapes.empty();
                }
            };
        });
    }

    private static Properties glass(Properties p) {
        return p.sound(SoundType.GLASS).noOcclusion()
                .isValidSpawn((state, level, pos, type) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false);
    }

    static Block shape(Form form, Block base, Properties p) {
        boolean tinted = base == Blocks.TINTED_GLASS;
        var source = base.defaultBlockState();
        glass(p);
        // Dry double slabs occupy the whole cell but still pass skylight. Water keeps its own attenuation.
        return switch (form) {
            case SLAB -> new SlabBlock(p) {
                @Override protected boolean propagatesSkylightDown(BlockState state) {
                    return !tinted && !state.getValue(WATERLOGGED);
                }
                @Override protected int getLightDampening(BlockState state) {
                    return tinted ? 15 : super.getLightDampening(state);
                }
                @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1; }
            };
            case VERTICAL_SLAB -> new VerticalSlabBlock(p) {
                @Override protected boolean propagatesSkylightDown(BlockState state) {
                    return !tinted && state.getFluidState().isEmpty();
                }
                @Override protected int getLightDampening(BlockState state) {
                    return tinted ? 15 : super.getLightDampening(state);
                }
                @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1; }
            };
            case STAIRS -> tinted ? new StairBlock(source, p) {
                @Override protected int getLightDampening(BlockState state) { return 15; }
                @Override protected boolean propagatesSkylightDown(BlockState state) { return false; }
            } : new StairBlock(source, p);
            case QUARTER_SLAB -> tinted ? new QuarterSlabBlock(source, p) {
                @Override protected int getLightDampening(BlockState state) { return 15; }
                @Override protected boolean propagatesSkylightDown(BlockState state) { return false; }
            } : new QuarterSlabBlock(source, p);
            case WALL -> tinted ? new BuildingWallBlock(p) {
                @Override protected int getLightDampening(BlockState state) { return 15; }
                @Override protected boolean propagatesSkylightDown(BlockState state) { return false; }
            } : new BuildingWallBlock(p);
            case PANE -> tinted ? new IronBarsBlock(p) {
                @Override protected int getLightDampening(BlockState state) { return 15; }
                @Override protected boolean propagatesSkylightDown(BlockState state) { return false; }
            } : new IronBarsBlock(p);
            default -> throw new IllegalArgumentException("Unsupported glass shape " + form);
        };
    }
}
