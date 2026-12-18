// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Loaded only with Ars Nouveau installed. Relays, jars and GT recipes share the hatch's storage. */
public final class SourceHatches extends MachineTrait {
    private final SourceManaPort port;
    private final long rate;
    private final boolean tank;

    private SourceHatches(NotifiableManaContainer mana, long rate, boolean tank) {
        this.port = new SourceManaPort(mana, tank);
        this.rate = rate;
        this.tank = tank;
    }

    public static void attach(MetaMachine machine, NotifiableManaContainer mana, long rate) {
        machine.attachTrait(new SourceHatches(mana, rate, false));
    }

    /** A tank is a Source container to Ars Nouveau, and fills the Source jars on all its sides. */
    public static void attachTank(MetaMachine machine, NotifiableManaContainer mana) {
        machine.attachTrait(new SourceHatches(mana, Long.MAX_VALUE, true));
    }

    public static void register(RegisterCapabilitiesEvent event, Block... blocks) {
        event.registerBlock(CapabilityRegistry.SOURCE_CAPABILITY, (level, pos, state, entity, side) ->
                entity instanceof MetaMachine machine ? machine.getTraitOrThrow(SourceHatches.class).port : null, blocks);
    }

    @Override
    public void onMachineLoad() {
        if (!isRemote() && port.canExtract()) subscribeServerTick(null, this::pushSource);
    }

    private void pushSource() {
        if (port.getSourceLong() == 0) return;
        if (!tank) {
            pushSource(getMachine().getFrontFacing());
        } else if (getMachine().getOffsetTimer() % 20 == 0 &&
                !(getMachine() instanceof IControllable control && !control.isWorkingEnabled())) {
            for (var side : Direction.values()) pushSource(side);
        }
    }

    private void pushSource(Direction side) {
        var target = getBlockPos().relative(side);
        if (!getLevel().hasChunkAt(target)) return;
        var jar = getLevel().getCapability(CapabilityRegistry.SOURCE_CAPABILITY, target, side.getOpposite());
        if (jar instanceof SourceManaPort other && other.canExtract()) return; // Not back and forth.
        if (jar != null) ManaUnification.transferSource(port, jar, rate, false);
    }
}
