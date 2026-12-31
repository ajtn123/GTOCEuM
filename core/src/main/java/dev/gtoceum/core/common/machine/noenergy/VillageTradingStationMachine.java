// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/VillageTradingStationMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use native villager components and Modern inventories with atomic payment and delivery.
package dev.gtoceum.core.common.machine.noenergy;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;
import de.maxhenkel.easyvillagers.datacomponents.VillagerData;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;

public final class VillageTradingStationMachine extends MetaMachine implements IMuiMachine {
    private static final int UPGRADE = 9;
    @SaveField public final NotifiableItemStackHandler input = attachTrait(new NotifiableItemStackHandler(9, IO.IN));
    @SaveField public final NotifiableItemStackHandler output = attachTrait(new NotifiableItemStackHandler(9, IO.OUT));
    @SaveField public final NotifiableItemStackHandler villagers = attachTrait(new NotifiableItemStackHandler(10, IO.NONE)
            .setFilter(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals("easy_villagers:villager")));
    @SaveField public final NotifiableItemStackHandler upgrades = attachTrait(new NotifiableItemStackHandler(2, IO.NONE)
            .setFilter(s -> tier(s) > 0));
    @SaveField private int[] selected = new int[10];
    @SaveField private int elapsed;

    public VillageTradingStationMachine(BlockEntityCreationInfo info) { super(info); }

