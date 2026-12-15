// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/HarmonyMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Meter startup EU through the team grid. Native recipe IO handles both gases.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import appeng.api.networking.IManagedGridNode;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.math.BigInteger;

public final class HarmonyMachine extends WorkableMultiblockMachine implements IGridConnectedMachine {
    @SaveField private final MEPowerNode me = attachTrait(new MEPowerNode(this));
    private boolean online;

    @Override public IManagedGridNode getMainNode() { return me.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    public static final int GAS = 1_024_000_000;
    private static final BigInteger BASE = BigInteger.valueOf(5_277_655_810_867_200L);
    @SaveField private int simulationTier = 1;
    @SaveField private int runs;
    @SaveField private String prepaid = "0";

    public HarmonyMachine(BlockEntityCreationInfo info) {
        super(info, new SimulationLogic());
        getRecipeLogic().setKeepSubscribing(true);
    }

    public static BigInteger cost(int tier, int circuit) {
        if (tier < 1 || tier > 10 || circuit < 1 || circuit > 4) throw new IllegalArgumentException();
        return BASE.shiftLeft(3 * circuit - 1).multiply(BigInteger.valueOf(Math.max(1, (tier - 1) * 4)));
    }

    public static int runsToAdvance(int tier) { return 17 + 4 * tier; }

    private int circuit() {
        int result = 0;
        for (var handler : getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP)) {
            for (var input : handler.getContents()) {
                if (input instanceof ItemStack stack && IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                    int value = IntCircuitBehaviour.getCircuitConfiguration(stack);
                    if (value <= 4) result = Math.max(result, value);
                }
            }
        }
        return result;
    }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        int tier = recipe.data.getIntOr(GTORecipeDataKeys.TIER, 0);
        int speed = circuit();
        if (tier < 1 || tier > simulationTier || speed == 0) return null;
        var job = super.doModifyRecipe(recipe.copy());
        if (job == null) return null;
        job.duration = Math.max(1, job.duration >> (speed - 1));
        job.data = job.data.copy();
        job.data.putInt("harmony_speed", speed);
        return job;
    }

    @Override public boolean beforeWorking(GTRecipe job) {
        if (job == null || !(getLevel() instanceof ServerLevel level) || !super.beforeWorking(job)) return false;
        int tier = job.data.getIntOr(GTORecipeDataKeys.TIER, 0);
        int speed = job.data.getIntOr("harmony_speed", 0);
        if (tier < 1 || tier > simulationTier || speed == 0 || speed != circuit()) return false;
        var required = cost(tier, speed);
        var credit = new BigInteger(prepaid);
        if (credit.compareTo(required) >= 0) return true;
        long request = required.subtract(credit).min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
        long paid = WirelessGrid.transfer(getMainNode().getNode(), 0, request, false, level.getGameTime());
        if (paid == 0) return false;
        credit = credit.add(BigInteger.valueOf(paid));
        prepaid = credit.toString();
        setChanged();
        return credit.compareTo(required) >= 0;
    }

    private static final class SimulationLogic extends RecipeLogic {
        @Override public void setupRecipe(GTRecipe job) {
            super.setupRecipe(job);
            if (!isWorking()) return;
            var eye = (HarmonyMachine) getMachine();
            int tier = job.data.getIntOr(GTORecipeDataKeys.TIER, 0);
            int speed = job.data.getIntOr("harmony_speed", 0);
            eye.prepaid = new BigInteger(eye.prepaid).subtract(cost(tier, speed)).toString();
            if (tier == eye.simulationTier && tier < 10 && ++eye.runs >= runsToAdvance(tier)) {
                eye.runs = 0;
                eye.simulationTier++;
            }
            eye.setChanged();
        }
    }
}
