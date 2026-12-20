// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/mana/part/PulseMachineMaintenanceCore.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: NeoForge block capability on the Modern part. Pulses never accumulate or return mana.
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.machine.mana.PulsePedestal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaReceiver;

public record PulseReceiver(MultiblockPartMachine part) implements ManaReceiver {
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlock(BotaniaCapabilities.MANA_RECEIVER, (level, pos, state, entity, side) ->
                entity instanceof MultiblockPartMachine part ? new PulseReceiver(part) : null, MagicPorts.PULSE_CORE.getBlock());
    }

    @Override public Level getManaReceiverLevel() { return part.getLevel(); }
    @Override public BlockPos getManaReceiverPos() { return part.getBlockPos(); }
    @Override public int getCurrentMana() { return 0; }
    @Override public boolean isFull() { return part.getControllers().isEmpty(); }
    @Override public boolean canReceiveManaFromBursts() { return true; }

    @Override public void receiveMana(int mana) {
        for (var controller : part.getControllers()) {
            if (controller instanceof PulsePedestal pedestal) {
                pedestal.pulse(mana);
                return;
            }
        }
    }
}
