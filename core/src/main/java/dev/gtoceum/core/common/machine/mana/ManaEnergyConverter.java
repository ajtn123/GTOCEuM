// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.TieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import dev.gtoceum.core.integration.magic.BotaniaHatches;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

/** Fixed 1:1 transfer; there is no voltage overclock or rounding on a partial fill. */
public final class ManaEnergyConverter extends TieredMachine implements IControllable {
    private static final int CRYSTAL_CHECK_INTERVAL = 20;
    private final boolean generatesMana;
    private final long rate;
    private final NotifiableEnergyContainer energy;
    private final NotifiableManaContainer mana;
    @SaveField private boolean enabled;
    private long nextCrystalCheck;
    private EndCrystal crystal;

    public ManaEnergyConverter(BlockEntityCreationInfo info, int tier, boolean generatesMana) {
        super(info, tier);
        this.generatesMana = generatesMana;
        this.enabled = generatesMana;
        rate = GTValues.V[tier];
        energy = generatesMana ? NotifiableEnergyContainer.receiverContainer(64 * rate, rate, 1)
                : NotifiableEnergyContainer.emitterContainer(256 * rate, rate, 1);
        energy.setSideInputCondition(side -> side != getFrontFacing());
        energy.setSideOutputCondition(side -> side == getFrontFacing() && enabled);
        mana = new NotifiableManaContainer(generatesMana ? IO.OUT : IO.IN, generatesMana ? 100_000 : 128 * rate);
        attachPersistentTrait("energy", energy);
        attachPersistentTrait("mana", mana);
        if (ModList.get().isLoaded("botania")) BotaniaHatches.attach(this, mana, rate);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::convert);
    }

    private void convert() {
        if (!enabled) return;
        if (generatesMana) {
            long accepted = mana.insert(Math.min(rate, energy.getEnergyStored()), true);
            mana.insert(energy.removeEnergy(accepted), false);
        } else if (mana.getStored() > 0 && energy.getEnergyCanBeInserted() > 0 && hasCrystal()) {
            long withdrawn = mana.extract(Math.min(rate, energy.getEnergyCanBeInserted()), false);
            energy.addEnergy(withdrawn);
        }
    }

    private boolean hasCrystal() {
        var level = getLevel();
        long tick = level.getGameTime();
        var area = new AABB(getBlockPos().above()).expandTowards(0, 1, 0);
        if (tick >= nextCrystalCheck) {
            nextCrystalCheck = tick + CRYSTAL_CHECK_INTERVAL;
            crystal = level.getEntitiesOfClass(EndCrystal.class, area).stream().findFirst().orElse(null);
        }
        return crystal != null && crystal.isAlive() && crystal.getBoundingBox().intersects(area);
    }

    @Override public boolean isWorkingEnabled() { return enabled; }

    @Override
    public void setWorkingEnabled(boolean enabled) {
        if (enabled != this.enabled) {
            nextCrystalCheck = 0;
            crystal = null;
        }
        this.enabled = enabled;
        setChanged();
    }
}
