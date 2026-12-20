// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/VirtualCoinMiner.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Waits without computation instead of spending coolant. Shows its numbers on the controller's screen.
package dev.gtoceum.core.common.machine.multiblock.electric;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.LongSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableComputationContainer;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.trade.VirtualCoins;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.ToLongBiFunction;
import java.util.UUID;

/** Turns computation into coins. Each coin that a team mines makes its next one dearer. */
public final class VirtualCoinMiner extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    private static final String KEY = "gtoceum_core.machine.virtual_coin_miner.";

    @SaveField private int limit = 256;
    /** Work that the team has not been credited with yet. */
    @SaveField private long work;
    /** Coins that did not fit into the output bus yet. */
    @SaveField private long coins;

    public VirtualCoinMiner(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic(), machine -> 1);
        // Nothing tells the machine when computation arrives.
        getRecipeLogic().setKeepSubscribing(true);
    }

    public int limit() { return limit; }

    public void setLimit(int value) {
        limit = Math.max(0, value);
        setChanged();
    }

    private int compute(int amount, boolean simulate) {
        for (var input : getTraitsFromParts(NotifiableComputationContainer.class)) {
            if (!input.isTransmitter() && input.getHandlerIO() == IO.IN) return input.requestCWUt(amount, simulate);
        }
        return 0;
    }

    private static GTRecipeBuilder recipe() { return GTRecipeBuilder.ofRaw().duration(20); }

    @Override public @Nullable GTRecipe createCustomRecipe() {
        if (!isFormed() || TeamResearch.team(getOwnerUUID()) == null) return null;
        if (limit == 0 || compute(limit, true) == 0) {
            idle(Component.translatable(KEY + "no_computation"));
            return null;
        }
        return recipe().inputFluids(GTMaterials.PCBCoolant, 20).build();
    }

    @Override public boolean onWorking() {
        if (!super.onWorking()) return false;
        var energy = getEnergyContainer();
        int available = compute(limit, true);
        long eut = (long) available * GTValues.VA[GTValues.EV];
        if (available > 0 && energy.getEnergyStored() >= eut && energy.removeEnergy(eut) == eut) work += compute(available, false);
        return true;
    }

    @Override public void afterWorking() {
        super.afterWorking();
        var team = TeamResearch.team(getOwnerUUID());
        if (team == null || !(getLevel() instanceof ServerLevel level)) return;
        if (work > 0) coins += VirtualCoins.get(level.getServer()).work(team, work);
        work = 0;
        for (int size; coins > 0; coins -= size) {
            size = (int) Math.min(coins, 64);
            var output = recipe().outputItems(ChemicalHelper.get(GTOTagPrefix.COIN, GTMaterials.Osmium, size)).build();
            if (!RecipeHelper.matchContents(this, output).isSuccess()
                    || !RecipeHelper.handleRecipeIO(this, output, IO.OUT, getRecipeLogic().getChanceCaches()).isSuccess()) break;
        }
        setChanged();
    }

    @Override public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var widgets = super.getWidgetsForDisplay(sync);
        line(widgets, sync, "mined", VirtualCoins::mined);
        line(widgets, sync, "next", VirtualCoins::missing);
        widgets.add(Flow.row().size(160, 14)
                .child(Text.dynamic(() -> Component.translatable(KEY + "limit")).asWidget())
                .child(new TextFieldWidget().size(64, 14).setNumbers(0, Integer.MAX_VALUE)
                        .value(new IntSyncValue(this::limit, this::setLimit).allowC2S())));
        return widgets;
    }

    private void line(List<IWidget> widgets, PanelSyncManager sync, String key, ToLongBiFunction<VirtualCoins, UUID> number) {
        var value = new LongSyncValue(() -> {
            var team = TeamResearch.team(getOwnerUUID());
            return team == null || !(getLevel() instanceof ServerLevel level) ? 0
                    : number.applyAsLong(VirtualCoins.get(level.getServer()), team);
        });
        sync.syncValue("virtual_coins_" + key, value);
        widgets.add(Text.dynamic(() -> Component.translatable(KEY + key, FormattingUtil.formatNumbers(value.getLongValue()))).asWidget());
    }
}
