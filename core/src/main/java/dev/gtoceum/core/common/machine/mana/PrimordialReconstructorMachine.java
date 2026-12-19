// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/multiblock/ThePrimordialReconstructor.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Moved from com.gtocore to dev.gtoceum.core. The work itself is in integration.apotheosis.Reconstruction, so
// that the core loads without Apotheosis.
package dev.gtoceum.core.common.machine.mana;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Takes equipment apart into gems, enchantments and affixes, and puts them back. The circuit chooses what it does. */
public final class PrimordialReconstructorMachine extends WorkableMultiblockMachine implements CustomRecipeLogic.Holder,
        dev.gtoceum.core.api.machine.multiblock.IDisplayWindow {
    public static final int MODES = 14;

    public PrimordialReconstructorMachine(BlockEntityCreationInfo info) { super(info, new CustomRecipeLogic()); }

    /** The circuit in the input buses, or 0. */
    private int mode() {
        int[] mode = {0};
        if (isFormed()) forEachInputItem(stack -> {
            if (IntCircuitBehaviour.isIntegratedCircuit(stack))
                mode[0] = Math.max(mode[0], IntCircuitBehaviour.getCircuitConfiguration(stack));
        });
        return mode[0] > MODES ? 0 : mode[0];
    }

    @Override
    public @Nullable GTRecipe createCustomRecipe() {
        if (!isFormed() || !CoreRecipes.hasMods("apotheosis")) return null;
        int mode = mode();
        if (mode == 0) {
            idle(text(0));
            return null;
        }
        // Equal stacks in different slots count together.
        var inputs = new ArrayList<ItemStack>();
        forEachInputItem(stack -> {
            if (IntCircuitBehaviour.isIntegratedCircuit(stack)) return;
            inputs.stream().filter(other -> ItemStack.isSameItemSameComponents(other, stack)).findFirst()
                    .ifPresentOrElse(other -> other.grow(stack.getCount()), () -> inputs.add(stack.copy()));
        });
        return dev.gtoceum.core.integration.apotheosis.Reconstruction.recipe(mode, inputs, getLevel().registryAccess());
    }

    public static Component text(int mode) {
        return Component.translatable("gtoceum_core.machine.primordial_reconstructor.mode." + mode);
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var widgets = super.getWidgetsForDisplay(sync);
        var mode = new IntSyncValue(this::mode);
        sync.syncValue("reconstructorMode", mode);
        widgets.add(Text.dynamic(() -> text(mode.getIntValue())).asWidget());
        return widgets;
    }
}
