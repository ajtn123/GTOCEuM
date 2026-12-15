// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/SteamVentHatchMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Ported to GregTech Modern 8: the venting is GregTech Modern 8's exhaust vent trait, venting from the hatch's front,
//   and the part hooks take the controller and recipe as GregTech Modern 8 passes them.
// - GTOCore's idle reason for a blocked vent is left out until GTOCore's idle reasons are ported.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.machine.trait.ExhaustVentMachineTrait;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.CarpetBlock;

import org.jetbrains.annotations.Nullable;

/**
 * The vent of GTOCore's steam multiblocks. After each recipe it vents steam from its front, hurting what stands there;
 * while the vent is blocked, the multiblock does not start the next recipe. Carpet does not block it.
 */
public class SteamVentHatchMachine extends MultiblockPartMachine {

    private final ExhaustVentMachineTrait vent;

    public SteamVentHatchMachine(BlockEntityCreationInfo info) {
        super(info);
        vent = new ExhaustVentMachineTrait() {

            @Override
            public Direction getVentingDirection() {
                return getFrontFacing();
            }

            @Override
            public boolean isVentingBlocked() {
                if (getLevel().getBlockState(getBlockPos().relative(getVentingDirection()))
                        .getBlock() instanceof CarpetBlock) {
                    return false;
                }
                return super.isVentingBlocked();
            }
        };
        attachPersistentTrait("exhaustVent", vent);
        vent.setVentingDamageAmount(24.0F);
    }

    @Override
    public void afterWorking(WorkableMultiblockMachine controller) {
        vent.afterWorking();
    }

    @Override
    public @Nullable GTRecipe modifyRecipe(GTRecipe recipe) {
        return vent.checkVenting() ? recipe : null;
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String substructureName) {
        return false;
    }
}
