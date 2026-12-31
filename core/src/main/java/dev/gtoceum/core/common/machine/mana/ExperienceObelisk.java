// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/mana/ExperienceObelisk.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern fluid storage, server-side transfers, native XP orbs and ModularUI.
package dev.gtoceum.core.common.machine.mana;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.mixin.ExperienceOrbAccessor;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

public final class ExperienceObelisk extends MetaMachine implements IMuiMachine {
    private static final int UNIT = 20;
    private static final String KEY = "gtoceum_core.obelisk.";
    @SaveField public final NotifiableFluidTank tank = attachTrait(new NotifiableFluidTank(1, Integer.MAX_VALUE, IO.NONE, IO.BOTH)
            .setFilter(s -> s.getFluid() == GTOFluids.XP_JUICE.getFluid()));
    @SaveField private boolean vacuum;

    public ExperienceObelisk(BlockEntityCreationInfo info) { super(info); }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (vacuum && getOffsetTimer() % 20 == 0 && room() > 0)
                for (var orb : getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(getBlockPos()).inflate(14)))
                    absorb(orb);
        });
    }

    private int stored() { return tank.getFluidInTank(0).getAmount(); }
    private int room() { return (Integer.MAX_VALUE - stored()) / UNIT; }
    private void fill(int amount) {
        tank.fillInternal(new FluidStack(GTOFluids.XP_JUICE.getFluid(), amount), EXECUTE);
    }

    public void absorb(ExperienceOrb orb) {
        if (orb.isRemoved() || orb.getValue() <= 0) return;
        var access = (ExperienceOrbAccessor) orb;
        int count = access.gtoceum$count();
        int take = Math.min(count, room() / orb.getValue());
        if (take <= 0) return;
        fill(take * orb.getValue() * UNIT);
        if (take == count) orb.discard();
        else access.gtoceum$count(count - take);
    }

    private static long points(int level) {
        if (level <= 16) return (long) level * (level + 6);
        if (level <= 31) return ((5L * level - 81) * level + 720) / 2;
        return ((9L * level - 325) * level + 4440) / 2;
    }

    public void transfer(ServerPlayer player, int amount, boolean levels, boolean deposit) {
        if (amount <= 0 || player.experienceLevel < 0 || player.experienceLevel > 22000) return;
        long current = points(player.experienceLevel) + Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
        long requested = amount;
        if (levels) {
            int target = deposit ? Math.max(0, player.experienceLevel - amount)
                    : (int) Math.min(22000L, (long) player.experienceLevel + amount);
            requested = Math.abs(points(target) - points(player.experienceLevel));
        }
        int moved = (int) Math.min(requested, deposit ? Math.min(room(), current)
                : Math.min(stored() / UNIT, Integer.MAX_VALUE - current));
        if (moved <= 0) return;
        if (deposit) fill(moved * UNIT);
        else tank.drainInternal(moved * UNIT, EXECUTE);
        long target = current + (deposit ? -moved : moved);
        int lo = 0, hi = 22000;
        while (lo + 1 < hi) {
            int mid = (lo + hi) / 2;
            if (points(mid) <= target) lo = mid;
            else hi = mid;
        }
        player.setExperienceLevels(lo);
        player.setExperiencePoints((int) (target - points(lo)));
        player.totalExperience = (int) target;
    }

    public void mend(ServerPlayer player) {
        for (var slot : EquipmentSlot.values()) {
            var stack = player.getItemBySlot(slot);
            if (!stack.isDamaged() || !EnchantmentHelper.has(stack, EnchantmentEffectComponents.REPAIR_WITH_XP)) continue;
            int perPoint = EnchantmentHelper.modifyDurabilityToRepairFromXp(player.level(), stack, 1);
            if (perPoint <= 0) continue;
            int repaired = (int) Math.min(stack.getDamageValue(), (long) stored() * perPoint / UNIT);
            if (repaired <= 0) continue;
            tank.drainInternal((int) (((long) repaired * UNIT + perPoint - 1) / perPoint), EXECUTE);
            stack.setDamageValue(stack.getDamageValue() - repaired);
        }
    }

    @Override protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        var data = input.get(DataComponents.CUSTOM_DATA);
        if (data != null && stored() == 0) {
            int amount = data.copyTag().getIntOr("xp_juice", 0);
            if (amount > 0) fill(amount);
        }
    }

    @Override public void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (stored() == 0) return;
        var tag = new CompoundTag();
        tag.putInt("xp_juice", stored());
        components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var balance = new IntSyncValue(() -> stored() / UNIT);
        sync.syncValue("xp", balance);
        var amount = new brachy.modularui.value.IntValue(1);
        var levels = new brachy.modularui.value.BoolValue(false);
        var all = new brachy.modularui.value.BoolValue(false);
        var collect = new BooleanSyncValue(() -> vacuum, value -> { vacuum = value; setChanged(); }).allowC2S();
        var grid = Flow.column().coverChildren().center();
        grid.child(Text.dynamic(() -> Component.translatable(KEY + "stored",
                formatNumbers(balance.getIntValue()))).asWidget());
        grid.child(Flow.row().coverChildren()
                .child(new TextFieldWidget().setNumbers(1, Integer.MAX_VALUE).value(amount).size(56, 16))
                .child(new ToggleButton().size(16).value(levels)).child(Text.lang(KEY + "levels").asWidget())
                .child(new ToggleButton().size(16).value(all)).child(Text.lang(KEY + "all").asWidget()));
        var row = Flow.row().coverChildren();
        for (String action : new String[]{"deposit", "withdraw", "mend"}) {
            sync.registerSyncedAction(action, false, true, buf -> {
                if (!(data.getPlayer() instanceof ServerPlayer player) || player.level() != getLevel()
                        || !player.isWithinBlockInteractionRange(getBlockPos(), 1)) return;
                if (action.equals("mend")) mend(player);
                else transfer(player, buf.readVarInt(), buf.readBoolean(), action.equals("deposit"));
            });
            row.child(new ButtonWidget<>().size(54, 18).overlay(Text.lang(KEY + action))
                    .onMousePressed((context, button) -> {
                        sync.callSyncedAction(action, buf -> {
                            buf.writeVarInt(all.getBoolValue() ? Integer.MAX_VALUE : amount.getIntValue());
                            buf.writeBoolean(!all.getBoolValue() && levels.getBoolValue());
                        });
                        return true;
                    }));
        }
        grid.child(row);
        grid.child(Flow.row().coverChildren().child(new ToggleButton().size(16).value(collect))
                .child(Text.lang(KEY + "vacuum").asWidget()));
        main.child(grid);
    }
}
