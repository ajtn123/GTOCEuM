// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;

import java.util.List;

/** The mana and Source input hatches of a multiblock, as one store. */
public final class ManaHatches {
    private ManaHatches() {}

    public static List<NotifiableManaContainer> inputs(MultiblockControllerMachine machine) {
        return machine.getParts().stream().flatMap(part -> part.getTraits(NotifiableManaContainer.class).stream())
                .filter(mana -> mana.getHandlerIO() == IO.IN).toList();
    }

    public static long stored(List<NotifiableManaContainer> hatches) {
        long total = 0;
        for (var mana : hatches) {
            long stored = mana.getStored();
            total = stored > Long.MAX_VALUE - total ? Long.MAX_VALUE : total + stored;
        }
        return total;
    }

    /** The mana the hatches are rated for each tick. */
    public static long rate(List<NotifiableManaContainer> hatches) {
        return hatches.stream().mapToLong(mana -> mana.getCapacity() / ManaHatchPartMachine.BUFFER_TICKS).sum();
    }

    /** Takes the whole amount, or nothing when the hatches hold less. */
    public static boolean drain(List<NotifiableManaContainer> hatches, long amount) {
        if (stored(hatches) < amount) return false;
        for (var mana : hatches) {
            if (amount <= 0) break;
            amount -= mana.extract(amount, false);
        }
        return true;
    }
}
