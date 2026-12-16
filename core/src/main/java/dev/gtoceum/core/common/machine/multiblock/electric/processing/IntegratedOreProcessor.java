// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/processing/IntegratedOreProcessor.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the Modern threaded scheduler and a persistent sneak-use toggle for the optional line.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

public final class IntegratedOreProcessor extends CrossRecipeMultiblockMachine implements ThreadedRecipeLogic.ThreadPolicy {
    private static final String LINE = "gtoceum_core.multiblock.integrated_ore_processor.extension";
    public static final ParamKey EXTENSION = ParamKey.of(LINE, LINE + ".desc");
    @SaveField private boolean repeated = true;

    public IntegratedOreProcessor(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }

    @Override public int threadLimit() {
        return StructureModules.has(this, LINE) ? 8 : 1;
    }

    @Override public boolean allowRepeatedRecipes() {
        return repeated && threadLimit() > 1;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown() || !context.getItemInHand().isEmpty())
            return super.onUse(context);
        if (!isRemote()) {
            if (threadLimit() == 1) player.sendOverlayMessage(Component.translatable(LINE + ".desc"));
            else {
                repeated = !repeated;
                setChanged();
                player.sendOverlayMessage(Component.translatable(LINE + (repeated ? ".repeat" : ".distinct")));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
