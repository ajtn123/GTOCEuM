// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/{CelestialCondenser,CelestialHandler}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Use GregTech Modern 8's simple machine, with its energy input closed.
// - The light is in CelestialLight, shared with the Cosmic Celestial Spire of Convergence. The Otherside and the Void
//   dimension are not in the pack, and Stellarm is gathered in any orbit.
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
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import static dev.gtoceum.core.common.machine.mana.CelestialLight.*;

/** Gathers light under an open sky: sunlight by day, moonlight by night, void flux in the End and Stellarm in orbit. */
public final class CelestialCondenserMachine extends SimpleTieredMachine {
    private static final long CAPACITY = 1_000_000;

    @SaveField private long solaris;
    @SaveField private long lunara;
    @SaveField private long voidflux;
    @SaveField private long stellarm;

    private final CelestialLight light = new CelestialLight(CAPACITY) {
        @Override public long held(String kind) {
            return switch (kind) {
                case SOLARIS -> solaris;
                case LUNARA -> lunara;
                case VOIDFLUX -> voidflux;
                default -> stellarm;
            };
        }

        @Override protected void set(String kind, long amount) {
            switch (kind) {
                case SOLARIS -> solaris = amount;
                case LUNARA -> lunara = amount;
                case VOIDFLUX -> voidflux = amount;
                default -> stellarm = amount;
            }
            setChanged();
        }
    };

    /** Refuses a recipe until the machine holds the light it spends. */
    public static final RecipeModifier LIGHT = (machine, recipe) -> {
        if (!(machine instanceof CelestialCondenserMachine condenser)) return ModifierFunction.NULL;
        var shortage = condenser.light.shortage(recipe, 1);
        return shortage == null ? ModifierFunction.IDENTITY : ModifierFunction.cancel(shortage);
    };

    public CelestialCondenserMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.HV, tier -> 16_000);
        if (energyContainer instanceof NotifiableEnergyContainer energy) energy.setSideInputCondition(side -> false);
    }

    public CelestialLight light() { return light; }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % CelestialLight.INTERVAL == 0) gatherLight();
        });
    }

    private void gatherLight() {
        Level level = getLevel();
        var above = getBlockPos().above();
        if (!level.canSeeSky(above) || level.dimension() != Level.END && level.isRainingAt(above)) return;
        light.gather(level, 1);
        // A recipe the machine had too little light for may start now.
        if (getOffsetTimer() % (4 * CelestialLight.INTERVAL) == 0) getRecipeLogic().updateTickSubscription();
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        return recipe != null && super.beforeWorking(recipe) && light.spend(recipe, 1);
    }
}
