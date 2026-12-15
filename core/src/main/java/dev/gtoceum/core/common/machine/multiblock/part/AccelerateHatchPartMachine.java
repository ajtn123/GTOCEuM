// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/AccelerateHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a screwdriver to select duration and keep GT8 recipes immutable.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.GTUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

public final class AccelerateHatchPartMachine extends TieredPartMachine {
    @SaveField private int percent;

    public AccelerateHatchPartMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier);
        percent = 52 - 2 * tier;
    }

    public int adjustedPercent(int recipeTier) {
        return Math.min(100, percent + 20 * Math.max(0, recipeTier - getTier()));
    }

    @Override
    public GTRecipe modifyRecipe(GTRecipe recipe) {
        long eut = recipe.getInputEUt().getTotalEU();
        if (eut <= 0) return recipe;
        int tier = GTUtil.getTierByVoltage(eut) - recipe.ocLevel;
        int scale = adjustedPercent(tier);
        if (scale == 100) return recipe;
        var result = recipe.copy();
        result.duration = Math.max(1, (int) ((long) result.duration * scale / 100));
        return result;
    }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (!isRemote() && player != null) {
            int min = 52 - 2 * getTier();
            percent = min + Math.floorMod(percent - min + (player.isShiftKeyDown() ? -1 : 1), 101 - min);
            setChanged();
            for (var host : getControllers()) if (host instanceof WorkableMultiblockMachine machine)
                machine.getRecipeLogic().markLastRecipeDirty();
            player.sendOverlayMessage(Component.translatable("gtoceum_core.hatch.duration", percent));
        }
        return InteractionResult.SUCCESS;
    }
}
