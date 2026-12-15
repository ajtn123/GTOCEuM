// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/nano/NanitesIntegratedMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Bind mounted controllers through the GT8 pattern cache and exchange boosters on use.
package dev.gtoceum.core.common.machine.multiblock.electric.nano;

import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class NanitesIntegratedMachine extends CoilCrossRecipeMultiblockMachine {
    private final List<NanitesModuleMachine> modules = new ArrayList<>();
    @SaveField private ItemStack booster = ItemStack.EMPTY;

    public NanitesIntegratedMachine(BlockEntityCreationInfo info) {
        super(info, machine -> machine.getHatchParallel());
        checkTemperature(false);
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        detach();
        for (var entry : getPatternState(name).getCache().long2ObjectEntrySet()) {
            if (!entry.getValue().getBlockState().hasBlockEntity()) continue;
            if (MetaMachine.getMachine(getLevel(), BlockPos.of(entry.getLongKey())) instanceof NanitesModuleMachine module) {
                module.center = this;
                modules.add(module);
            }
        }
    }

    private void detach() {
        for (var module : modules) if (module.center == this) module.center = null;
        modules.clear();
    }

    @Override
    public void invalidateStructure(String name) {
        detach();
        super.invalidateStructure(name);
    }

    boolean connected(NanitesModuleMachine module) {
        return module.center == this && !isRemoved() && !module.isRemoved() && isFormed() && module.isFormed() &&
                Objects.equals(TeamResearch.team(getOwnerUUID()), TeamResearch.team(module.getOwnerUUID()));
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        int type = recipe.data.getIntOr(GTORecipeDataKeys.MODULE, 0);
        for (var module : modules) {
            if (module.type == type && connected(module)) return preserve(super.doModifyRecipe(recipe));
        }
        return null;
    }

    private static int grade(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        var entry = ChemicalHelper.getMaterialEntry(stack.getItem());
        if (entry == null || entry.tagPrefix() != GTOTagPrefix.NANITES.get()) return -1;
        return List.of(GTMaterials.Iron.get(), GTMaterials.Iridium.get(), GTOMaterials.Orichalcum.get(),
                GTOMaterials.Infuscolium.get(), GTOMaterials.Draconium.get(), GTOMaterials.CosmicNeutronium.get(),
                GTOMaterials.Eternity.get()).indexOf(entry.material());
    }

    public static int preservationChance(ItemStack stack, int tier) {
        int grade = grade(stack);
        return grade < 0 || tier < GTValues.ZPM + grade ? 0 : Math.min(100, stack.getCount() * (10 + grade) / 10);
    }

    GTRecipe preserve(GTRecipe recipe) {
        if (recipe == null || booster.isEmpty() ||
                getLevel().getRandom().nextInt(100) >= preservationChance(booster, getTier())) return recipe;
        return preserveNanites(recipe);
    }

    public static GTRecipe preserveNanites(GTRecipe recipe) {
        var cap = ItemRecipeCapability.CAP;
        var inputs = recipe.getInputContents(cap);
        var outputs = recipe.getOutputContents(cap);
        if (inputs.isEmpty() || outputs.isEmpty()) return recipe;
        var in = SizedIngredientExtensions.getItems(cap.of(inputs.getFirst().content()));
        var out = SizedIngredientExtensions.getItems(cap.of(outputs.getFirst().content()));
        if (in.length == 0 || out.length == 0) return recipe;
        var source = ChemicalHelper.getMaterialEntry(in[0].getItem());
        var waste = ChemicalHelper.getMaterialEntry(out[0].getItem());
        if (source == null || waste == null || source.tagPrefix() != GTOTagPrefix.NANITES.get() ||
                waste.tagPrefix() != GTOTagPrefix.CONTAMINABLE_NANITES.get() ||
                source.material() != waste.material()) return recipe;
        var result = recipe.copy();
        var required = result.inputs.get(cap).getFirst();
        result.inputs.get(cap).set(0, new Content(required.content(), 0, required.maxChance()));
        result.outputs.get(cap).removeFirst();
        return result;
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var held = context.getItemInHand();
        if (player == null || (held.isEmpty() ? !player.isShiftKeyDown() || booster.isEmpty() : grade(held) < 0))
            return super.onUse(context);
        if (!isRemote()) {
            var old = booster;
            booster = held.copy();
            player.setItemInHand(context.getHand(), old);
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (!booster.isEmpty()) drops.add(booster.copy());
    }
}
