// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.common.machine.trait.miner.MiningDriver;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;

/** Remote controllers schedule the same physical cuts as a rig at the site. */
public final class MineController extends ElectricMultiblockMachine {
    enum Scale {
        OUTPOST(GTValues.EV, 2, 48, 1),
        REGIONAL(GTValues.ZPM, 8, 96, 2),
        PLANETARY(GTValues.UHV, 24, 128, 4);

        final int minTier;
        final int sites;
        final int radius;

        final int heads;

        Scale(int minTier, int sites, int radius, int heads) {
            this.heads = heads;
            this.minTier = minTier;
            this.sites = sites;
            this.radius = radius;
        }
    }

    final Scale scale;

    private MineController(BlockEntityCreationInfo info, Scale scale) {
        super(info, new ControllerLogic(), machine -> 1);
        this.scale = scale;
    }

    public static MineController outpost(BlockEntityCreationInfo info) {
        return new MineController(info, Scale.OUTPOST);
    }

    public static MineController regional(BlockEntityCreationInfo info) {
        return new MineController(info, Scale.REGIONAL);
    }

    public static MineController planetary(BlockEntityCreationInfo info) {
        return new MineController(info, Scale.PLANETARY);
    }

    private static final class ControllerLogic extends RecipeLogic {
        @Override
        public void serverTick() {
            MiningDriver.tick(this);
        }

        @Override
        public boolean supportsRecipeLock() {
            return false;
        }
    }
}
