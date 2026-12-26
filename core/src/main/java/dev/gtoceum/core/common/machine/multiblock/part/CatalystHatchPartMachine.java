// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/CatalystHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's item bus, with an item handler in place
//   of GTOLib's CatalystRecipeExtension inventory: it holds only catalysts, and a recipe input that a catalyst in it
//   meets costs that catalyst one durability point per run, whatever the parallel.
// - The slot counts are GTOCore's, 4 and 36, through the item bus's tier sizing; the bus's screen and colour
//   settings stand in for GTOCore's.
// - The recipe viewer uses the same item check without building display stacks.
package dev.gtoceum.core.common.machine.multiblock.part;

import dev.gtoceum.core.api.data.tag.GTOTagPrefix;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.item.TagPrefixItem;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A hatch for catalysts, which recipes use one durability point of in place of the whole catalyst. */
public final class CatalystHatchPartMachine extends ItemBusPartMachine {

    /**
     * @param size GTOCore's size argument: 2 for the catalyst hatch's 4 slots, more for the advanced one's 36
     */
    public CatalystHatchPartMachine(BlockEntityCreationInfo info, int size) {
        this(size == 2 ? GTValues.LV : GTValues.IV, info);
    }

    private CatalystHatchPartMachine(int sizeTier, BlockEntityCreationInfo info) {
        super(info, sizeTier, IO.IN, new CatalystHandler(getInventorySize(sizeTier)));
        circuitSlot.setEnabled(false);
    }

    public static boolean isCatalyst(ItemStack stack) {
        return isCatalystItem(stack.getItem());
    }

    public static boolean isCatalystItem(Item candidate) {
        return candidate instanceof TagPrefixItem item && item.tagPrefix == GTOTagPrefix.CATALYST.get();
    }

    @Override
    protected boolean matchesFilter(ItemStack stack) {
        return isCatalyst(stack) && super.matchesFilter(stack);
    }

    @Override
    public boolean supportsDistinct() {
        return false;
    }

    /** Meets each recipe input with one catalyst and takes one durability point from it. */
    public static final class CatalystHandler extends NotifiableItemStackHandler {

        public CatalystHandler(int slots) {
            super(slots, IO.IN, IO.IN);
        }

        @Override
        public List<SizedIngredient> handleRecipeInner(IO io, @Nullable GTRecipe recipe, List<SizedIngredient> left,
                                                       boolean simulate) {
            if (!recipeHandlingActive || io != IO.IN) return left;
            boolean[] used = new boolean[storage.getSlots()];
            boolean changed = false;
            for (var it = left.listIterator(); it.hasNext();) {
                var ingredient = it.next();
                for (int slot = 0; slot < storage.getSlots(); slot++) {
                    ItemStack stack = storage.getStackInSlot(slot);
                    if (used[slot] || stack.isEmpty() || !isCatalyst(stack) || !ingredient.ingredient().test(stack)) {
                        continue;
                    }
                    used[slot] = true;
                    if (!simulate) {
                        storage.setStackInSlot(slot, damaged(stack));
                        changed = true;
                    }
                    it.remove();
                    break;
                }
            }
            if (changed) onContentsChanged();
            return left;
        }

        private static ItemStack damaged(ItemStack stack) {
            if (!stack.isDamageableItem()) return stack;
            int damage = stack.getDamageValue() + 1;
            if (damage >= stack.getMaxDamage()) return stack.getCount() > 1 ? stack.copyWithCount(stack.getCount() - 1) :
                    ItemStack.EMPTY;
            ItemStack result = stack.copy();
            result.setDamageValue(damage);
            return result;
        }
    }
}
