// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/smelter/DimensionallyTranscendentPlasmaForgeMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Check the matched coil states, reject mixed coils and share the Uruium limit with the viewer.
package dev.gtoceum.core.common.machine.multiblock.electric.smelter;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class DimensionallyTranscendentPlasmaForgeMachine extends CoilCrossRecipeMultiblockMachine {
    public static final int URUIUM_TEMPERATURE = 32_000;
    @SyncToClient private boolean uruium;

    public DimensionallyTranscendentPlasmaForgeMachine(BlockEntityCreationInfo info) {
        super(info, CoilMultiblockMachine::getHatchParallel);
        checkTemperature(false);
    }

    @Override
    public void formStructure(String name) {
        boolean special = false;
        boolean normal = false;
        for (var info : patternStates.get(name).getCache().values()) {
            var state = info.getBlockState();
            special |= state.is(GTOBlocks.URUIUM_COIL_BLOCK.get());
            normal |= state.getBlock() instanceof CoilBlock;
        }
        if (special && normal) {
            invalidateStructure(name);
            return;
        }
        uruium = special;
        super.formStructure(name);
        getSyncDataHolder().markClientSyncFieldDirty("uruium");
    }

    @Override
    public void invalidateStructure(String name) {
        uruium = false;
        super.invalidateStructure(name);
        getSyncDataHolder().markClientSyncFieldDirty("uruium");
    }

    @Override public int getTemperature() { return uruium ? URUIUM_TEMPERATURE : super.getTemperature(); }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        if (recipe.recipeType == GTORecipeTypes.STELLAR_FORGE_RECIPES.get())
            return uruium ? null : Component.translatable("gtoceum_core.forge.uruium");
        return super.rejectRecipe(recipe);
    }
}
