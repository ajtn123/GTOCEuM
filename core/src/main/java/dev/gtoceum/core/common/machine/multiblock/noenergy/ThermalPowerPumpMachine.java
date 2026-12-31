// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/noenergy/ThermalPowerPumpMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's workable multiblock with the core's
//   custom recipe logic in place of GTOLib's.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import org.jetbrains.annotations.Nullable;

/**
 * The Thermal Power Pump: it turns steam back into water, as much a second as a pump in its biome would pump, half
 * as much again while it rains there.
 */
public final class ThermalPowerPumpMachine extends WorkableMultiblockMachine
                                           implements CustomRecipeLogic.Holder, IOwnRecipeModifier {

    public static final String BIOME_UNSUITABLE = "gtoceum_core.issue.biome_unsuitable";

    private int biomeModifier;

    public ThermalPowerPumpMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic());
    }

    private boolean isRainingInBiome() {
        var level = getLevel();
        if (level == null || !level.isRaining()) return false;
        return level.getBiome(getBlockPos()).value().getPrecipitationAt(getBlockPos(), level.getSeaLevel()) !=
                Biome.Precipitation.NONE;
    }

    /** The water a second makes, in mB, before the steam limit: 256 times the biome's pump modifier. */
    public int getFluidProduction() {
        if (biomeModifier == 0 && getLevel() != null) {
            biomeModifier = GTUtil.getPumpBiomeModifier(getLevel().getBiome(getBlockPos()));
        }
        int value = Math.max(0, biomeModifier) << 8;
        if (isRainingInBiome()) value = value * 3 / 2;
        return value;
    }

    @Override
    public @Nullable GTRecipe createCustomRecipe() {
        int production = getFluidProduction();
        if (biomeModifier < 0) {
            idle(Component.translatable(BIOME_UNSUITABLE));
            return null;
        }
        production = (int) Math.min(inputFluidAmount(GTMaterials.Steam.getFluid()), production);
        if (production <= 0) {
            idle(FormattingUtil.labeled("gtceu.recipe_logic.insufficient_in", FluidRecipeCapability.CAP.getName()));
            return null;
        }
        return GTRecipeBuilder.ofRaw().duration(20)
                .inputFluids(GTMaterials.Steam.getFluid(production))
                .outputFluids(new FluidStack(Fluids.WATER, production))
                .build();
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return ModifierFunction.IDENTITY;
    }
}