    private static int tier(ItemStack stack) {
        ItemLike[] tiers = {GTItems.FIELD_GENERATOR_LV, GTItems.FIELD_GENERATOR_MV, GTItems.FIELD_GENERATOR_HV,
                GTItems.FIELD_GENERATOR_EV, GTItems.FIELD_GENERATOR_IV, GTItems.FIELD_GENERATOR_LuV,
                GTItems.FIELD_GENERATOR_ZPM, GTItems.FIELD_GENERATOR_UV, GTOItems.INTEGRATED_CONTROL_CORE_UV,
                GTOItems.INTEGRATED_CONTROL_CORE_UHV, GTOItems.INTEGRATED_CONTROL_CORE_UEV, GTOItems.INTEGRATED_CONTROL_CORE_UIV};
        for (int i = 0; i < tiers.length; i++) if (stack.is(tiers[i].asItem())) return i + 1;
        return 0;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 20 == 0) output.exportToNearby(getFrontFacing().getOpposite());
            if (getOffsetTimer() % 5 != 0) return;
            elapsed += 5;
            boolean refill = elapsed >= 2400 - Math.min(8, tier(upgrades.getStackInSlot(1))) * 225;
            if (refill) elapsed = 0;
            if (!refill && getOffsetTimer() % 200 != 0) return;
            process(refill);
            setChanged();
        });
    }

    public void select(int slot, int offer) {
        selected[slot] = Math.clamp(offer, 0, 99);
        setChanged();
    }

    public void process(boolean refill) {
        int multiple = Math.max(1, (tier(upgrades.getStackInSlot(1)) - 8) * 4);
        for (int slot = 0; slot <= UPGRADE; slot++) {
            var stack = villagers.getStackInSlot(slot);
            if (stack.isEmpty() || stack.getCount() != 1 || selected[slot] == 0) continue;
            Trades.run(this, slot, stack.copy(), selected[slot] - 1, multiple, refill);
        }
    }

    // The standalone core profile has no Easy Villagers classes.
    private static final class Trades {
        static void describe(VillageTradingStationMachine station, int slot, brachy.modularui.screen.RichTooltip tip) {
            var stack = station.villagers.getStackInSlot(slot);
            if (stack.isEmpty() || VillagerData.get(stack) == null) return;
            var offers = VillagerData.getCacheVillager(stack, station.getLevel()).getOffers();
            for (int i = 0; i < offers.size(); i++) {
                var offer = offers.get(i);
                var cost = offer.getCostA();
                var line = net.minecraft.network.chat.Component.literal((i + 1) + ". " + cost.getCount() + " × ")
                        .append(cost.getHoverName());
                var extra = offer.getCostB();
                if (!extra.isEmpty()) line.append(" + " + extra.getCount() + " × ").append(extra.getHoverName());
                line.append(" → " + offer.getResult().getCount() + " × ").append(offer.getResult().getHoverName())
                        .append(net.minecraft.network.chat.Component.translatable("gtceu.universal.padded_parentheses",
                                offer.getMaxUses() - offer.getUses() + "/" + offer.getMaxUses()));
                tip.addLine(line);
            }
        }

        static void run(VillageTradingStationMachine station, int slot, ItemStack stack, int index, int multiple, boolean refill) {
            if (VillagerData.get(stack) == null) return;
            var villager = VillagerData.createEasyVillager(stack, station.getLevel());
            var offers = villager.getOffers();
            if (index >= offers.size()) return;
            if (refill) offers.forEach(MerchantOffer::resetUses);
            var offer = offers.get(index);
            if (slot == UPGRADE) {
                int next = offer.getMaxUses() / 32 + 1;
                var part = station.upgrades.getStackInSlot(0);
                if (next <= 8 && tier(part) == next) {
                    int added = Math.min(next * 32 - offer.getMaxUses(), part.getCount());
                    offers.set(index, new MerchantOffer(offer.getItemCostA(), offer.getItemCostB(), offer.getResult().copy(),
                            offer.getUses(), offer.getMaxUses() + added, offer.getXp(), offer.getPriceMultiplier(), offer.getDemand()));
                    offers.get(index).setSpecialPriceDiff(offer.getSpecialPriceDiff());
                    station.upgrades.extractItemInternal(0, added, false);
                } else if (!refill) return;
            } else {
                int before = offer.getUses();
                while (!offer.isOutOfStock() && station.exchange(offer, multiple)) offer.increaseUses();
                if (!refill && before == offer.getUses()) return;
            }
            VillagerData.applyToItem(stack, villager);
            station.villagers.setStackInSlot(slot, stack);
        }
    }

    private boolean exchange(MerchantOffer offer, int multiple) {
        int[] debit = new int[9];
        if (!reserve(debit, offer.getItemCostA(), offer.getCostA().getCount() * multiple)) return false;
        if (offer.getItemCostB().isPresent() &&
                !reserve(debit, offer.getItemCostB().get(), offer.getCostB().getCount() * multiple)) return false;
        var product = offer.assemble();
        if (product.isEmpty()) return false;
        var result = product.copyWithCount(product.getCount() * multiple);
        for (int i = 0; i < 9 && !result.isEmpty(); i++) result = output.insertItemInternal(i, result, true);
        if (!result.isEmpty()) return false;
        for (int i = 0; i < 9; i++) if (debit[i] > 0) input.extractItemInternal(i, debit[i], false);
        result = product.copyWithCount(product.getCount() * multiple);
        for (int i = 0; i < 9 && !result.isEmpty(); i++) result = output.insertItemInternal(i, result, false);
        return true;
    }

    private boolean reserve(int[] debit, ItemCost cost, int count) {
        for (int i = 0; i < 9 && count > 0; i++) {
            var stack = input.getStackInSlot(i);
            if (!cost.test(stack)) continue;
            int taken = Math.min(count, stack.getCount() - debit[i]);
            debit[i] += taken;
            count -= taken;
        }
        return count == 0;
    }

    @Override public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var grid = Flow.column().coverChildren().center();
        var people = Flow.row().coverChildren();
        var choices = Flow.row().coverChildren();
        var payment = Flow.row().coverChildren();
        var products = Flow.row().coverChildren();
        for (int i = 0; i < 9; i++) {
            people.child(person(i));
            choices.child(selector(i));
            payment.child(new ItemSlot().slot(new ModularSlot(input.storage, i)));
            products.child(new ItemSlot().slot(new ModularSlot(output.storage, i).accessibility(false, true)));
        }
        grid.child(people).child(choices).child(payment).child(products);
        grid.child(Flow.row().coverChildren().child(person(UPGRADE)).child(selector(UPGRADE))
                .child(new ItemSlot().slot(new ModularSlot(upgrades.storage, 0)))
                .child(Text.lang("gtoceum_core.trading.boost").asWidget().width(90).verticalCenter())
                .child(new ItemSlot().slot(new ModularSlot(upgrades.storage, 1))));
        main.child(grid);
    }

    private ItemSlot person(int slot) {
        return new ItemSlot().slot(new ModularSlot(villagers.storage, slot) {
            @Override public boolean mayPickup(net.minecraft.world.entity.player.Player player) {
                return selected[slot] == 0 && super.mayPickup(player);
            }
        });
    }

    private TextFieldWidget selector(int slot) {
        return new TextFieldWidget().setNumbers(0, 99)
                .tooltipDynamic(tip -> Trades.describe(this, slot, tip))
                .value(new IntSyncValue(() -> selected[slot], n -> select(slot, n)).allowC2S()).size(18, 16);
    }
}
