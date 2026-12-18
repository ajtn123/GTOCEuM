// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/{CelestialCondenser,CelestialHandler}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Use GregTech Modern 8's simple machine, with its energy input closed.
// - Without Star Stone, no recipe asks for Stellarm or for any kind of light, so neither is kept. The Otherside and the
//   Void dimension are not in the pack.
// - The light is spent only when a recipe starts, not each time GregTech checks one.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Gathers light under an open sky: sunlight by day, moonlight by night and void flux in the End. */
public final class CelestialCondenserMachine extends SimpleTieredMachine {
    /** Recipe data: the light a recipe spends. */
    public static final String SOLARIS = "solaris", LUNARA = "lunara", VOIDFLUX = "voidflux";
    private static final long CAPACITY = 1_000_000;
    private static final int INTERVAL = 10;
    private static final int GAIN = 10;

    @SaveField private long solaris;
    @SaveField private long lunara;
    @SaveField private long voidflux;

    /** Refuses a recipe until the machine holds the light it spends. */
    public static final RecipeModifier LIGHT = (machine, recipe) -> {
        if (!(machine instanceof CelestialCondenserMachine condenser)) return ModifierFunction.NULL;
        for (var kind : new String[] { SOLARIS, LUNARA, VOIDFLUX }) {
            int cost = recipe.data.getIntOr(kind, 0);
            long held = condenser.held(kind);
            if (held < cost) return ModifierFunction.cancel(
                    Component.translatable("gtoceum_core.machine.celestial_condenser.short." + kind, held, cost));
        }
        return ModifierFunction.IDENTITY;
    };

    public CelestialCondenserMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.HV, tier -> 16_000);
        if (energyContainer instanceof NotifiableEnergyContainer energy) energy.setSideInputCondition(side -> false);
    }

    public long held(String kind) {
        return switch (kind) {
            case SOLARIS -> solaris;
            case LUNARA -> lunara;
            default -> voidflux;
        };
    }

    void gather(String kind, long amount) {
        switch (kind) {
            case SOLARIS -> solaris = Math.clamp(solaris + amount, 0, CAPACITY);
            case LUNARA -> lunara = Math.clamp(lunara + amount, 0, CAPACITY);
            default -> voidflux = Math.clamp(voidflux + amount, 0, CAPACITY);
        }
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % INTERVAL == 0) gatherLight();
        });
    }

    private void gatherLight() {
        Level level = getLevel();
        var above = getBlockPos().above();
        boolean end = level.dimension() == Level.END;
        if (!level.canSeeSky(above) || !end && level.isRainingAt(above)) return;
        if (end) gather(VOIDFLUX, GAIN);
        else if (level.dimension() == ManaCondenserMachine.ALFHEIM) gather(level.isBrightOutside() ? SOLARIS : LUNARA, 2 * GAIN);
        else if (level.dimensionType().hasSkyLight()) gather(level.isBrightOutside() ? SOLARIS : LUNARA, GAIN);
        // A recipe the machine had too little light for may start now.
        if (getOffsetTimer() % (4 * INTERVAL) == 0) getRecipeLogic().updateTickSubscription();
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        if (recipe == null || !super.beforeWorking(recipe)) return false;
        for (var kind : new String[] { SOLARIS, LUNARA, VOIDFLUX }) {
            if (held(kind) < recipe.data.getIntOr(kind, 0)) return false;
        }
        for (var kind : new String[] { SOLARIS, LUNARA, VOIDFLUX }) gather(kind, -recipe.data.getIntOr(kind, 0));
        return true;
    }
}
