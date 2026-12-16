// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/generator/BioOscillationElectricStimulator.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the explicit module socket, saved intensity and the normal 240-tick rule. Commit boosts only after successful operation.
package dev.gtoceum.core.common.machine.multiblock.generator;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.config.GTORules;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

/** The mounted module spends its own EU and applies only the intensity quoted when the job began. */
public final class BioOscillationElectricStimulator extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    BioOscillationGenerator controller;
    @SaveField private int intensity;

    public BioOscillationElectricStimulator(BlockEntityCreationInfo info) {
        super(info, new BoostLogic(), m -> 1);
    }

    public void setIntensity(int value) {
        intensity = Math.clamp(value, 0, 1000);
        getRecipeLogic().markLastRecipeDirty();
        getRecipeLogic().updateTickSubscription();
        setChanged();
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown() || !context.getItemInHand().isEmpty()) return super.onUse(context);
        if (!isRemote()) {
            setIntensity((intensity + 100) % 1100);
            player.sendOverlayMessage(Component.translatable("gtoceum_core.oscillator.intensity", intensity / 10));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public GTRecipe createCustomRecipe() {
        if (controller == null || !controller.connected(this) || intensity == 0 || controller.points() <= intensity) return null;
        int fuel = controller.fuelTier();
        if (fuel == 0) return null;
        long rate = Math.max(1, (1L << (21 + 2 * fuel)) * intensity / 1000 / 200);
        if (getOverclockVoltage() < rate) return null;
        var job = GTRecipeBuilder.ofRaw().duration(GTORules.BIO_STIMULATION_DURATION.get()).EUt(rate).build();
        job.data = job.data.copy();
        job.data.putInt("intensity", intensity);
        job.data.putInt("fuel", fuel);
        return job;
    }

    private static final class BoostLogic extends CustomRecipeLogic {
        @Override public void onRecipeFinish() {
            var module = (BioOscillationElectricStimulator) getMachine();
            var target = module.controller;
            if (lastRecipe != null && target != null && target.connected(module)) {
                target.stimulate(lastRecipe.data.getIntOr("intensity", 0), lastRecipe.data.getIntOr("fuel", 0));
            }
            super.onRecipeFinish();
        }
    }
}
