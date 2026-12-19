// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/steam/LargeSteamCircuitAssemblerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Persist the engraved circuit stack. Sneak-use controls the bus engraving and multiply mode.
package dev.gtoceum.core.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class LargeSteamCircuitAssemblerMachine extends BaseSteamMultiblockMachine {
    @SaveField private ItemStack engraving = ItemStack.EMPTY;
    @SaveField private boolean multiply = true;

    public LargeSteamCircuitAssemblerMachine(BlockEntityCreationInfo info) { super(info, 4, 128, 1); }

    @Override protected boolean canOverclock() { return true; }

    public boolean engrave() {
        for (var part : getParts()) {
            if (!(part instanceof ItemBusPartMachine bus) || bus.getInventory().getHandlerIO() == IO.OUT) continue;
            var inv = bus.getInventory();
            for (int i = 0; i < inv.getSlots(); i++) {
                var stack = inv.getStackInSlot(i);
                if (stack.isEmpty() || stack.tags().noneMatch(t -> t.location().getPath().startsWith("circuits/"))) continue;
                int current = stack.is(engraving.getItem()) ? engraving.getCount() : 0;
                if (current >= 16) continue;
                var removed = inv.storage.extractItem(i, 16 - current, false);
                if (removed.isEmpty()) continue;
                engraving = removed.copyWithCount(current + removed.getCount());
                getRecipeLogic().markLastRecipeDirty();
                setChanged();
                return true;
            }
        }
        return false;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext ctx) {
        var player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return super.onUse(ctx);
        if (!isRemote()) {
            if (ctx.getItemInHand().isEmpty()) engrave();
            else multiply = !multiply;
            getRecipeLogic().markLastRecipeDirty();
            setChanged();
            player.sendOverlayMessage(Component.translatable("gtoceum_core.steam.engraving",
                    engraving.getHoverName(), engraving.getCount(), multiply ? 2 : 1));
        }
        return InteractionResult.SUCCESS;
    }

    public static GTRecipe prepare(GTRecipe recipe, ItemStack pattern, boolean multiply) {
        var outputs = RecipeHelper.getOutputItems(recipe);
        if (pattern.getCount() < 16 || outputs.isEmpty() || !outputs.getFirst().is(pattern.getItem())) return null;
        if (!multiply) return recipe;
        var copy = recipe.copy();
        var cap = ItemRecipeCapability.CAP;
        copy.outputs.put(cap, new ArrayList<>(List.of(recipe.getOutputContents(cap).getFirst()
                .copy(cap, ContentModifier.multiplier(2)))));
        return copy;
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return source -> {
            var prepared = prepare(source, engraving, multiply);
            if (prepared == null) return null;
            var scaled = super.getOwnModifier(prepared).apply(prepared);
            return scaled == null || !multiply ? scaled :
                    ModifierFunction.builder().durationMultiplier(4).eutMultiplier(4).build().apply(scaled);
        };
    }
}
