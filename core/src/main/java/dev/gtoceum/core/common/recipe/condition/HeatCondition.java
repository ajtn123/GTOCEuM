// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/recipe/condition/HeatCondition.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern coil temperatures and fluid-conditioned thermal contacts. The Large Alchemical Device always
// has the heat it needs, as in GTOCore. Large boilers give their own temperature, as GTOCore's boiler mixin did.
// Use the large reactor's internal coil at the paid batch temperature, limited by the installed shell.
// Check Steam Cracker heat against its own bath, excluding unrelated neighboring heat sources.
package dev.gtoceum.core.common.recipe.condition;

import cc.aoii.chemistry.machine.LargeReactorMachine;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.LargeBoilerMachine;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ModularHatchPartMachine;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.common.machine.mana.LargeAlchemicalDeviceMachine;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import dev.gtoceum.core.common.cover.HeatInterfaceCover;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamCracker;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

public final class HeatCondition extends RecipeCondition<HeatCondition> {
    public static final MapCodec<HeatCondition> CODEC = RecordCodecBuilder.mapCodec(i -> RecipeCondition.isReverse(i)
            .and(Codec.intRange(1, Integer.MAX_VALUE).fieldOf("kelvin").forGetter((HeatCondition c) -> c.threshold))
            .apply(i, HeatCondition::new));
    private final int threshold;

    public HeatCondition() { this(false, 1); }
    public HeatCondition(boolean reverse, int threshold) {
        super(reverse);
        this.threshold = threshold;
    }

    public int threshold() { return threshold; }

    @Override public RecipeConditionType<HeatCondition> getType() { return GTORecipeConditions.HEAT.value(); }
    @Override public HeatCondition createTemplate() { return new HeatCondition(); }
    @Override public Component getTooltips() {
        return Component.translatable(isReverse ? "gtoceum_core.heat.below" : "gtoceum_core.heat.minimum",
                formatNumbers(threshold));
    }

    @Override
    protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
        var machine = logic.getMachine();
        if (machine instanceof LargeSteamCracker cracker) return cracker.temperature() >= threshold;
        if (machine instanceof LargeAlchemicalDeviceMachine) return true; // It heats itself.
        if (machine instanceof LargeReactorMachine reactor && reactor.shell() != null) {
            int limit = reactor.shell().maxKelvin();
            if (Math.min(limit, recipe.data.getIntOr("vessel_kelvin", limit)) >= threshold) return true;
        }
        int hottest = machine instanceof CoilMultiblockMachine coil ? coil.getTemperature() : -1;
        if (machine instanceof LargeBoilerMachine boiler) hottest = boiler.getCurrentTemperature() + 274;
        var contact = HeatInterfaceCover.find(machine);
        if (contact != null) hottest = Math.max(hottest, contact.temperature());
        if (machine instanceof MultiblockControllerMachine controller) {
            for (var part : controller.getParts()) {
                if (part instanceof HeatHatchPartMachine port) hottest = Math.max(hottest, port.temperature());
                if (part instanceof ModularHatchPartMachine hatch)
                    hottest = Math.max(hottest, hatch.temperature());
            }
        }
        var level = machine.getLevel();
        if (level != null) for (var side : Direction.values()) {
            var pos = machine.getBlockPos().relative(side);
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) continue;
            var neighbor = MetaMachine.getMachine(level, pos);
            if (neighbor instanceof dev.gtoceum.core.common.machine.ThermalMachine heat &&
                    heat.contact(side.getOpposite()) && heat.temperature() > 293)
                hottest = Math.max(hottest, heat.temperature());
            if (neighbor instanceof HeatHatchPartMachine port)
                hottest = Math.max(hottest, port.temperature());
        }
        return hottest < 0 ? isReverse : hottest >= threshold;
    }
}
