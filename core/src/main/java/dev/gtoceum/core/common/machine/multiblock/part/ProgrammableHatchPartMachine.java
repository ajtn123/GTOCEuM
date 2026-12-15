// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/ProgrammableHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Store a recipe mode on Modern's dual input hatch and select it with a screwdriver.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DualHatchPartMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

public final class ProgrammableHatchPartMachine extends DualHatchPartMachine {
    @SaveField
    private int program;

    public ProgrammableHatchPartMachine(BlockEntityCreationInfo info, int tier, IO io) {
        super(info, tier, io);
    }

    public GTRecipeType effectiveType(WorkableMultiblockMachine station) {
        var types = station.getRecipeTypes();
        if (program > 0 && program <= types.length) return types[program - 1];
        int active = station.getActiveRecipeType();
        return types[active >= 0 && active < types.length ? active : 0];
    }

    public Component selectProgram(boolean advance) {
        for (var controller : getControllers()) {
            if (controller instanceof WorkableMultiblockMachine station && station.getRecipeLogic() instanceof ThreadedRecipeLogic jobs && jobs.threaded()) {
                if (advance && !isRemote()) {
                    program = (program + 1) % (station.getRecipeTypes().length + 1);
                    setChanged();
                    for (var owner : getControllers()) {
                        if (owner instanceof WorkableMultiblockMachine other) other.getRecipeLogic().updateTickSubscription();
                    }
                }
                return program == 0 ? Component.translatable("gtoceum_core.gui.program.follow") : effectiveType(station).getName();
            }
        }
        return Component.translatable("gtoceum_core.gui.program.unformed");
    }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (!isRemote() && player != null) player.sendOverlayMessage(selectProgram(!player.isShiftKeyDown()));
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean swapIO() {
        return false;
    }
}
