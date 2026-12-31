// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import cc.aoii.chemistry.machine.RareEarthCascade;
import cc.aoii.chemistry.machine.structure.PlantParts.Hatch;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.FittedRecipeLogic;
import dev.gtoceum.core.api.machine.multiblock.ITierCasingMachine;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** All six feeds run on the original separator. A researched cascade can run them at the glass limit. */
public final class RareEarthCentrifugeMachine extends CrossRecipeMultiblockMachine
        implements ITierCasingMachine, ThreadedRecipeLogic.ThreadPolicy {
    private static final String BANKS = "gtoceum_separation_banks";
    private static final String TIER = "gtoceum_separation_glass";
    private final TierCasings casings = new TierCasings(GTORecipeDataKeys.GLASS_TIER);
    private RareEarthCascade cascade = RareEarthCascade.BARE;

    public RareEarthCentrifugeMachine(BlockEntityCreationInfo info) {
        super(info, new FittedRecipeLogic(), machine ->
                ((RareEarthCentrifugeMachine) machine).cascade.parallels(
                        machine.getParallelHatch().map(hatch -> (long) hatch.getCurrentParallel()).orElse(0L)));
    }

    @Override public TierCasings getTierCasings() { return casings; }
    @Override public int threadLimit() { return cascade == null ? 1 : cascade.jobs(); }
    @Override public boolean allowRepeatedRecipes() { return false; }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        var state = getPatternState(name);
        int windows = casings.readAndCount(state, GTORecipeDataKeys.GLASS_TIER);
        int rotors = 0;
        for (var part : state.getCache().values()) {
            if (part.getBlockState().is(GTOBlocks.AMPROSIUM_GEARBOX.get())) rotors++;
        }
        boolean module = false;
        boolean laser = false;
        for (var port : getParts()) {
            if (port instanceof ProcessFitting fitting && fitting.type() == Hatch.RARE_EARTH_CASCADE) module = true;
            if (PartAbility.INPUT_LASER.isApplicable(port.getBlockState().getBlock())) laser = true;
        }
        cascade = new RareEarthCascade(rotors, module, windows, casings.getTier(GTORecipeDataKeys.GLASS_TIER), laser);
    }

    @Override
    public void invalidateStructure(String name) {
        cascade = RareEarthCascade.BARE;
        super.invalidateStructure(name);
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe source) {
        if (!casings.allows(this, source)) return null;
        var job = super.doModifyRecipe(source);
        if (job == null || cascade.banks() == 0 && cascade.activeTier() == 0) return job;
        job = FittedRecipeLogic.privateData(source, job);
        job.data.putInt(BANKS, cascade.banks());
        job.data.putInt(TIER, cascade.activeTier());
        return job;
    }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        int banks = recipe.data.getIntOr(BANKS, 0);
        int tier = recipe.data.getIntOr(TIER, 0);
        return switch (cascade.missing(banks, tier)) {
            case NONE -> null;
            case CASCADE -> Component.translatable("gtoceum_core.cascade.need.module");
            case WINDOWS -> Component.translatable("gtoceum_core.cascade.need.windows",
                    RareEarthCascade.WINDOWS - cascade.windows());
            case GRADE -> Component.translatable("gtoceum_core.cascade.need.grade", tier);
            case ROTORS -> Component.translatable("gtoceum_core.cascade.need.rotors", banks * RareEarthCascade.BANK_SIZE);
        };
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var lines = super.getWidgetsForDisplay(sync);
        lines.add(0, SyncedText.line(sync, "rotor_banks", () -> !isFormed() ? null :
                Component.translatable("gtoceum_core.cascade.capacity", cascade.gearboxes(),
                        RareEarthCascade.MAX_BANKS * RareEarthCascade.BANK_SIZE, threadLimit(),
                                formatNumbers(getParallelLimit()))));
        lines.add(1, SyncedText.line(sync, "cascade_windows", () -> !isFormed() ? null : Component.translatable(
                cascade.module() ? "gtoceum_core.cascade.installed" : "gtoceum_core.cascade.open",
                cascade.windows(), RareEarthCascade.WINDOWS, cascade.glassTier())));
        return lines;
    }
}
