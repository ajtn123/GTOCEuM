// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/mana/multiblock/ManaFlowAssembler.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Modern item buses hold the inputs and outputs. Reserve a complete 200-tick pulse on start.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.ModList;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaPool;

import java.util.ArrayList;

public final class ManaBeamAssembler extends NoEnergyMultiblockMachine {
    public ManaBeamAssembler(BlockEntityCreationInfo info) {
        super(info);
        getRecipeLogic().setKeepSubscribing(true);
    }

    @Override public boolean beforeWorking(GTRecipe recipe) {
        if (recipe == null || !isFormed() || !ModList.get().isLoaded("botania") ||
                recipe.getInputEUt().getTotalEU() != 0 || recipe.duration != 200 || !super.beforeWorking(recipe))
            return false;
        return Pools.pay(this, recipe.data.getIntOr("flow_cost", 0));
    }

    private static final class Pools {
        static boolean pay(ManaBeamAssembler machine, int required) {
            if (required <= 0) return false;
            var level = machine.getLevel();
            var pools = new ArrayList<ManaPool>(4);
            long available = 0;
            int rate = 0;
            for (int x : new int[]{-2, 2}) for (int z : new int[]{-2, 2}) {
                var pos = machine.getBlockPos().offset(x, 2, z);
                var receiver = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, pos, Direction.UP);
                if (!(receiver instanceof ManaPool pool)) return false;
                int strength = switch (BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.above()).getBlock()).toString()) {
                    case "botania:mana_pylon" -> 8;
                    case "botania:natura_pylon" -> 32;
                    case "masterfulbotany:alfsteel_pylon" -> 128;
                    case "botania:gaia_pylon" -> 512;
                    default -> 0;
                };
                if (strength == 0) return false;
                rate += strength;
                available += pool.getCurrentMana();
                pools.add(pool);
            }
            int cost = rate * 200;
            if (required > cost || available < cost) return false;
            for (var pool : pools) {
                int taken = Math.min(cost, pool.getCurrentMana());
                if (taken > 0) pool.receiveMana(-taken);
                cost -= taken;
            }
            return cost == 0;
        }
    }
}
