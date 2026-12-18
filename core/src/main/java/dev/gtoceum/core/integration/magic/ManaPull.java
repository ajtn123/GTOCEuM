// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaPool;

/** Withdrawals from another mod's storage. Each nested class loads only with its mod installed. */
public final class ManaPull {
    private ManaPull() {}

    public static final class Botania {
        /** Returns the mana moved out of the pool at {@code pos}. */
        public static long pull(Level level, BlockPos pos, Direction side, NotifiableManaContainer into, long limit) {
            var receiver = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, pos, side);
            if (!(receiver instanceof ManaPool pool)) return 0;
            int amount = (int) Math.min(into.insert(limit, true), pool.getCurrentMana());
            if (amount <= 0) return 0;
            pool.receiveMana(-amount);
            return into.insert(amount, false);
        }
    }

    public static final class Ars {
        public static long pull(Level level, BlockPos pos, Direction side, NotifiableManaContainer into, long limit) {
            var source = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, side);
            return source == null ? 0 : ManaUnification.transferSource(source, new SourceManaPort(into), limit, false);
        }
    }
}
