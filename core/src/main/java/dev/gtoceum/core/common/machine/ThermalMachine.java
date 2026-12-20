// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Sources: common/machine/noenergy/heat/{Heater,Cooler,AdvancedCooler,BoilWater,HeatValve}Machine.java
// and common/machine/electric/ElectricHeaterMachine.java under src/main/java/com/gtocore.
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Share a bounded, server-side heat network. Reserve heat after native input acceptance.
package dev.gtoceum.core.common.machine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import dev.gtoceum.core.common.cover.HeatInterfaceCover;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ModularHatchPartMachine;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.GTUtil;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.ModularPanel;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import java.util.ArrayDeque;
import java.util.HashSet;

public final class ThermalMachine extends SimpleTieredMachine implements CustomRecipeLogic.Holder {
    public enum Kind {
        HEATER(800, 1, 4), ELECTRIC_HEATER(1200, 2, 4), HEAT_VALVE(293, 1, 0),
        COOLER(750, 2, 2), ADVANCED_COOLER(3000, 2, 40), BOILER(600, 2, 6),
        /** Keeps the temperature that is set, whatever it gives away. */
        CREATIVE(1_000_000, 100, Integer.MAX_VALUE);

        final int limit, capacity, rate;
        Kind(int max, int capacity, int rate) {
            this.limit = (max - 293) * capacity;
            this.capacity = capacity;
            this.rate = rate;
        }
    }

    private final Kind kind;
    @SaveField @SyncToClient private int heat;
    @SaveField @SyncToClient private boolean inverted;
    private int debit;

    public ThermalMachine(BlockEntityCreationInfo info, int tier, Kind kind) {
        super(info, tier, kind == Kind.HEATER ? new FuelLogic() : new ThermalLogic(), t -> 16000);
        this.kind = kind;
        if (kind != Kind.HEAT_VALVE && kind != Kind.CREATIVE) getRecipeLogic().setKeepSubscribing(true);
    }

    public int maxTemperature() { return 293 + kind.limit / kind.capacity; }
    public int temperature() { return 293 + heat / kind.capacity; }
    public int heatSignal() { return kind.limit == 0 ? 0 : Math.ceilDiv(heat * 15, kind.limit); }

    public boolean contact(Direction side) {
        return switch (kind) {
            case BOILER -> side == Direction.DOWN;
            case COOLER, ADVANCED_COOLER -> side.getAxis().isHorizontal();
            case HEATER, ELECTRIC_HEATER -> side != getFrontFacing() && side != Direction.DOWN;
            case CREATIVE -> true;
            case HEAT_VALVE -> isWorkingEnabled() && getLevel().hasNeighborSignal(getBlockPos()) == inverted;
        };
    }

