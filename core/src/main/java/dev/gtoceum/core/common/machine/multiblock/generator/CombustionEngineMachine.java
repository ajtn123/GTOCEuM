// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/generator/CombustionEngineMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Built on GregTech Modern 8's large combustion engine: its recipe modifier, lubricant, oxygen boost and display.
//   GregTech's own combustion engines keep GregTech's class; this one serves GTOCore's large semi-fluid generator.
package dev.gtoceum.core.common.machine.multiblock.generator;

import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.generator.LargeCombustionEngineMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;

import org.jetbrains.annotations.Nullable;

/**
 * GTOCore's large combustion engine. Its intakes take in the air of its dimension, as much as 8 buckets a second
 * into a 128 bucket tank that its recipes draw from, and it makes up to twice its tier's voltage, four times when
 * boosted with oxygen. The auxiliary combustion chamber takes in three times the air and makes four times the power.
 */
public class CombustionEngineMachine extends LargeCombustionEngineMachine implements IOwnRecipeModifier {

    public static final String EXTENSION_NAME = "gtoceum_core.multiblock.combustion_engine.extension";
    public static final String EXTENSION_DESC = "gtoceum_core.multiblock.combustion_engine.extension.desc";
    /** The auxiliary combustion chamber. */
    public static final ParamKey EXTENSION = ParamKey.of(EXTENSION_NAME, EXTENSION_DESC);

    public static final int AIR_CAPACITY = 128000;
    public static final int AIR_PER_SECOND = 8000;

    @SaveField
    private final NotifiableFluidTank airTank;
    private @Nullable TickableSubscription intakeSubscription;

    public CombustionEngineMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier);
        this.airTank = attachTrait(new NotifiableFluidTank(1, AIR_CAPACITY, IO.IN, IO.NONE));
    }

    public NotifiableFluidTank getAirTank() {
        return airTank;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        intakeSubscription = subscribeServerTick(this::intake);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        unsubscribe(intakeSubscription);
        intakeSubscription = null;
    }

    @SuppressWarnings("removal") // GregTech's tanks take NeoForge's old fluid actions
    private void intake() {
        if (getOffsetTimer() % 20 != 0 || !isFormed() || !isWorkingEnabled() ||
                !(getLevel() instanceof ServerLevel level)) return;
        if (isIntakeObstructed()) return;
        var air = AirIntake.air(level);
        if (air == null) return;
        airTank.fillInternal(new FluidStack(air, isExtended() ? AIR_PER_SECOND * 3 : AIR_PER_SECOND),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
    }

    /** Whether a block stands in front of the intakes around the controller, as GregTech's engine checks. */
    public boolean isIntakeObstructed() {
        var level = getLevel();
        if (level == null) return false;
        Direction facing = getFrontFacing();
        boolean permuteXZ = facing.getAxis() == Direction.Axis.Z;
        BlockPos front = getBlockPos().relative(facing);
        for (int x = -1; x < 2; x++) {
            for (int y = -1; y < 2; y++) {
                if (x == 0 && y == 0) continue;
                if (!level.getBlockState(front.offset(permuteXZ ? x : 0, y, permuteXZ ? 0 : x)).isAir()) return true;
            }
        }
        return false;
    }

    public boolean isExtended() {
        return StructureModules.has(this, EXTENSION_NAME);
    }

    @Override
    public long getOverclockVoltage() {
        int shift = isExtended() ? 3 : 1;
        return GTValues.V[getTier()] << (isBoosted() ? shift + 1 : shift);
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return LargeCombustionEngineMachine.recipeModifier(this, recipe);
    }
}
