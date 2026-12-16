// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/recipe/condition/RestrictedMachineCondition.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a serialized machine identifier and Modern recipe logic.
package dev.gtoceum.core.common.recipe.condition;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class RestrictedMachineCondition extends RecipeCondition<RestrictedMachineCondition> {
    private static final Identifier MULTIBLOCK = GtoceumCore.id("multiblock");
    public static final MapCodec<RestrictedMachineCondition> CODEC = RecordCodecBuilder.mapCodec(i ->
            RecipeCondition.isReverse(i).and(Identifier.CODEC.fieldOf("machine")
                    .forGetter((RestrictedMachineCondition c) -> c.id)).apply(i, RestrictedMachineCondition::new));
    private final Identifier id;

    public RestrictedMachineCondition() { this(MULTIBLOCK); }
    public RestrictedMachineCondition(Identifier id) { this(false, id); }
    private RestrictedMachineCondition(boolean reverse, Identifier id) {
        super(reverse);
        this.id = id;
    }

    public boolean accepts(MachineDefinition machine) {
        return MULTIBLOCK.equals(id) ? machine instanceof MultiblockMachineDefinition :
                id.equals(machine.getId());
    }

    public static RestrictedMachineCondition multiblock() { return new RestrictedMachineCondition(); }
    @Override public RestrictedMachineCondition createTemplate() { return multiblock(); }
    @Override public RecipeConditionType<RestrictedMachineCondition> getType() { return GTORecipeConditions.MACHINE.value(); }

    @Override
    public Component getTooltips() {
        return Component.translatable("gtoceum_core.restricted_machine", Component.translatable(
                MULTIBLOCK.equals(id) ? "gtceu.multiblock.title" : id.toLanguageKey("block")));
    }

    @Override
    protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
        return accepts(logic.getMachine().getDefinition());
    }
}