    public ModularPanel<?> creativePanel(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var kelvins = new IntSyncValue(this::temperature, this::setTemperature).allowC2S();
        return MachineUIPanelBuilder.panelBuilder(this).mainContents(parent -> parent.child(Flow.column()
                .coverChildren(MachineUIPanel.DEFAULT_CONTENT_WIDTH, MachineUIPanel.DEFAULT_CONTENT_HEIGHT)
                .crossAxisAlignment(Alignment.CrossAxis.START)
                .padding(5)
                .childPadding(4)
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable("gtoceum_core.machine.creative_heat_source.temperature"))))
                .child(new TextFieldWidget().setNumbers(293, maxTemperature()).setDefaultNumber(293).value(kelvins))))
                .build(data, sync, settings);
    }

    @Override public InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        if (kind != Kind.HEAT_VALVE) return super.onScrewdriverClick(context);
        if (!isRemote()) {
            inverted = !inverted;
            setChanged();
            if (context.getPlayer() != null) context.getPlayer().sendOverlayMessage(
                    Component.translatable("gtoceum_core.machine.sensor.invert." + (inverted ? "enabled" : "disabled")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote() && kind != Kind.HEAT_VALVE) subscribeServerTick(() -> {
            if (getOffsetTimer() % 10 != 0) return;
            if (heat > 0 && getOffsetTimer() % 100 == 0) change(-1);
            if (heat > 0) transfer();
        });
    }

    /** Sets what a creative heat source keeps, in kelvins. */
    public void setTemperature(int temperature) {
        heat = Math.clamp((temperature - 293L) * kind.capacity, 0, kind.limit);
        setChanged();
    }

    private void change(int amount) {
        if (kind == Kind.CREATIVE) return;
        heat = Math.clamp(heat + amount, 0, kind.limit);
        setChanged();
    }

    // Valves forward heat without storing it. A loop or several paths to one receiver share one transfer budget.
    public void transfer() {
        var pending = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        pending.add(getBlockPos());
        seen.add(getBlockPos());
        int left = Math.min(kind.rate, heat);
        while (!pending.isEmpty() && left > 0 && seen.size() <= 256) {
            var pos = pending.remove();
            for (var side : Direction.values()) {
                if (pos.equals(getBlockPos()) && !contact(side)) continue;
                var next = pos.relative(side);
                if (seen.contains(next) || !getLevel().hasChunkAt(next)) continue;
                if (getLevel().getBlockState(next).is(GTOBlocks.NORMAL_HEAT_PIPE.get())) {
                    seen.add(next);
                    pending.add(next);
                    continue;
                }
                var neighbor = MetaMachine.getMachine(getLevel(), next);
                if (neighbor == null) continue;
                if (neighbor.getCoverContainer().getCoverAtSide(side.getOpposite()) instanceof HeatInterfaceCover port) {
                    seen.add(next);
                    int moved = port.receive(temperature(), kind.capacity, left);
                    if (moved > 0) change(-moved);
                    left -= moved;
                    if (left == 0) return;
                    continue;
                }
                if (neighbor instanceof ModularHatchPartMachine hatch) {
                    if (side.getOpposite() != hatch.getFrontFacing()) continue;
                    seen.add(next);
                    int moved = hatch.receive(temperature(), kind.capacity, left);
                    if (moved > 0) change(-moved);
                    left -= moved;
                    if (left == 0) return;
                    continue;
                }
                if (!(neighbor instanceof ThermalMachine target) || !target.contact(side.getOpposite()) ||
                        target.kind == Kind.CREATIVE) continue;
                seen.add(next);
                if (target.kind == Kind.HEAT_VALVE) {
                    pending.add(next);
                    continue;
                }
                int diff = temperature() - target.temperature();
                int balance = diff * kind.capacity * target.kind.capacity / (kind.capacity + target.kind.capacity);
                int moved = Math.min(Math.min(balance, left), Math.min(target.kind.rate, target.kind.limit - target.heat));
                if (moved <= 0) continue;
                change(-moved);
                target.change(moved);
                left -= moved;
                if (left == 0) return;
            }
        }
    }

    @Override public boolean onWorking() {
        if (!super.onWorking()) return false;
        if (kind == Kind.HEATER || kind == Kind.ELECTRIC_HEATER) {
            if (kind == Kind.HEATER && !getLevel().isEmptyBlock(getBlockPos().relative(getFrontFacing()))) return false;
            if (getRecipeLogic().getProgress() % 10 == 0) change(kind == Kind.HEATER ? 8 : 16);
        }
        return true;
    }

    @Override public GTRecipe createCustomRecipe() {
        debit = 0;
        if (kind == Kind.ELECTRIC_HEATER)
            return heat + 32 <= kind.limit ? GTRecipeBuilder.ofRaw().duration(20).EUt(30).build() : null;
        if (kind == Kind.HEAT_VALVE || kind == Kind.HEATER || kind == Kind.CREATIVE) return null;
        var fluid = importFluids.getFluidInTank(0);
        if (fluid.isEmpty()) return null;
        if (kind == Kind.BOILER) {
            if (temperature() < 360 || !fluid.is(Fluids.WATER)) return null;
            debit = 2;
            return GTRecipeBuilder.ofRaw().duration(20).inputFluids(new FluidStack(Fluids.WATER, 6))
                    .outputFluids(GTMaterials.Steam.getFluid(960 * temperature() / 600)).build();
        }
        if (heat < 8 || fluid.getAmount() < 1000) return null;
        int loss;
        if (kind == Kind.COOLER) {
            if (!fluid.is(Fluids.WATER)) return null;
            debit = 8;
            loss = 10;
        } else {
            int temp = fluid.getFluid().getFluidType().getTemperature();
            if (temp >= 320) return null;
            debit = loss = Math.min(heat, Math.min(200, (temperature() - temp) / 4));
            if (debit <= 0) return null;
        }
        return GTRecipeBuilder.ofRaw().duration(20).inputFluids(fluid.copyWithAmount(1000))
                .outputFluids(fluid.copyWithAmount(1000 - loss)).build();
    }

    private static final class ThermalLogic extends CustomRecipeLogic {
        @Override public void setupRecipe(GTRecipe recipe) {
            var host = (ThermalMachine) getMachine();
            if (host.debit > host.heat) return;
            super.setupRecipe(recipe);
            if (isWorking() && host.debit > 0) host.change(-host.debit);
        }
    }

    private static final class FuelLogic extends RecipeLogic {
        @Override public void findAndHandleRecipe() {
            var host = (ThermalMachine) getMachine();
            if (host.heat >= host.kind.limit || !host.getLevel().isEmptyBlock(host.getBlockPos().relative(host.getFrontFacing()))) return;
            var fuel = host.importItems.getStackInSlot(0);
            int burn = GTUtil.getItemBurnTime(fuel);
            if (burn > 0 && fuel.getCraftingRemainder() == null) {
                setupRecipe(GTRecipeBuilder.ofRaw().inputItems(fuel.copyWithCount(1)).duration(burn).build());
            } else super.findAndHandleRecipe();
        }
        @Override public void onRecipeFinish() {
            markLastRecipeDirty();
            super.onRecipeFinish();
        }
    }
}
