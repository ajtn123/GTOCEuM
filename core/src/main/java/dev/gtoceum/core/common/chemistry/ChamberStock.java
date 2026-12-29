// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import cc.aoii.chemistry.machine.CatalystHatchPartMachine;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DualHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Supplier;

/** A snapshot of this chamber's physical feed alone. It neither chooses a recipe nor reserves shared stock. */
public final class ChamberStock implements Supplier<List<Component>> {
    static final int LINES = 3;
    private static final String KEY = "gtoceum_core.chamber.";

    private final ChamberRecipeLogic logic;
    private final int slot;
    private long refresh = Long.MIN_VALUE;
    private GTRecipe template;
    private List<Component> rows = List.of();

    ChamberStock(ChamberRecipeLogic logic, int slot) {
        this.logic = logic;
        this.slot = slot;
    }

    @Override public List<Component> get() {
        long now = logic.getMachine().getOffsetTimer();
        var next = logic.nextTemplate(slot);
        // Throttle inventory scans, but retire a previous mode's quote immediately.
        if (next == null || next != template || now >= refresh) {
            template = next;
            rows = describe(logic, slot, next);
            refresh = now + 5;
        }
        return rows;
    }

    private record Feed(Component name, boolean fluid, int perBatch, long available) {
        long capacity() { return available / perBatch; }

        Component left(int requested) {
            long count = Math.min(requested, capacity());
            var amount = Component.translatable(KEY + (fluid ? "fluid" : "items"), available - count * perBatch, name);
            return Component.translatable(KEY + "residual", count, amount);
        }
    }

    /** Only called by the open slot panel. Do not simulate GT I/O or inspect virtual network inventories. */
    public static List<Component> describe(ChamberRecipeLogic logic, int slot) {
        return describe(logic, slot, logic.nextTemplate(slot));
    }

    private static List<Component> describe(ChamberRecipeLogic logic, int slot, GTRecipe next) {
        if (next == null) {
            if (slot < 0 || slot >= logic.installed() || logic.lock(slot).isEmpty()) return List.of();
            return List.of(Component.translatable(KEY + "state.unavailable"));
        }
        var ports = logic.previewInputs(slot);
        if (ports == null || next.inputs.keySet().stream().anyMatch(cap ->
                cap != ItemRecipeCapability.CAP && cap != FluidRecipeCapability.CAP) ||
                next.tickInputs.keySet().stream().anyMatch(cap -> cap != EURecipeCapability.CAP)) return unknown();
        for (var port : ports) {
            var type = port.getClass();
            if (type != ItemBusPartMachine.class && type != FluidHatchPartMachine.class &&
                    type != DualHatchPartMachine.class && type != CatalystHatchPartMachine.class) return unknown();
        }

        // Count only unambiguous, fixed withdrawals. Retained tools and selectors do not scale with the feed.
        var seen = new HashSet<>();
        Feed limit = null;
        var wear = Component.empty();
        for (var entry : next.getInputContents(ItemRecipeCapability.CAP)) {
            if (entry.isChanced() || RecipeHelper.isRanged(entry).left()) return unknown();
            var input = ItemRecipeCapability.CAP.of(entry.content());
            var options = SizedIngredientExtensions.getItems(input);
            if (options.length != 1 || input.count() <= 0 || !seen.add(options[0].getItem())) return unknown();
            if (entry.chance() == 0) continue;
            boolean catalyst = CatalystHatchPartMachine.isCatalyst(options[0]);
            long available = 0;
            for (var port : ports) {
                if (!(port instanceof ItemBusPartMachine bus)) continue;
                var inv = bus.getInventory();
                if (!inv.isRecipeHandlingActive()) continue;
                for (int i = 0; i < inv.getSlots(); i++) {
                    var stack = inv.getStackInSlot(i);
                    if (stack.isEmpty() || !input.ingredient().test(stack)) continue;
                    if (catalyst) {
                        if (!(bus instanceof CatalystHatchPartMachine) || !stack.isDamageableItem()) return unknown();
                        available += stack.getMaxDamage() - stack.getDamageValue();
                    } else available += stack.getCount();
                }
            }
            var name = options[0].getHoverName();
            if (catalyst) {
                if (!wear.getSiblings().isEmpty()) wear.append(", ");
                wear.append(Component.translatable(KEY + "catalyst_life", name, available));
            } else {
                var feed = new Feed(name, false, input.count(), available);
                if (limit == null || feed.capacity() < limit.capacity()) limit = feed;
            }
        }
        for (var entry : next.getInputContents(FluidRecipeCapability.CAP)) {
            if (entry.isChanced() || RecipeHelper.isRanged(entry).left()) return unknown();
            var input = FluidRecipeCapability.CAP.of(entry.content());
            var options = SizedIngredientExtensions.getFluids(input);
            if (options.length != 1 || input.amount() <= 0 || !seen.add(options[0].getFluid())) return unknown();
            if (entry.chance() == 0) continue;
            long available = 0;
            for (var port : ports) {
                var tank = port instanceof FluidHatchPartMachine hatch ? hatch.tank
                        : port instanceof DualHatchPartMachine dual ? dual.tank : null;
                if (tank == null || !tank.isRecipeHandlingActive()) continue;
                for (int i = 0; i < tank.getTanks(); i++) {
                    var stack = tank.getFluidInTank(i);
                    if (!stack.isEmpty() && input.ingredient().test(stack)) available += stack.getAmount();
                }
            }
            var feed = new Feed(options[0].getHoverName(), true, input.amount(), available);
            if (limit == null || feed.capacity() < limit.capacity()) limit = feed;
        }
        var rows = new ArrayList<Component>(LINES);
        if (limit != null) {
            rows.add(Component.translatable(KEY + "feed_limit", limit.name(), limit.capacity()));
            if (limit.capacity() > 0) rows.add(limit.left(logic.requested(slot)));
        }
        if (!wear.getSiblings().isEmpty()) rows.add(wear);
        return rows;
    }

    private static List<Component> unknown() {
        return List.of(Component.translatable(KEY + "stock_unknown"));
    }
}
