// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/multiblock/ManaAlloyBlastSmelterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and adapted to GregTech Modern 8's recipe logic. The mana is checked
//   before the energy is spent, and the machine waits without it.
// - The raised mana cost is saved, so reloading the chunk does not reset a missed rune. It stops rising at 2^40.
// - Runes are looked up by name, and the runes are shown in the tooltip by number.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import dev.gtoceum.core.api.machine.multiblock.CoilCustomParallelMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.RecoverableRecipeLogic;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/**
 * Smelts alloys with mana on top of its energy. Every minute of work it asks for a rune with a redstone signal; a
 * rune not supplied within ten seconds makes it use four times the mana until a later one is.
 */
public final class ManaAlloyBlastSmelterMachine extends CoilCustomParallelMultiblockMachine {
    /** By redstone signal, from 1. */
    public static final List<String> RUNES = List.of("water", "fire", "air", "earth", "spring", "summer", "autumn", "winter");
    public static final int RUNE_INTERVAL = 1200;
    public static final int RUNE_WINDOW = 200;
    private static final int MAX_PENALTY = 20;

    @SaveField private int workedTicks;
    @SaveField private int window;
    @SaveField private int signal;
    @SaveField private int missedRunes;

    public ManaAlloyBlastSmelterMachine(BlockEntityCreationInfo info) {
        super(info, new Logic(), machine -> 16);
        checkTemperature(true);
    }

    /** 2^tier mana each tick, four times as much for each rune missed since the last one supplied. */
    public long manaPerTick() {
        return 1L << Math.min(62, Math.max(0, getTier()) + 2 * missedRunes);
    }

    public int requestedRune() {
        return signal;
    }

    private boolean hasMana() {
        return ManaHatches.stored(ManaHatches.inputs(this)) >= manaPerTick();
    }

    private Component manaShort() {
        return Component.translatable("gtoceum_core.machine.mana_alloy_blast_smelter.no_mana",
                formatNumbers(manaPerTick()));
    }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        var reason = super.rejectRecipe(recipe);
        return reason != null ? reason : hasMana() ? null : manaShort();
    }

    /** One working tick: mana, then the rune clock. */
    void work() {
        ManaHatches.drain(ManaHatches.inputs(this), manaPerTick());
        if (signal > 0) {
            if (takeRune()) {
                missedRunes = 0;
                request(0);
            } else if (--window <= 0) {
                missedRunes = Math.min(MAX_PENALTY, missedRunes + 1);
                request(0);
            }
        }
        if (++workedTicks > RUNE_INTERVAL) {
            workedTicks = 0;
            window = RUNE_WINDOW;
            request(getLevel().getRandom().nextInt(RUNES.size()) + 1);
        }
        setChanged();
    }

    private boolean takeRune() {
        Item rune = CoreRecipes.optionalItem("botania:rune_" + RUNES.get(signal - 1));
        if (rune == null) return true; // Without Botania there is nothing to ask for.
        for (var handler : getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP)) {
            if (!(handler instanceof NotifiableItemStackHandler items)) continue;
            for (int slot = 0; slot < items.storage.getSlots(); slot++) {
                if (items.storage.getStackInSlot(slot).is(rune) && !items.storage.extractItem(slot, 1, false).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void request(int signal) {
        if (this.signal == signal) return;
        this.signal = signal;
        if (getLevel() != null) getLevel().updateNeighborsAt(getBlockPos(), getBlockState().getBlock());
    }

    @Override
    public void afterWorking() {
        request(0);
        super.afterWorking();
    }

    @Override
    public int getOutputSignal(@Nullable Direction side) {
        return signal > 0 ? signal : super.getOutputSignal(side);
    }

    @Override
    public boolean canConnectRedstone(@Nullable Direction side) {
        return true;
    }

    private static final class Logic extends RecoverableRecipeLogic {
        @Override
        public ActionResult handleTickRecipe(GTRecipe recipe) {
            var machine = (ManaAlloyBlastSmelterMachine) getMachine();
            if (!machine.hasMana()) return ActionResult.fail(machine.manaShort(), ManaRecipeCapability.CAP, IO.IN);
            var result = super.handleTickRecipe(recipe);
            if (result.isSuccess()) machine.work();
            return result;
        }
    }
}
