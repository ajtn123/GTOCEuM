// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import net.minecraft.network.chat.Component;

/** Zero requests a station, positive tiers an elevator, -1 an open sky and -2 exclusive Dyson access. */
public final class SpaceWorkspaceCondition extends RecipeCondition<SpaceWorkspaceCondition> {
    public static final MapCodec<SpaceWorkspaceCondition> CODEC = RecordCodecBuilder.mapCodec(i ->
            RecipeCondition.isReverse(i).and(Codec.INT.fieldOf("tier").forGetter(SpaceWorkspaceCondition::tier))
                    .apply(i, SpaceWorkspaceCondition::new));
    private final int tier;

    public SpaceWorkspaceCondition() { this(false, 0); }
    private SpaceWorkspaceCondition(boolean reverse, int tier) { super(reverse); this.tier = tier; }
    public int tier() { return tier; }

    static GTRecipe orbital(com.gregtechceu.gtceu.api.machine.MetaMachine machine, GTRecipe modified) {
        if (modified == null) return null;
        boolean accelerated = modified.duration > 1 && StationNode.workspace(machine, true);
        var copy = require(modified, accelerated ? -3 : 0);
        if (accelerated) copy.duration = Math.ceilDiv(copy.duration, 2);
        return copy;
    }

    static GTRecipe require(GTRecipe modified, int tier) {
        if (modified == null) return null;
        var copy = modified.copy();
        copy.conditions.add(new SpaceWorkspaceCondition(false, tier));
        return copy;
    }

    @Override
    public RecipeConditionType<SpaceWorkspaceCondition> getType() { return GTORecipeConditions.WORKSPACE.value(); }

    @Override
    public Component getTooltips() {
        if (tier == -3) return Component.translatable("gtoceum_core.space.conversion");
        if (tier == -2) return Component.translatable("gtoceum_core.space.dyson_access");
        if (tier == -1) return Component.translatable("gtoceum_core.space.probe_sky");
        if (tier == 0) return Component.translatable("gtoceum_core.space.workspace");
        return Component.translatable("gtoceum_core.space.lift", TierCasings.mark(tier));
    }

    @Override
    protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
        if (tier == -2) {
            if (!(logic.getMachine() instanceof dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine machine)
                    || !(machine.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return false;
            var data = DysonSphere.get(level);
            return logic.getLastRecipe() == recipe ? data.claim(level, machine) : data.available(level, machine);
        }
        if (tier == 0 || tier == -3) return StationNode.workspace(logic.getMachine(), tier == -3);
        if (tier == -1) return logic.getMachine() instanceof ProbeReceiver receiver && receiver.openSky();
        if (!(logic.getMachine() instanceof ElevatorModuleMachine module)) return false;
        var lift = module.parent();
        return lift != null && lift.moduleTier() >= tier && lift.running();
    }

    @Override
    public SpaceWorkspaceCondition createTemplate() { return new SpaceWorkspaceCondition(); }
}
