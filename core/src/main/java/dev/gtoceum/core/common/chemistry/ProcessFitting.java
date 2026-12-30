// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import cc.aoii.chemistry.machine.structure.PlantParts.Hatch;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.api.registry.GTOMachineBuilder;

/** A researched process upgrade occupies one physical socket on exactly one vessel. */
public final class ProcessFitting extends MultiblockPartMachine {
    private final Hatch type;

    private ProcessFitting(BlockEntityCreationInfo info, Hatch type) {
        super(info);
        this.type = type;
    }

    public Hatch type() {
        return type;
    }

    // In older worlds these three blocks were controllers. Keep paid jobs until an idle host forms.
    @SaveField private CompoundTag formerJobs = new CompoundTag();

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (type != Hatch.CRACKING_BANK && type != Hatch.PYROLYSIS_SECTION && type != Hatch.WASHING_SECTION) return;
        tag.getCompound("recipeLogic").ifPresent(jobs -> {
            if (jobs.getBooleanOr("isActive", false) || !jobs.getListOrEmpty("interrupted").isEmpty()) {
                formerJobs = jobs.copy();
            }
        });
    }

    public boolean transferJobs(RecipeLogic logic) {
        if (isRemote() || formerJobs.isEmpty()) return false;
        logic.getSyncDataHolder().deserializeNBT(getLevel().registryAccess(), formerJobs);
        formerJobs = new CompoundTag();
        setChanged();
        return true;
    }

    public static GTOMachineBuilder crackingBank() {
        return fitting("large_cracker", GTValues.UV, Hatch.CRACKING_BANK).tooltipsKey("gtoceum_core.lines.bank");
    }

    public static GTOMachineBuilder pyrolysisSection() {
        return fitting("cracker_hub", GTValues.UIV, Hatch.PYROLYSIS_SECTION).tooltipsKey("gtoceum_core.lines.hub");
    }

    public static GTOMachineBuilder washingSection() {
        return fitting("mega_bath_tank", GTValues.UIV, Hatch.WASHING_SECTION).tooltipsKey("gtoceum_core.lines.bath");
    }

    public static GTOMachineBuilder lid() {
        return fitting("digestion_tank", GTValues.IV, Hatch.DIGESTION_LID).tooltipsKey("gtoceum_core.leaching.lid");
    }

    public static GTOMachineBuilder manifold() {
        return fitting("dissolution_core", GTValues.UIV, Hatch.LEACHING_MANIFOLD).tooltipsKey("gtoceum_core.leaching.manifold");
    }

    public static GTOMachineBuilder trays() {
        return fitting("mega_vacuum_drying_furnace", GTValues.UIV, Hatch.DRYING_TRAYS)
                .tooltipsKey("gtoceum_core.dryer.trays");
    }

    public static GTOMachineBuilder vibrationUnit() {
        return fitting("molecular_oscillation_dehydrator", GTValues.UEV, Hatch.VIBRATION_UNIT)
                .tooltipsKey("gtoceum_core.dryer.unit");
    }

    public static GTOMachineBuilder aerator() {
        return fitting("giant_flotation_tank", GTValues.UIV, Hatch.FLOTATION_AERATOR)
                .tooltipsKey("gtoceum_core.flotation.aerator");
    }

    public static GTOMachineBuilder cascade() {
        return fitting("comprehensive_tombarthite_processing_facility", GTValues.UIV, Hatch.RARE_EARTH_CASCADE)
                .tooltipsKey("gtoceum_core.cascade.install");
    }

    public static GTOMachineBuilder cooling() {
        return fitting("large_crystallization_chamber", GTValues.UV, Hatch.PRECISION_COOLING)
                .tooltipsKey("gtoceum_core.crystal.cooling");
    }

    private static GTOMachineBuilder fitting(String id, int tier, Hatch type) {
        return new GTOMachineBuilder(CoreRegistration.REGISTRATE.machine(id, info -> new ProcessFitting(info, type))
                .rotationState(type == Hatch.CRACKING_BANK ? RotationState.ALL : RotationState.NON_Y_AXIS).allowExtendedFacing(true)
                .modelProperty(GTMachineModelProperties.IS_FORMED, false))
                .tier(tier);
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String substructureName) {
        return false;
    }
}
