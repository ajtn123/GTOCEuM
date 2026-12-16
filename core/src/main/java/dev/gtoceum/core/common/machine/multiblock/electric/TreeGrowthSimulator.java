// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/TreeGrowthSimulator.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a persistent hand-accessible axe slot and apply wear only after Modern consumes inputs.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.item.IGTTool;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.api.item.tool.ToolHelper;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.RecoverableRecipeLogic;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.List;

public final class TreeGrowthSimulator extends ElectricMultiblockMachine implements IOwnRecipeModifier {
    @SaveField private ItemStack axe = ItemStack.EMPTY;

    public TreeGrowthSimulator(BlockEntityCreationInfo info) {
        super(info, new FellingLogic(), machine -> 1);
    }

    public static boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof IGTTool tool &&
                (tool.getToolType() == GTToolType.AXE || ToolHelper.is(stack, GTToolType.AXE));
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext ctx) {
        var player = ctx.getPlayer();
        var held = ctx.getItemInHand();
        if (player == null || !player.isShiftKeyDown() || (axe.isEmpty() ? !accepts(held) : !held.isEmpty()))
            return super.onUse(ctx);
        if (!isRemote()) {
            if (axe.isEmpty()) axe = held.split(1);
            else {
                player.setItemInHand(ctx.getHand(), axe);
                axe = ItemStack.EMPTY;
            }
            getRecipeLogic().markLastRecipeDirty();
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (!axe.isEmpty()) drops.add(axe.copy());
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return source -> {
            if (!accepts(axe)) return null;
            var tool = (IGTTool) axe.getItem();
            var registry = getLevel().registryAccess();
            int efficiency = axe.getEnchantmentLevel(registry.holderOrThrow(Enchantments.EFFICIENCY));
            int fortune = axe.getEnchantmentLevel(registry.holderOrThrow(Enchantments.FORTUNE));
            double speed = (1 + 0.5 * Math.pow(Math.max(1, tool.getMaterialToolSpeed()), 0.6)
                    + 0.08 * tool.getTotalHarvestLevel()) * (1 + efficiency * 0.1);
            int output = 1 + fortune + (tool.getToolType().name.endsWith("chainsaw") ? 1 : 0);
            var job = source.copy();
            job.duration = Math.max(1, (int) (source.duration / speed));
            if (output > 1) {
                var cap = ItemRecipeCapability.CAP;
                var items = new ArrayList<>(source.getOutputContents(cap));
                items.replaceAll(entry -> entry.copy(cap, ContentModifier.multiplier(output)));
                job.outputs.put(cap, items);
            }
            return GTRecipeModifiers.OC_NON_PERFECT_SUBTICK.getModifier(this, job).apply(job);
        };
    }

    @Override public boolean beforeWorking(GTRecipe job) {
        return accepts(axe) && super.beforeWorking(job);
    }

    @Override public void afterWorking() {
        super.afterWorking();
        if (!accepts(axe)) getRecipeLogic().markLastRecipeDirty();
    }

    private static final class FellingLogic extends RecoverableRecipeLogic {
        @Override protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
            var result = super.handleRecipeIO(recipe, io);
            if (io == IO.IN && result.isSuccess()) {
                var simulator = (TreeGrowthSimulator) getMachine();
                ToolHelper.damageItem(simulator.axe, null);
                simulator.setChanged();
            }
            return result;
        }
    }
}
