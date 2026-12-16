// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class SkinFixture {
    static final List<Block> BLOCKS = List.of(Blocks.ENDER_CHEST, Blocks.RED_SHULKER_BOX,
            Blocks.BLUE_SHULKER_BOX, Blocks.DISPENSER, Blocks.DROPPER, Blocks.CHEST);

    static BlockPos position(int base, int index) {
        return new BlockPos(base - 2 + index % 3 * 2, 200, index < 3 ? 46 : 50);
    }
}
