// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/BedrockDrillingRigMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's electric multiblock for GregTech Modern 8. A
//   missing bedrock block fails the recipe with GTOCore's text.
package dev.gtoceum.core.common.machine.multiblock.electric;

import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

import org.jetbrains.annotations.Nullable;

/**
 * The Bedrock Drilling Rig. It drills the bedrock block nine blocks below its controller, which each finished recipe
 * breaks with a chance of 1 in 10.
 */
public final class BedrockDrillingRigMachine extends ElectricMultiblockMachine {

    public static final String NO_BEDROCK = "gtoceum_core.issue.no_bedrock.desc";

    public BedrockDrillingRigMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    public BlockPos bedrockPos() {
        return getBlockPos().offset(0, -9, 0);
    }

    public boolean hasBedrock() {
        var level = getLevel();
        return level != null && level.getBlockState(bedrockPos()).is(Blocks.BEDROCK);
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (!hasBedrock()) {
            RecipeLogic.putFailureReason(this, recipe, Component.translatable(NO_BEDROCK));
            return null;
        }
        return super.doModifyRecipe(recipe);
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        var level = getLevel();
        if (level != null && level.getRandom().nextInt(10) == 0 && hasBedrock()) {
            level.setBlockAndUpdate(bedrockPos(), Blocks.AIR.defaultBlockState());
        }
    }
}
